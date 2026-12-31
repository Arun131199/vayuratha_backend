package com.vayurathaEcom.vayuecom.config;

import com.vayurathaEcom.vayuecom.security.OwnerInterceptor;
import com.vayurathaEcom.vayuecom.security.integrity.PlayIntegrityInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcSecurityConfig implements WebMvcConfigurer {

    private final com.vayurathaEcom.vayuecom.service.activity.ActivityLogInterceptor activityLogInterceptor;
    private final OwnerInterceptor ownerInterceptor;
    private final PlayIntegrityInterceptor playIntegrityInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(activityLogInterceptor).addPathPatterns("/api/**");
        registry.addInterceptor(ownerInterceptor).addPathPatterns("/api/**");
        // Only what the two Android apps call. The dashboard shares /api/otp/send, so OtpController checks that one itself.
        // The same list is in the apps: vayuratha-ecom/utils/appIntegrity.js and voneOperators/src/lib/appIntegrity.ts
        registry.addInterceptor(playIntegrityInterceptor).addPathPatterns(
                "/api/auth/login", "/api/auth/mobile/send-otp", "/api/auth/mobile/login", "/api/auth/google", "/api/auth/register", "/api/auth/reset-password",
                "/api/v1/pilot-auth/send-otp",
                "/api/v1/payment/create-order", "/api/v1/service-enrollments/payment/create-order",
                "/api/v1/courses/enrollments/*/payment/create", "/api/v1/rpce-enroll/*/payment/create");
    }
}
