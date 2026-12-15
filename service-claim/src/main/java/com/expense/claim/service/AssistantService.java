package com.expense.claim.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.expense.claim.config.AiProperties;
import com.expense.claim.dto.AssistantChatRequest;
import com.expense.claim.dto.AssistantContext;
import com.expense.claim.dto.AssistantMessageView;
import com.expense.claim.dto.AssistantSimulateRequest;
import com.expense.claim.entity.AssistantChatMessage;
import com.expense.claim.entity.ExpenseClaim;
import com.expense.claim.feign.BudgetClient;
import com.expense.claim.feign.EmployeeClient;
import com.expense.claim.mapper.AssistantChatMessageMapper;
import com.expense.claim.mapper.ExpenseClaimMapper;
import com.expense.common.dto.BudgetDTO;
import com.expense.common.dto.EmployeeDTO;
import com.expense.common.exception.BizException;
import com.expense.common.result.Result;
import com.expense.common.vo.AssistantCard;
import com.expense.common.vo.AssistantReply;
import com.expense.common.vo.BudgetSimulationView;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spend Assistant brain.
 *
 * <p>When an OpenAI-compatible LLM is configured ({@code ai.api-key} present) the
 * question is answered by the model through {@code {base-url}/chat/completions},
 * with the live expense context injected into the system prompt so it can answer
 * both general questions and expense/budget/claim/policy questions.
 *
 * <p>When no key is configured — or the call times out / errors — the endpoint
 * degrades to a deterministic, intent-gated LOCAL RULES answer so the UI always
 * gets an HTTP 200 with a usable reply.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssistantService {

    private static final String LOCAL_MODEL = "local-rules";

    /** Projected burn at/above this percentage is reported as {@code WARNING} (not yet over). */
    private static final int WARNING_BURN_PERCENT = 80;

    /** First numeric token in a "what if" prompt, tolerating thousands separators. */
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)");

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final AssistantChatMessageMapper assistantChatMessageMapper;
    private final EmployeeClient employeeClient;
    private final BudgetClient budgetClient;
    private final ExpenseClaimMapper claimMapper;

    /** Whether an AI key is configured (used to drive the UI mode badge). */
    public boolean isAiConfigured() {
        return StringUtils.hasText(aiProperties.getApiKey());
    }

    /** Status payload for {@code GET /claim/assistant/status}. */
    public Map<String, Object> status() {
        boolean ai = isAiConfigured();
        return Map.of(
                "mode", ai ? "AI" : "LOCAL_RULES",
                "model", ai ? aiProperties.getModel() : LOCAL_MODEL);
    }

    /**
     * Answer a question for the authenticated {@code userId}: persist the user turn,
     * generate the reply, persist the reply, then return it enriched with the stored
     * message ids + timestamp. The {@code userId} comes from the JWT (request
     * attribute), never from the body, so it can never be spoofed by the client.
     */
    public AssistantReply chat(Long userId, AssistantChatRequest request) {
        String question = request == null ? null : request.getQuestion();
        AssistantContext context = request == null ? null : request.getContext();

        // No question → prompt the user, but do not pollute the history with an empty turn.
        if (!StringUtils.hasText(question)) {
            return local("Please type a question — I can help with expense claims, department budgets, "
                    + "single-claim limits and company expense policy.", context, null);
        }

        String asked = question.trim();
        AssistantChatMessage userMessage = store(userId, "user", asked);
        AssistantReply reply = resolveReply(userId, asked, context);
        AssistantChatMessage assistantMessage = store(userId, "assistant", reply.getAnswer());

        reply.setUserId(userId);
        reply.setUserMessageId(userMessage.getId());
        reply.setAssistantMessageId(assistantMessage.getId());
        reply.setCreatedAt(assistantMessage.getCreatedAt());
        return reply;
    }

    /**
     * Route the question to the right engine: a "what if"/"simulate" prompt is
     * answered deterministically from the caller's real budget with a
     * {@code WHAT_IF_SIMULATOR} card; everything else goes to the AI/local engine.
     */
    private AssistantReply resolveReply(Long userId, String question, AssistantContext context) {
        if (isSimulationIntent(question)) {
            return simulationReply(userId, question);
        }
        return answer(question, context);
    }

    /** All messages owned by {@code userId}, oldest first. */
    public List<AssistantMessageView> history(Long userId) {
        LambdaQueryWrapper<AssistantChatMessage> query = new LambdaQueryWrapper<AssistantChatMessage>()
                .eq(AssistantChatMessage::getUserId, userId)
                .orderByAsc(AssistantChatMessage::getCreatedAt)
                .orderByAsc(AssistantChatMessage::getId);
        return assistantChatMessageMapper.selectList(query).stream()
                .map(this::toView)
                .collect(Collectors.toList());
    }

    /** Delete every message owned by {@code userId}; other users are never touched. */
    public int clearHistory(Long userId) {
        return assistantChatMessageMapper.delete(
                new LambdaQueryWrapper<AssistantChatMessage>()
                        .eq(AssistantChatMessage::getUserId, userId));
    }

    // ---------------------------------------------------------- SIMULATION ---

    /**
     * Read-only "what-if" projection for {@code userId}.
     *
     * <p>Reads the caller's live department budget ({@link BudgetClient}), their
     * profile + single-claim limit ({@link EmployeeClient}) and their existing claims
     * ({@link ExpenseClaimMapper}), then projects the impact of a hypothetical spend.
     *
     * <p><b>Strict read-only guarantee:</b> this method never inserts, updates or
     * deletes a claim or budget row — it issues only {@code SELECT}s (plus one cached
     * provider GET), so the ledger and balances are untouched by a simulation.
     *
     * @throws BizException(400) only when {@code amount} is missing/negative (the
     *         controller rejects such payloads with a real HTTP 400 before this runs).
     */
    public BudgetSimulationView simulate(Long userId, AssistantSimulateRequest request) {
        BigDecimal amount = request == null ? null : request.getAmount();
        if (amount == null || amount.signum() < 0) {
            throw new BizException(400, "Simulation 'amount' must be a non-negative number");
        }
        String category = request.getCategory() == null ? null : request.getCategory().trim();
        if (category != null && category.isEmpty()) {
            category = null;
        }

        EmployeeDTO employee = fetchEmployeeQuietly(userId);
        Long departmentId = employee == null ? null : employee.getDepartmentId();
        BigDecimal singleLimit = employee == null ? null : employee.getSingleLimit();

        BudgetDTO budget = departmentId == null ? null : fetchBudgetQuietly(departmentId);
        List<ExpenseClaim> claims = fetchClaimsQuietly(userId);

        return project(amount, category, budget, singleLimit, claims);
    }

    /**
     * A degraded, disabled-safe simulation used by the Sentinel block/fallback paths
     * so the caller still receives a well-formed card instead of an error.
     */
    public BudgetSimulationView degradedSimulation(AssistantSimulateRequest request) {
        BigDecimal amount = request == null ? null : request.getAmount();
        BudgetSimulationView view = new BudgetSimulationView();
        view.setAmount(money2(nz(amount)));
        view.setCategory(request == null ? null : request.getCategory());
        view.setCurrentBudgetTotal(money2(BigDecimal.ZERO));
        view.setCurrentUsed(money2(BigDecimal.ZERO));
        view.setCurrentRemaining(money2(BigDecimal.ZERO));
        view.setProjectedUsed(money2(nz(amount)));
        view.setProjectedRemaining(money2(BigDecimal.ZERO));
        view.setProjectedBurnPercent(0);
        view.setSingleClaimLimit(null);
        view.setWithinSingleClaimLimit(true);
        view.setWithinBudget(true);
        view.setStatus("SAFE");
        view.setExplanation("The simulation service is temporarily degraded; please retry in a moment.");
        return view;
    }

    /** Apply the raw budget/limit/claim inputs to produce the projected figures. */
    private BudgetSimulationView project(BigDecimal amount, String category, BudgetDTO budget,
                                         BigDecimal singleLimit, List<ExpenseClaim> claims) {
        boolean budgetKnown = budget != null;
        BigDecimal total = budgetKnown ? nz(budget.getTotalBudget()) : BigDecimal.ZERO;
        BigDecimal used = budgetKnown ? nz(budget.getUsedBudget()) : BigDecimal.ZERO;
        BigDecimal remaining = budgetKnown ? nz(budget.getRemainingBudget()) : BigDecimal.ZERO;

        BigDecimal projectedUsed = used.add(amount);
        BigDecimal projectedRemaining = total.subtract(projectedUsed);
        int burnPercent = total.signum() > 0
                ? projectedUsed.multiply(BigDecimal.valueOf(100))
                        .divide(total, 0, RoundingMode.HALF_UP).intValue()
                : 0;

        boolean withinSingleClaimLimit = singleLimit == null || amount.compareTo(singleLimit) <= 0;
        boolean withinBudget = !budgetKnown || projectedUsed.compareTo(total) <= 0;

        String status;
        if (!withinSingleClaimLimit || (budgetKnown && !withinBudget)) {
            status = "EXCEEDS_LIMIT";
        } else if (budgetKnown && burnPercent >= WARNING_BURN_PERCENT) {
            status = "WARNING";
        } else {
            status = "SAFE";
        }

        BudgetSimulationView view = new BudgetSimulationView();
        view.setAmount(money2(amount));
        view.setCategory(category);
        view.setCurrentBudgetTotal(money2(total));
        view.setCurrentUsed(money2(used));
        view.setCurrentRemaining(money2(remaining));
        view.setProjectedUsed(money2(projectedUsed));
        view.setProjectedRemaining(money2(projectedRemaining));
        view.setProjectedBurnPercent(burnPercent);
        view.setSingleClaimLimit(singleLimit == null ? null : money2(singleLimit));
        view.setWithinSingleClaimLimit(withinSingleClaimLimit);
        view.setWithinBudget(withinBudget);
        view.setStatus(status);
        view.setExplanation(explain(status, amount, category, total, used, projectedUsed,
                projectedRemaining, burnPercent, singleLimit, budgetKnown, claims));
        return view;
    }

    /** Concise, human-readable summary of the projected budget + policy impact. */
    private String explain(String status, BigDecimal amount, String category, BigDecimal total,
                           BigDecimal used, BigDecimal projectedUsed, BigDecimal projectedRemaining,
                           int burnPercent, BigDecimal singleLimit, boolean budgetKnown,
                           List<ExpenseClaim> claims) {
        String label = StringUtils.hasText(category) ? category : "claim";
        String sim = "Simulating a " + money(amount) + " " + label + " claim: ";

        if (!budgetKnown) {
            return sim + "your department budget is currently unavailable, so only your single-claim "
                    + "limit can be checked"
                    + (singleLimit != null ? " (limit " + money(singleLimit) + ")." : ".")
                    + claimNote(claims);
        }

        String state = "used moves from " + money(used) + " to " + money(projectedUsed)
                + " (" + burnPercent + "% of " + money(total) + "), leaving "
                + money(projectedRemaining) + ".";

        String body;
        if ("EXCEEDS_LIMIT".equals(status)) {
            if (singleLimit != null && amount.compareTo(singleLimit) > 0) {
                body = sim + "it exceeds your single-claim limit of " + money(singleLimit)
                        + " — split it into smaller claims or reduce the amount.";
            } else {
                body = sim + "it would push the department over budget — " + state
                        + " Reduce the amount to stay within the quarterly allocation.";
            }
        } else if ("WARNING".equals(status)) {
            body = sim + state + " That is at or above " + WARNING_BURN_PERCENT
                    + "% of the quarterly allocation — close to the cap.";
        } else {
            body = sim + state + (singleLimit != null
                    ? " Within your " + money(singleLimit) + " single-claim limit." : "");
        }
        return body + claimNote(claims);
    }

    /** Short note proving the existing claims were considered (read-only). */
    private String claimNote(List<ExpenseClaim> claims) {
        if (claims == null || claims.isEmpty()) {
            return "";
        }
        long pending = claims.stream().filter(c -> isPendingStatus(c.getStatus())).count();
        return " You currently have " + claims.size() + (claims.size() == 1 ? " claim" : " claims")
                + " on record" + (pending > 0 ? " (" + pending + " pending review)" : "") + ".";
    }

    // ------------------------------------------------- chat "what if" flow ---

    /** True when the question asks for a hypothetical budget simulation. */
    private boolean isSimulationIntent(String question) {
        String q = question == null ? "" : question.toLowerCase();
        return has(q, "what if", "what-if", "whatif", "simulate", "simulation", "what happens if");
    }

    /** Deterministic simulation answer + {@code WHAT_IF_SIMULATOR} card, or a prompt for the amount. */
    private AssistantReply simulationReply(Long userId, String question) {
        BigDecimal amount = parseAmount(question);
        if (amount == null) {
            return local("Sure — tell me the amount to simulate, for example \"What if I spend 1500 on "
                    + "travel?\", and I will project the budget and policy impact. You can also open the "
                    + "What-If simulator on the dashboard.", null);
        }
        AssistantSimulateRequest request = new AssistantSimulateRequest();
        request.setAmount(amount);
        request.setCategory(inferCategory(question.toLowerCase()));

        BudgetSimulationView view = simulate(userId, request);
        AssistantReply reply = reply("SIMULATION", view.getExplanation(), LOCAL_MODEL, null);
        reply.setCard(AssistantCard.whatIfSimulator(view));
        return reply;
    }

    /** First numeric token in the question (thousands separators tolerated). */
    private BigDecimal parseAmount(String question) {
        Matcher matcher = AMOUNT_PATTERN.matcher(question == null ? "" : question);
        if (!matcher.find()) {
            return null;
        }
        try {
            return new BigDecimal(matcher.group(1).replace(",", "")).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Best-effort scenario label from the question text. */
    private String inferCategory(String q) {
        if (has(q, "travel", "flight", "trip", "air", "taxi", "train", "hotel", "accommodation")) {
            return "Travel";
        }
        if (has(q, "equipment", "laptop", "device", "hardware", "monitor", "phone", "gear")) {
            return "Equipment";
        }
        if (has(q, "meal", "food", "lunch", "dinner", "client", "dining", "restaurant")) {
            return "Meals";
        }
        if (has(q, "office", "supplies", "stationery", "stationary")) {
            return "Office";
        }
        return "Other";
    }

    private EmployeeDTO fetchEmployeeQuietly(Long employeeId) {
        try {
            Result<EmployeeDTO> result = employeeClient.getEmployee(employeeId);
            return result != null && result.getCode() == Result.SUCCESS_CODE ? result.getData() : null;
        } catch (Exception ex) {
            log.warn("Simulation could not read employee {}: {}", employeeId, ex.getMessage());
            return null;
        }
    }

    private BudgetDTO fetchBudgetQuietly(Long departmentId) {
        try {
            Result<BudgetDTO> result = budgetClient.getBudget(departmentId);
            return result != null && result.getCode() == Result.SUCCESS_CODE ? result.getData() : null;
        } catch (Exception ex) {
            log.warn("Simulation could not read budget {}: {}", departmentId, ex.getMessage());
            return null;
        }
    }

    private List<ExpenseClaim> fetchClaimsQuietly(Long employeeId) {
        try {
            return claimMapper.selectList(new LambdaQueryWrapper<ExpenseClaim>()
                    .eq(ExpenseClaim::getEmployeeId, employeeId));
        } catch (Exception ex) {
            log.warn("Simulation could not read claims for {}: {}", employeeId, ex.getMessage());
            return List.of();
        }
    }

    private boolean isPendingStatus(String status) {
        return "PENDING".equals(status) || "PENDING_REVIEW".equals(status);
    }

    /** Try the LLM, then fall back to local rules. Never throws. */
    private AssistantReply answer(String question, AssistantContext context) {
        if (isAiConfigured()) {
            try {
                String answer = callLlm(question, context);
                if (StringUtils.hasText(answer)) {
                    return reply("AI", answer.trim(), aiProperties.getModel(), null);
                }
                return local(question, context, "AI returned an empty answer; used local rules instead.");
            } catch (Exception ex) {
                log.warn("LLM call failed ({}); degrading to LOCAL RULES", ex.getMessage());
                return local(question, context,
                        "AI unavailable (" + ex.getMessage() + "); used local rules instead.");
            }
        }
        return local(question, context, null);
    }

    /** Persist one conversation turn owned by {@code userId}. */
    private AssistantChatMessage store(Long userId, String role, String content) {
        AssistantChatMessage message = new AssistantChatMessage();
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        message.setCreatedAt(LocalDateTime.now());
        assistantChatMessageMapper.insert(message);
        return message;
    }

    private AssistantMessageView toView(AssistantChatMessage message) {
        AssistantMessageView view = new AssistantMessageView();
        view.setId(message.getId());
        view.setRole(message.getRole());
        view.setContent(message.getContent());
        view.setCreatedAt(message.getCreatedAt());
        return view;
    }

    /** Local fallback answer (also reused by the Sentinel fallback in the controller). */
    public AssistantReply local(String question, AssistantContext context, String notice) {
        return localAnswer(StringUtils.hasText(question) ? question : "", context, notice);
    }

    // ------------------------------------------------------------------ LLM ---

    private String callLlm(String question, AssistantContext context) throws Exception {
        String url = trimTrailingSlash(aiProperties.getBaseUrl()) + "/chat/completions";

        Map<String, Object> body = Map.of(
                "model", aiProperties.getModel(),
                "temperature", 0.3,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt(context)),
                        Map.of("role", "user", "content", question)));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(aiProperties.getApiKey());

        ResponseEntity<String> response =
                buildRestTemplate().postForEntity(url, new HttpEntity<>(body, headers), String.class);

        JsonNode root = objectMapper.readTree(response.getBody());
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        return content.isMissingNode() || content.isNull() ? null : content.asText();
    }

    /** Fresh RestTemplate per call so a hot-refreshed timeout is always honoured. */
    private RestTemplate buildRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeout = Math.max(1000, aiProperties.getTimeoutMs());
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return new RestTemplate(factory);
    }

    private String systemPrompt(AssistantContext context) {
        StringBuilder sb = new StringBuilder()
                .append("You are the \"Spend Assistant\" for an enterprise expense-reimbursement platform. ")
                .append("You may answer general questions helpfully and concisely, and you are especially ")
                .append("accurate about expense claims, department budgets, single-claim limits and company ")
                .append("expense policy. When the user asks about their own figures, rely on the live context ")
                .append("below and never invent numbers; if the context is missing, say so. Keep answers brief.")
                .append("\n\nExpense policy: claims are submitted as PENDING_REVIEW and approved or rejected by a ")
                .append("manager (rejections carry a reason); employees can cancel their own pending claim, which ")
                .append("refunds any reserved budget. A receipt/attachment is optional when submitting.");
        if (context != null) {
            sb.append("\n\nLive context:\n").append(contextSummary(context));
        }
        return sb.toString();
    }

    private String contextSummary(AssistantContext context) {
        StringBuilder sb = new StringBuilder();
        AssistantContext.Employee emp = context.getEmployee();
        AssistantContext.Budget budget = context.getBudget();
        AssistantContext.Stats stats = context.getStats();

        if (emp != null) {
            sb.append("- Employee: ").append(nz(emp.getEmpName(), "unknown"))
                    .append(", department: ").append(nz(emp.getDepartmentName(), "unknown"))
                    .append(", role: ").append(nz(emp.getRole(), "unknown"))
                    .append(", single-claim limit: ").append(money(emp.getSingleLimit())).append('\n');
        }
        if (budget != null) {
            sb.append("- Budget (").append(nz(budget.getFiscalQuarter(), "n/a")).append("): total ")
                    .append(money(budget.getTotalBudget())).append(", used ")
                    .append(money(budget.getUsedBudget())).append(", remaining ")
                    .append(money(budget.getRemainingBudget())).append('\n');
        }
        if (stats != null) {
            sb.append("- Claims: ").append(stats.getClaimCount()).append(" total, ")
                    .append(stats.getApproved()).append(" approved, ")
                    .append(stats.getPending()).append(" pending review, ")
                    .append(stats.getRejected()).append(" rejected, ")
                    .append(stats.getCancelled()).append(" cancelled; requested total ")
                    .append(money(stats.getAmountTotal())).append('\n');
        }
        return sb.toString();
    }

    // ---------------------------------------------------------- LOCAL RULES ---

    private AssistantReply localAnswer(String question, AssistantContext context, String notice) {
        String q = question.toLowerCase();
        AssistantContext.Employee emp = context == null ? null : context.getEmployee();
        AssistantContext.Budget budget = context == null ? null : context.getBudget();
        AssistantContext.Stats stats = context == null ? null : context.getStats();

        if (emp == null) {
            return local("Please sign in first — I need your employee profile and department "
                    + "to answer budget questions.", notice);
        }

        if (has(q, "help", "what can you", "what can i ask", "options", "what do you do")) {
            return local("I answer questions about your department budget (total, used, remaining), your "
                    + "single-claim limit, your claims and company expense policy. Try: \"How much budget is left?\".",
                    notice);
        }
        if (has(q, "limit", "cap", "maximum", "max per", "single-claim", "single claim")) {
            return local("Your single-claim limit is " + money(emp.getSingleLimit())
                    + ". Claims above this limit cannot be submitted.", notice);
        }
        if (has(q, "receipt", "attachment", "attach", "upload", "photo", "screenshot", "proof")) {
            return local("A receipt or supporting file is optional when you submit a claim. Attach it on the "
                    + "New Claim screen and it is stored with the claim, then shown under ATTACHMENTS in the "
                    + "Claim Details view; claims without a receipt can still be reviewed.", notice);
        }
        if ((has(q, "policy", "rule", "rules", "workflow", "guideline", "requirement")
                && has(q, "approv", "reject", "pending", "review", "claim", "expense", "submit"))
                || has(q, "approval process", "rejection", "why was my claim", "why is my claim")) {
            return local("Claims follow this workflow: you submit → the claim starts PENDING_REVIEW (or "
                    + "APPROVED when it is within the auto-approve threshold) → your manager can Approve, "
                    + "Reject (with a reason) or Edit it, and you can Cancel your own pending claim at any time, "
                    + "which refunds any budget already deducted. Amounts above your single-claim limit of "
                    + money(emp.getSingleLimit()) + " cannot be submitted.", notice);
        }
        if (has(q, "claim", "reimburs", "pending", "approved", "reject", "cancel", "submission")) {
            return local(claimSummary(stats), notice);
        }
        if (has(q, "remaining", "left", "balance", "available", "leftover", "room")) {
            if (budget == null) return local(noBudget(), notice);
            return local("Your department (" + nz(budget.getDepartmentName(), "n/a") + ") has "
                    + money(budget.getRemainingBudget()) + " remaining for " + nz(budget.getFiscalQuarter(), "n/a")
                    + ", out of " + money(budget.getTotalBudget()) + " allocated.", notice);
        }
        if (has(q, "used", "spent", "spend", "consumed", "consumption")) {
            if (budget == null) return local(noBudget(), notice);
            int pct = stats == null ? 0 : stats.getUsedPercent();
            return local("You have used " + money(budget.getUsedBudget()) + " of "
                    + money(budget.getTotalBudget()) + " (" + pct + "% consumed). Remaining: "
                    + money(budget.getRemainingBudget()) + ".", notice);
        }
        if (has(q, "total", "allocated", "allocation", "quota")) {
            if (budget == null) return local(noBudget(), notice);
            return local(nz(budget.getDepartmentName(), "Your department") + " was allocated "
                    + money(budget.getTotalBudget()) + " for " + nz(budget.getFiscalQuarter(), "n/a") + ", of "
                    + "which " + money(budget.getUsedBudget()) + " is used.", notice);
        }
        if (has(q, "budget")) {
            if (budget == null) return local(noBudget(), notice);
            return local(overview(emp, budget, stats), notice);
        }
        if (has(q, "department", "dept", "team")) {
            return local("You belong to " + nz(emp.getDepartmentName(), "a department") + " as "
                    + nz(emp.getRole(), "STAFF") + "."
                    + (budget != null ? " The quarterly budget is " + money(budget.getTotalBudget()) + " for "
                    + nz(budget.getFiscalQuarter(), "n/a") + "." : ""), notice);
        }
        if (has(q, "overview", "summary", "summarise", "summarize", "snapshot", "recap", "rundown", "status",
                "everything", "how am i doing", "tell me about my")) {
            return local(budget != null ? overview(emp, budget, stats) : overviewNoBudget(emp, stats), notice);
        }

        // Out of scope: never dump budget/claim data for unmatched questions.
        return local("That question is outside what I can help with — I'm the Spend Assistant, so I only cover "
                + "expense claims, department budgets, your single-claim limit and company expense policy, not "
                + "general topics like currency exchange rates or trivia. Try asking me: \"How much budget is "
                + "left?\", \"What is my single-claim limit?\" or \"How many claims are pending review?\".", notice);
    }

    private String claimSummary(AssistantContext.Stats stats) {
        if (stats == null || stats.getClaimCount() == 0) {
            return "You have no claims on record yet. Submit one from the Claim Center and I can summarise it here.";
        }
        StringBuilder sb = new StringBuilder("You have ").append(stats.getClaimCount())
                .append(stats.getClaimCount() == 1 ? " claim" : " claims").append(": ");
        StringBuilder parts = new StringBuilder();
        appendPart(parts, stats.getApproved(), "approved");
        appendPart(parts, stats.getPending(), "pending review");
        appendPart(parts, stats.getRejected(), "rejected");
        appendPart(parts, stats.getCancelled(), "cancelled");
        sb.append(parts.length() == 0 ? "none in progress" : parts.toString())
                .append(". Total requested ").append(money(stats.getAmountTotal())).append('.');
        return sb.toString();
    }

    private void appendPart(StringBuilder sb, int count, String label) {
        if (count > 0) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(count).append(' ').append(label);
        }
    }

    private String overview(AssistantContext.Employee emp, AssistantContext.Budget budget,
                            AssistantContext.Stats stats) {
        int pct = stats == null ? 0 : stats.getUsedPercent();
        int claims = stats == null ? 0 : stats.getClaimCount();
        return nz(emp.getEmpName(), "You") + " · " + nz(budget.getDepartmentName(), "Department") + " ("
                + nz(budget.getFiscalQuarter(), "n/a") + "): " + money(budget.getRemainingBudget()) + " remaining of "
                + money(budget.getTotalBudget()) + " (" + pct + "% used). Single-claim limit "
                + money(emp.getSingleLimit()) + ". " + claims + (claims == 1 ? " claim" : " claims") + " on record.";
    }

    private String overviewNoBudget(AssistantContext.Employee emp, AssistantContext.Stats stats) {
        int claims = stats == null ? 0 : stats.getClaimCount();
        return nz(emp.getEmpName(), "You") + " · " + nz(emp.getDepartmentName(), "Department")
                + ": I could not read the department budget yet. " + claims
                + (claims == 1 ? " claim" : " claims") + " on record.";
    }

    private String noBudget() {
        return "I could not load your department budget — please make sure service-budget is running.";
    }

    // ------------------------------------------------------------- helpers ---

    private AssistantReply reply(String source, String answer, String model, String notice) {
        AssistantReply reply = new AssistantReply();
        reply.setSource(source);
        reply.setAnswer(answer);
        reply.setModel(model);
        reply.setNotice(notice);
        return reply;
    }

    private AssistantReply local(String answer, String notice) {
        return reply("LOCAL_RULES", answer, LOCAL_MODEL, notice);
    }

    private boolean has(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) return true;
        }
        return false;
    }

    private String nz(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** Round a monetary value to 2 decimals for JSON output. */
    private BigDecimal money2(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP);
    }

    private String money(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString() + " CNY";
    }

    private String trimTrailingSlash(String url) {
        String trimmed = url == null ? "" : url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
