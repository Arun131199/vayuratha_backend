package com.vayurathaEcom.vayuecom.config;

import com.vayurathaEcom.vayuecom.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import java.io.IOException;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception{
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                 "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/google",
                                "/api/auth/refresh",
                                "/api/admin/auth/login",
                                "/api/otp/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/api/v1/search/**",
                                "/api/auth/**",
                                "/api/admin/auth/login/verify-device",
                                // Meta (Instagram) webhooks - verified by verify-token and signature in the controller
                                "/api/webhooks/**",
                                "/api/admin/**",
                                "/api/mobile/**",
                                "/api/webhooks/**",
                                "/api/admin/**",
                                "/api/mobile/**",
                                "/error"

                        ).permitAll()

                        .requestMatchers(HttpMethod.PATCH, "/api/auth/push-token").authenticated()
                        .requestMatchers("/api/admin/auth/logout","/api/admin/auth/two-factor", "/api/admin/auth/change-password", "/api/admin/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments/user/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments/**").hasAuthority("PERMISSION_ORDER_READ")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/appointments/**").hasAuthority("PERMISSION_ORDER_UPDATE")

                       // Mobile app: available course batches
                        .requestMatchers(HttpMethod.GET,"/api/v1/courses/*/batches").authenticated()
                        .requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/select-batch").authenticated()
                        .requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/create-order").authenticated()
                        .requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/verify-payment").authenticated()

                        // Course batches: admin dashboard
                        .requestMatchers(HttpMethod.GET, "/api/admin/course-batches/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/course-batches/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_WRITE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/course-batches/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/course-batches/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_DELETE")

                        // Referrals (mobile app)
                        .requestMatchers(HttpMethod.GET, "/api/referrals/me/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/referrals/apply").authenticated()

                        // RPC: mobile app endpoints (wildcard-ku mela irukkanum)
                        .requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/enroll").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/*/payment/create").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/payment/verify").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/rpce-enroll/slots").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/*/slot").authenticated()

                        .requestMatchers(HttpMethod.PATCH, "/api/v1/rpce-enroll/**").hasAuthority("PERMISSION_RPC_UPDATE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/rpce-enroll/**").hasAuthority("PERMISSION_RPC_READ")
                        .requestMatchers(HttpMethod.POST,"/api/admin/rpc/batches/**").authenticated()


                        .requestMatchers("/api/v1/dashboard/**").hasAuthority("PERMISSION_DASHBOARD_VIEW")
                        // Project & Clients
                        .requestMatchers(HttpMethod.GET, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/v1/projects/search").hasAuthority("PERMISSION_PROJECT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/v1/projects").hasAuthority("PERMISSION_PROJECT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_DELETE")
                        .requestMatchers("/api/v1/projects/import").hasAuthority("PERMISSION_PROJECT_IMPORT")
                        .requestMatchers("/api/v1/projects/import/download-template").hasAuthority("PERMISSION_PROJECT_READ")
                        .requestMatchers("/api/v1/projects/export").hasAuthority("PERMISSION_PROJECT_EXPORT")

                        .requestMatchers(HttpMethod.PATCH, "/api/v1/products/orders/*/cancel").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/replacements/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/replacements/user/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/replacements").hasAuthority("PERMISSION_ORDER_READ")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/products/replacements/**").hasAuthority("PERMISSION_ORDER_UPDATE")

                         // Product categories (store tabs)
                        .requestMatchers(HttpMethod.GET, "/api/v1/product-categories/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/product-categories/**").hasAuthority("PERMISSION_PRODUCT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/product-categories/**").hasAuthority("PERMISSION_PRODUCT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/products-categories/**").hasAuthority("PERMISSION_PRODUCT_DELETE")

                        // Products
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products").hasAuthority("PERMISSION_PRODUCT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasAuthority("PERMISSION_PRODUCT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasAuthority("PERMISSION_PRODUCT_DELETE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/products/*/restore").hasAuthority("PERMISSION_PRODUCT_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/products/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products").hasAuthority("PERMISSION_PRODUCT_WRITE")

                        // Orders
                        .requestMatchers(HttpMethod.GET, "/api/admin/orders/**").hasAuthority("PERMISSION_ORDER_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/orders/**").hasAuthority("PERMISSION_ORDER_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/orders/**").hasAuthority("PERMISSION_ORDER_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/orders/**").hasAuthority("PERMISSION_ORDER_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/orders/**").hasAuthority("PERMISSION_ORDER_DELETE")
                        .requestMatchers("/api/admin/orders/import").hasAuthority("PERMISSION_ORDER_IMPORT")
                        .requestMatchers("/api/admin/orders/export").hasAuthority("PERMISSION_ORDER_EXPORT")

                         // Pilots: customer Discover (public), pilot app (pilot token), admin dashboard (permission)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pilots/discover/**", "/api/v1/pilots/profile/*", "/api/v1/pilots/services").permitAll()
                        .requestMatchers("/api/v1/pilot-auth/**").permitAll()
                        .requestMatchers("/api/v1/pilots/me", "/api/v1/pilots/me/**").hasRole("PILOT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/pilots/**", "/api/v1/admin/pilot-training-sessions/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_READ")
                        .requestMatchers("/api/v1/admin/pilots/**", "/api/v1/admin/pilot-training-sessions/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_UPDATE")


                        // Services (GET shared with mobile app
                        .requestMatchers(HttpMethod.GET, "/api/v1/services/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/services/search").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/services").hasAuthority("PERMISSION_SERVICE_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/services/**").hasAuthority("PERMISSION_SERVICE_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/services/**").hasAuthority("PERMISSION_SERVICE_DELETE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/services/**").authenticated()
                        .requestMatchers("/api/v1/services/export").hasAuthority("PERMISSION_SERVICE_EXPORT")
                        .requestMatchers("/api/v1/services/import").hasAuthority("PERMISSION_SERVICE_IMPORT")
                        .requestMatchers("/api/v1/services/import/download-template").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/services/search").authenticated()

                        //service categories creation
                        .requestMatchers(HttpMethod.GET, "/api/v1/service-categories").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/service-categories/*/services").permitAll()
                        .requestMatchers("/api/v1/service-categories/**").hasAuthority("PERMISSION_SERVICE_WRITE")

                        // Service Enrollments
                        .requestMatchers(HttpMethod.GET, "/api/admin/service-enrollments/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/service-enrollments/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/service-enrollments/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/service-enrollments/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/service-enrollments/**").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_DELETE")
                        .requestMatchers("/api/admin/service-enrollments/import").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_IMPORT")
                        .requestMatchers("/api/admin/service-enrollments/export").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_EXPORT")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/services/*/permanent").hasAuthority("PERMISSION_SERVICE_DELETE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/services/*/restore").hasAuthority("PERMISSION_SERVICE_UPDATE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/service-enrollments/{id}").permitAll()

                        // Courses (GET shared with mobile app)
                        .requestMatchers(HttpMethod.GET, "/api/v1/courses/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/courses/enroll").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/courses").hasAuthority("PERMISSION_COURSE_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/courses/**").hasAuthority("PERMISSION_COURSE_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/courses/**").hasAuthority("PERMISSION_COURSE_DELETE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/status").hasAuthority("PERMISSION_COURSE_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/archive").hasAuthority("PERMISSION_COURSE_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/restore").hasAuthority("PERMISSION_COURSE_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/courses/**").authenticated()
                        .requestMatchers("/api/v1/courses/import").hasAuthority("PERMISSION_COURSE_IMPORT")
                        .requestMatchers("/api/v1/courses/import/download-template").authenticated()
                        .requestMatchers("/api/v1/courses/export").hasAuthority("PERMISSION_COURSE_EXPORT")

                        // Course Enrollments
                        .requestMatchers(HttpMethod.GET, "/api/admin/course-enrollments/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/course-enrollments/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/course-enrollments/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/course-enrollments/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/course-enrollments/**").hasAuthority("PERMISSION_COURSE_ENROLLMENT_DELETE")
                        .requestMatchers("/api/admin/course-enrollments/import").hasAuthority("PERMISSION_COURSE_ENROLLMENT_IMPORT")
                        .requestMatchers("/api/admin/course-enrollments/export").hasAuthority("PERMISSION_COURSE_ENROLLMENT_EXPORT")

                        // RPC
                        .requestMatchers(HttpMethod.GET, "/api/admin/rpc/**").hasAuthority("PERMISSION_RPC_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/rpc/**").hasAuthority("PERMISSION_RPC_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/rpc/**").hasAuthority("PERMISSION_RPC_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/rpc/**").hasAuthority("PERMISSION_RPC_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/rpc/**").hasAuthority("PERMISSION_RPC_DELETE")
                        .requestMatchers("/api/admin/rpc/import").hasAuthority("PERMISSION_RPC_IMPORT")
                        .requestMatchers("/api/admin/rpc/export").hasAuthority("PERMISSION_RPC_EXPORT")

                        // Mobile app users (customers)
                        .requestMatchers(HttpMethod.GET, "/api/admin/customers/**").hasAuthority("PERMISSION_USER_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/customers/**").hasAuthority("PERMISSION_USER_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/customers/**").hasAuthority("PERMISSION_USER_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/customers/**").hasAuthority("PERMISSION_USER_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/customers/**").hasAuthority("PERMISSION_USER_DELETE")

                        // Company users (admin/sales accounts)
                        .requestMatchers(HttpMethod.GET, "/api/admin/users/**").hasAuthority("PERMISSION_COMPANY_USER_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/users/**").hasAuthority("PERMISSION_COMPANY_USER_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/users/**").hasAuthority("PERMISSION_COMPANY_USER_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/users/**").hasAuthority("PERMISSION_COMPANY_USER_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/users/**").hasAuthority("PERMISSION_COMPANY_USER_DELETE")

                        // Roles
                        .requestMatchers(HttpMethod.GET, "/api/admin/roles/**").hasAuthority("PERMISSION_ROLE_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/roles/**").hasAuthority("PERMISSION_ROLE_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/roles/**").hasAuthority("PERMISSION_ROLE_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/roles/**").hasAuthority("PERMISSION_ROLE_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/roles/**").hasAuthority("PERMISSION_ROLE_DELETE")

                        // Students
                        //  (separate from mobile app users)
                        .requestMatchers(HttpMethod.GET, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_READ")
                        .requestMatchers("/api/v1/students/import").hasAuthority("PERMISSION_STUDENT_WRITE")
                        .requestMatchers("/api/v1/students/import/download-template").authenticated()
                        .requestMatchers("/api/v1/students/export").hasAuthority("PERMISSION_STUDENT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/v1/students/search").hasAuthority("PERMISSION_STUDENT_READ")
                        .requestMatchers(HttpMethod.POST, "/api/v1/students").hasAuthority("PERMISSION_STUDENT_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_DELETE")

                        // User Addresses (mobile app)
                            .requestMatchers(HttpMethod.GET, "/api/v1/users/*/address/**").authenticated()
                            .requestMatchers(HttpMethod.POST, "/api/v1/users/*/address").authenticated()
                            .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/address/**").authenticated()
                            .requestMatchers(HttpMethod.PATCH, "/api/v1/users/*/address/**").authenticated()
                            .requestMatchers(HttpMethod.DELETE, "/api/v1/users/*/address/**").authenticated()

                            // Dashboard
                            .requestMatchers("/api/admin/dashboard/**").hasAuthority("PERMISSION_DASHBOARD_VIEW")
                          // oodo
                             .requestMatchers("/api/v1/odoo/**").hasAuthority("PERMISSION_DASHBOARD_VIEW")
                        //reviews
                        .requestMatchers("/api/v1/reviews/**").permitAll()

                        //testimonials
                        .requestMatchers(HttpMethod.GET, "/api/v1/testimonials/visible").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/testimonials").hasAuthority("PERMISSION_DASHBOARD_VIEW")
                        .requestMatchers(HttpMethod.POST, "/api/v1/testimonials/import-google").hasAuthority("PERMISSION_DASHBOARD_VIEW")
                        .requestMatchers(HttpMethod.POST, "/api/v1/testimonials").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/testimonials/**").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/testimonials/**").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/testimonials/**").authenticated()

                         // Mobile test: admin dashboard
                        .requestMatchers(HttpMethod.GET, "/api/admin/mobile-tests/**").hasAuthority("PERMISSION_MOBILE_TEST_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/mobile-tests/**").hasAuthority("PERMISSION_MOBILE_TEST_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/mobile-tests/**").hasAuthority("PERMISSION_MOBILE_TEST_UPDATE")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/mobile-tests/**").hasAuthority("PERMISSION_MOBILE_TEST_UPDATE")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/mobile-tests/**").hasAuthority("PERMISSION_MOBILE_TEST_DELETE")

                         // Targeted notifications (admin dashboard)
                        .requestMatchers(HttpMethod.GET, "/api/admin/notifications/**").hasAuthority("PERMISSION_NOTIFICATION_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/notifications/**").hasAuthority("PERMISSION_NOTIFICATION_SEND")

                         // Automatic notifications: Cloud Scheduler hits this (secret header is checked in the controller)
                        .requestMatchers(HttpMethod.POST, "/api/internal/notifications/run").permitAll()

                        // Targeted notifications (admin dashboard)
                        .requestMatchers(HttpMethod.GET, "/api/admin/notifications/**").hasAuthority("PERMISSION_NOTIFICATION_READ")
                        .requestMatchers(HttpMethod.POST, "/api/admin/notifications/**").hasAuthority("PERMISSION_NOTIFICATION_SEND")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/notifications/**").hasAuthority("PERMISSION_NOTIFICATION_SEND")
                        .requestMatchers("/api/mobile/**").authenticated()

                        // Drone Repair Requests (admin)
.requestMatchers(HttpMethod.GET, "/api/admin/repairs/**").hasAuthority("PERMISSION_REPAIR_READ")
.requestMatchers(HttpMethod.POST, "/api/admin/repairs/**").hasAuthority("PERMISSION_REPAIR_WRITE")
.requestMatchers(HttpMethod.PUT, "/api/admin/repairs/**").hasAuthority("PERMISSION_REPAIR_UPDATE")
.requestMatchers(HttpMethod.PATCH, "/api/admin/repairs/**").hasAuthority("PERMISSION_REPAIR_UPDATE")
.requestMatchers(HttpMethod.DELETE, "/api/admin/repairs/**").hasAuthority("PERMISSION_REPAIR_DELETE")

// Business Enquiries (admin)
.requestMatchers(HttpMethod.GET, "/api/admin/business-enquiries/**").hasAuthority("PERMISSION_BUSINESS_ENQUIRY_READ")
.requestMatchers(HttpMethod.POST, "/api/admin/business-enquiries/**").hasAuthority("PERMISSION_BUSINESS_ENQUIRY_WRITE")
.requestMatchers(HttpMethod.PUT, "/api/admin/business-enquiries/**").hasAuthority("PERMISSION_BUSINESS_ENQUIRY_UPDATE")
.requestMatchers(HttpMethod.PATCH, "/api/admin/business-enquiries/**").hasAuthority("PERMISSION_BUSINESS_ENQUIRY_UPDATE")
.requestMatchers(HttpMethod.DELETE, "/api/admin/business-enquiries/**").hasAuthority("PERMISSION_BUSINESS_ENQUIRY_DELETE")

// Jobs (admin)
.requestMatchers(HttpMethod.GET, "/api/admin/jobs/**").hasAuthority("PERMISSION_JOB_READ")
.requestMatchers(HttpMethod.POST, "/api/admin/jobs/**").hasAuthority("PERMISSION_JOB_WRITE")
.requestMatchers(HttpMethod.PUT, "/api/admin/jobs/**").hasAuthority("PERMISSION_JOB_UPDATE")
.requestMatchers(HttpMethod.PATCH, "/api/admin/jobs/**").hasAuthority("PERMISSION_JOB_UPDATE")
.requestMatchers(HttpMethod.DELETE, "/api/admin/jobs/**").hasAuthority("PERMISSION_JOB_DELETE")

                            .anyRequest().authenticated()
                ).addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) ->
                                writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Authentication is required to access this endpoint"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeErrorResponse(response, HttpServletResponse.SC_FORBIDDEN,
                                        "You do not have permission to access this endpoint"))
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private void writeErrorResponse(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"statusCode\":" + status + ",\"message\":\"" + escapeJson(message) + "\",\"data\":null}");
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}