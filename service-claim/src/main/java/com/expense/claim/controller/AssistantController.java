package com.expense.claim.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.expense.claim.config.AssistantAuthInterceptor;
import com.expense.claim.dto.AssistantChatRequest;
import com.expense.claim.dto.AssistantMessageView;
import com.expense.claim.dto.AssistantSimulateRequest;
import com.expense.claim.service.AssistantService;
import com.expense.common.result.Result;
import com.expense.common.vo.AssistantReply;
import com.expense.common.vo.BudgetSimulationView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Spend Assistant chat endpoints (protected at the gateway via JWT).
 *
 * <p>Every endpoint binds {@code userId} from the request attribute set by
 * {@link AssistantAuthInterceptor} — i.e. the verified JWT subject — so history is
 * always read/written strictly for the authenticated caller. The request body is
 * never trusted for identity.
 *
 * <p>{@code /status} and {@code /chat} always answer with {@code HTTP 200} and a
 * {@code Result} envelope: a missing key, an unreachable LLM or a Sentinel block all
 * degrade to a local answer. Only a missing/invalid token yields {@code 401} (from
 * the gateway, or from the interceptor on a direct hit).
 */
@Slf4j
@RestController
@RequestMapping("/claim/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService assistantService;

    /** UI mode probe: {@code { mode: "AI"|"LOCAL_RULES", model }}. */
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.success(assistantService.status());
    }

    /** Answer a question via the configured LLM, else the local rule engine. */
    @PostMapping("/chat")
    @SentinelResource(value = "assistantChat",
            blockHandler = "chatBlockHandler",
            fallback = "chatFallback")
    public Result<AssistantReply> chat(
            @RequestAttribute(AssistantAuthInterceptor.USER_ID_ATTRIBUTE) Long userId,
            @RequestBody AssistantChatRequest request) {
        return Result.success(assistantService.chat(userId, request));
    }

    /** The authenticated user's saved conversation, oldest first (empty → {@code []}). */
    @GetMapping("/history")
    public Result<List<AssistantMessageView>> history(
            @RequestAttribute(AssistantAuthInterceptor.USER_ID_ATTRIBUTE) Long userId) {
        return Result.success(assistantService.history(userId));
    }

    /** Delete only the authenticated user's conversation; returns the deleted count. */
    @DeleteMapping("/history")
    public Result<Integer> clearHistory(
            @RequestAttribute(AssistantAuthInterceptor.USER_ID_ATTRIBUTE) Long userId) {
        return Result.success(assistantService.clearHistory(userId));
    }

    /**
     * Read-only "what-if" budget simulation for the authenticated user.
     *
     * <p>Never mutates claim or budget data. The {@code amount} boundary is validated
     * here so an invalid payload yields a genuine {@code HTTP 400} (not a 200 envelope);
     * a downstream fault degrades to a safe card via the Sentinel fallback.
     */
    @PostMapping("/simulate")
    @SentinelResource(value = "assistantSimulate",
            blockHandler = "simulateBlockHandler",
            fallback = "simulateFallback")
    public ResponseEntity<Result<BudgetSimulationView>> simulate(
            @RequestAttribute(AssistantAuthInterceptor.USER_ID_ATTRIBUTE) Long userId,
            @RequestBody(required = false) AssistantSimulateRequest request) {
        if (request == null || request.getAmount() == null
                || request.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body(Result.fail(400,
                    "Invalid simulation payload: 'amount' must be a non-negative number"));
        }
        return ResponseEntity.ok(Result.success(assistantService.simulate(userId, request)));
    }

    /** Flow-limited: return a safe, well-formed card instead of a hard block. */
    public ResponseEntity<Result<BudgetSimulationView>> simulateBlockHandler(
            Long userId, AssistantSimulateRequest request, BlockException ex) {
        log.warn("Assistant simulate blocked by Sentinel flow rule: {}", ex.getClass().getSimpleName());
        return ResponseEntity.ok(Result.success(assistantService.degradedSimulation(request)));
    }

    /** A downstream fault degrades to a safe card instead of a 500. */
    public ResponseEntity<Result<BudgetSimulationView>> simulateFallback(
            Long userId, AssistantSimulateRequest request, Throwable ex) {
        log.warn("Assistant simulate degraded to fallback: {}", ex.getMessage());
        return ResponseEntity.ok(Result.success(assistantService.degradedSimulation(request)));
    }

    /** Flow-limited: still answer locally so the widget never breaks. */
    public Result<AssistantReply> chatBlockHandler(Long userId, AssistantChatRequest request, BlockException ex) {
        log.warn("Assistant chat blocked by Sentinel flow rule: {}", ex.getClass().getSimpleName());
        return Result.success(assistantService.local(
                request == null ? null : request.getQuestion(),
                request == null ? null : request.getContext(),
                "Request throttled by Sentinel flow rule; used local rules instead."));
    }

    /** A downstream fault degrades to a local answer instead of a 500. */
    public Result<AssistantReply> chatFallback(Long userId, AssistantChatRequest request, Throwable ex) {
        log.warn("Assistant chat degraded to fallback: {}", ex.getMessage());
        return Result.success(assistantService.local(
                request == null ? null : request.getQuestion(),
                request == null ? null : request.getContext(),
                "Assistant degraded; used local rules instead."));
    }
}
