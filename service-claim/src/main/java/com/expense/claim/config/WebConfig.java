package com.expense.claim.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AssistantAuthInterceptor assistantAuthInterceptor;

    @Value("${expense.upload-path:./uploads/claims/}")
    private String uploadPath;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Every Spend Assistant endpoint binds its user id from the authenticated
        // request context, so the whole subtree is guarded by the JWT interceptor.
        registry.addInterceptor(assistantAuthInterceptor)
                .addPathPatterns("/claim/assistant/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        File directory = new File(uploadPath);
        if (!directory.exists()) {
            directory.mkdirs();
        }
        
        String absolutePath = directory.getAbsolutePath();
        if (!absolutePath.endsWith(File.separator)) {
            absolutePath += File.separator;
        }

        // Expose the upload directory at /uploads/**
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + absolutePath);
    }
}
