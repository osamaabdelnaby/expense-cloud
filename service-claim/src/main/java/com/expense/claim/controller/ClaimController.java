package com.expense.claim.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.expense.claim.dto.ClaimSubmitRequest;
import com.expense.claim.dto.ClaimUpdateRequest;
import com.expense.claim.service.ClaimService;
import com.expense.common.result.Result;
import com.expense.common.vo.ClaimVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Claim orchestration endpoints (protected at the gateway via JWT).
 */
@Slf4j
@RestController
@RequestMapping("/claim")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    @Value("${expense.upload-path:./uploads/claims/}")
    private String uploadPath;

    /** Core orchestration: returns the aggregated claim view. */
    @PostMapping("/submit")
    public Result<ClaimVO> submit(@RequestBody ClaimSubmitRequest request) {
        return Result.success(claimService.submit(request));
    }

    /** Reimbursement history enriched with employee & budget info. */
    @GetMapping("/list/{empId}")
    public Result<List<ClaimVO>> list(@PathVariable Long empId) {
        return Result.success(claimService.listByEmployee(empId));
    }

    /**
     * Organisation-wide claim ledger, newest first — the manager visibility view.
     * Kept separate from {@code /list/{empId}} so the staff personal scope is
     * untouched.
     */
    @GetMapping("/list")
    public Result<List<ClaimVO>> listAll() {
        return Result.success(claimService.listAll());
    }

    /** Approve a PENDING claim (budget stays reserved). */
    @PostMapping("/approve/{claimId}")
    public Result<ClaimVO> approve(@PathVariable Long claimId) {
        return Result.success(claimService.approve(claimId));
    }

    /** Reject a PENDING claim and refund its reserved budget. */
    @PostMapping("/reject/{claimId}")
    public Result<ClaimVO> reject(@PathVariable Long claimId,
                                  @RequestParam(required = false) String reason) {
        return Result.success(claimService.reject(claimId, reason));
    }

    /** Cancel a PENDING or APPROVED claim and refund its budget. */
    @PostMapping("/cancel/{claimId}")
    public Result<ClaimVO> cancel(@PathVariable Long claimId) {
        return Result.success(claimService.cancel(claimId));
    }

    /** Edit a PENDING claim's category / amount / description (rejected otherwise). */
    @PutMapping("/{claimId}")
    public Result<ClaimVO> update(@PathVariable Long claimId,
                                  @RequestBody ClaimUpdateRequest request) {
        return Result.success(claimService.update(claimId, request));
    }

    /**
     * Fault-injection endpoint proving Sentinel flow control (blockHandler) and
     * circuit breaking (fallback). Call with {@code /claim/degrade/true} to force
     * the fallback path.
     */
    @GetMapping("/degrade/{fail}")
    @SentinelResource(value = "claimDegrade",
            blockHandler = "degradeBlockHandler",
            fallback = "degradeFallback")
    public Result<String> degrade(@PathVariable Boolean fail) {
        if (Boolean.TRUE.equals(fail)) {
            throw new IllegalStateException("Injected fault for Sentinel fallback demo");
        }
        return Result.success("service-claim is healthy");
    }

    /**
     * Optional receipt / picture upload. Validates MIME type and size, then
     * saves to the local upload directory.
     */
    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return Result.fail("File is empty");
        }

        // Validate file type
        String contentType = file.getContentType();
        if (contentType == null || (!contentType.equals("image/jpeg") &&
                !contentType.equals("image/png") &&
                !contentType.equals("image/webp"))) {
            return Result.fail("Unsupported file type. Only JPEG, PNG, and WEBP are allowed.");
        }

        // Validate file size (10MB)
        if (file.getSize() > 10 * 1024 * 1024) {
            return Result.fail("File size exceeds 10MB limit.");
        }

        try {
            File directory = new File(uploadPath);
            if (!directory.exists()) {
                directory.mkdirs();
            }

            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String newFilename = UUID.randomUUID().toString() + extension;
            File dest = new File(directory.getAbsolutePath() + File.separator + newFilename);
            file.transferTo(dest);

            // Return the relative URL that will be served via the gateway
            // Note: the path starts with /service-claim so the gateway routes it back here
            String fileUrl = "/service-claim/uploads/" + newFilename;
            log.info("File uploaded successfully: {}", fileUrl);
            return Result.success(fileUrl);
        } catch (IOException e) {
            log.error("File upload failed", e);
            return Result.fail("File upload failed: " + e.getMessage());
        }
    }

    /** Invoked when a Sentinel flow rule blocks the call. */
    public Result<String> degradeBlockHandler(Boolean fail, BlockException ex) {
        return Result.fail(429, "Request blocked by Sentinel flow rule: " + ex.getClass().getSimpleName());
    }

    /** Invoked when the guarded method throws. */
    public Result<String> degradeFallback(Boolean fail, Throwable ex) {
        return Result.fail(503, "service-claim degraded (fallback): " + ex.getMessage());
    }
}
