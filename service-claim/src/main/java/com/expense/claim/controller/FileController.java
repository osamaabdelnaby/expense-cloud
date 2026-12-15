package com.expense.claim.controller;

import com.expense.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/claims")
public class FileController {

    @Value("${expense.upload-path:./uploads/claims/}")
    private String uploadPath;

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
            // e.g., /service-claim/uploads/xxx.jpg
            String fileUrl = "/service-claim/uploads/" + newFilename;
            log.info("File uploaded successfully: {}", fileUrl);
            return Result.success(fileUrl);
        } catch (IOException e) {
            log.error("File upload failed", e);
            return Result.fail("File upload failed: " + e.getMessage());
        }
    }
}
