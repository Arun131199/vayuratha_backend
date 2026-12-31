package com.vayurathaEcom.vayuecom.config;

import com.vayurathaEcom.vayuecom.security.UserTypes;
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
import java.util.Arrays;
import java.util.stream.Stream;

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
                // nginx ends HTTPS and talks plain HTTP to us, so without this matcher the header is never sent
                .headers(headers -> headers.httpStrictTransportSecurity(hsts -> hsts
                        .requestMatcher(org.springframework.security.web.util.matcher.AnyRequestMatcher.INSTANCE)
                        .includeSubDomains(false)
                        .maxAgeInSeconds(31_536_000)))
                .authorizeHttpRequests(auth -> {
                        // One statement per rule (not one long chain): a chain this long overflows the
                        // compiler's stack on machines with a small default stack. Order still matters: first match wins.
                        // ---- Public: login, OTP, webhooks (each checks its own password / OTP / signature) ----
                        auth.requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/google",
                                "/api/auth/mobile/send-otp",
                                "/api/auth/mobile/login",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/auth/reset-password",
                                "/api/otp/**",
                                "/api/admin/auth/login",
                                "/api/admin/auth/login/verify-device",
                                // Meta (Instagram) webhooks - verified by verify-token and signature in the controller
                                "/api/webhooks/**",
                                "/api/v1/search/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/error"
                        ).permitAll();

                        // Page linked from the Play Console for account deletion
                        auth.requestMatchers(HttpMethod.GET, "/delete-account").permitAll();

                        // ---- Rules are read top to bottom and the first match wins: keep specific paths above wildcards ----
                        auth.requestMatchers(HttpMethod.GET, "/api/auth/users", "/api/auth/users/**").hasAnyAuthority(perm("USER_READ"));
                        auth.requestMatchers("/api/auth/**").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers("/api/admin/auth/**").hasAuthority(UserTypes.COMPANY);

                        // Dashboard staff only (the pages decide who sees what)
                        auth.requestMatchers("/api/v1/archive/**", "/api/v1/leads/**", "/api/v1/coupons/admin/**", "/api/tasks/**").hasAuthority(UserTypes.COMPANY);

                        // Orders: these must come before the public GET /api/v1/products/**
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/orders").hasAnyAuthority(perm("ORDER_READ"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/orders/export/**").hasAnyAuthority(perm("ORDER_READ", "ORDER_EXPORT"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/orders/import").hasAnyAuthority(perm("ORDER_IMPORT", "ORDER_WRITE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/orders/*/status").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/orders/*/refund-retry").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/products/orders/*/shipment").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/products/orders/*/shipment").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/product-reviews/**").hasAnyAuthority(perm("PRODUCT_READ"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/admin/product-reviews/*/reply").hasAnyAuthority(perm("PRODUCT_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/admin/product-reviews/*/visibility").hasAnyAuthority(perm("PRODUCT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/admin/product-reviews/*").hasAnyAuthority(perm("PRODUCT_DELETE"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/orders").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers("/api/v1/products/orders/**").authenticated(); // own order is checked in the controller
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/stats", "/api/v1/products/archived").hasAuthority(UserTypes.COMPANY);
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/reviews/*", "/api/v1/products/*/stock", "/api/v1/products/*/new-arrival").hasAnyAuthority(perm("PRODUCT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/products/*/new-arrival").hasAnyAuthority(perm("PRODUCT_UPDATE"));

                        // Course enrollments: these must come before the public GET /api/v1/courses/**
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/courses/add-ons").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/courses/enrollments/user/*", "/api/v1/courses/certificates/*", "/api/v1/courses/summary/*").authenticated();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/courses/enrollments", "/api/v1/courses/enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_READ", "COURSE_ENROLLMENT_EXPORT", "ORDER_READ"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/enrollments/*/status", "/api/v1/courses/enrollments/*/balance-received").hasAnyAuthority(perm("COURSE_ENROLLMENT_UPDATE", "ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/courses/stats", "/api/v1/courses/archived", "/api/v1/courses/import/download-template").hasAuthority(UserTypes.COMPANY);
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/courses/categories/**").hasAnyAuthority(perm("COURSE_WRITE"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/courses/import").hasAnyAuthority(perm("COURSE_IMPORT"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/courses/export").hasAnyAuthority(perm("COURSE_EXPORT"));

                        // Services: staff-only reads, packages
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/services/stats", "/api/v1/services/archived", "/api/v1/services/import/download-template").hasAuthority(UserTypes.COMPANY);
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/services/*/packages").hasAnyAuthority(perm("SERVICE_WRITE", "SERVICE_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/services/*/packages/*").hasAnyAuthority(perm("SERVICE_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/services/*/restore").hasAnyAuthority(perm("SERVICE_UPDATE"));

                        // Service bookings
                        auth.requestMatchers("/api/v1/service-enrollments/payment/**").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-enrollments").hasAnyAuthority(perm("SERVICE_ENROLLMENT_READ", "ORDER_READ"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-enrollments/import/template").hasAuthority(UserTypes.COMPANY);
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments/export").hasAnyAuthority(perm("SERVICE_ENROLLMENT_EXPORT", "SERVICE_ENROLLMENT_READ", "ORDER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments/import").hasAnyAuthority(perm("SERVICE_ENROLLMENT_IMPORT", "SERVICE_ENROLLMENT_WRITE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/service-enrollments/*/status").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE", "ORDER_UPDATE"));
                        // customers only get their own bookings (checked in the controller)
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments/search").hasAnyAuthority(withType(UserTypes.MOBILE, perm("SERVICE_ENROLLMENT_READ", "ORDER_READ")));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-enrollments/{id}").authenticated();

                        // Testimonials are edited from the dashboard only
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/testimonials").hasAnyAuthority(perm("WEB_SETTINGS_WRITE", "DASHBOARD_VIEW"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/testimonials/**").hasAnyAuthority(perm("WEB_SETTINGS_UPDATE", "DASHBOARD_VIEW"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/testimonials/**").hasAnyAuthority(perm("WEB_SETTINGS_UPDATE", "DASHBOARD_VIEW"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/testimonials/**").hasAnyAuthority(perm("WEB_SETTINGS_DELETE", "DASHBOARD_VIEW"));

                        auth.requestMatchers(HttpMethod.POST, "/api/v1/appointments").permitAll();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/appointments/user/**").authenticated();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/appointments/**").hasAuthority("PERMISSION_ORDER_READ");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/appointments/**").hasAuthority("PERMISSION_ORDER_UPDATE");

                       // Mobile app: available course batches
                        auth.requestMatchers(HttpMethod.GET,"/api/v1/courses/*/batches").authenticated();
                        auth.requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/select-batch").authenticated();
                        auth.requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/create-order").authenticated();
                        auth.requestMatchers(HttpMethod.POST,"/api/v1/courses/enrollments/*/verify-payment").authenticated();

                        // Course batches: admin dashboard
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/course-batches/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/course-batches/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_WRITE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/course-batches/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/course-batches/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_DELETE"));

                        // Referrals (mobile app)
                        auth.requestMatchers(HttpMethod.GET, "/api/referrals/me/*").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/referrals/apply").authenticated();

                        // RPC: mobile app endpoints (wildcard-ku mela irukkanum)
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/enroll", "/api/v1/rpce-enroll/*/payment/create").hasAuthority(UserTypes.MOBILE);
                        // open: Razorpay's signature protects it, and money already paid must be recorded even if the login ended
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/payment/verify").permitAll();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/rpce-enroll/slots", "/api/v1/rpce-enroll/rptos").authenticated();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/rpce-enroll/my", "/api/v1/rpce-enroll/my/**").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/*/certificate").hasAuthority("PERMISSION_RPC_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/rpce-enroll/*/certificate").hasAuthority("PERMISSION_RPC_UPDATE");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/*/slot").authenticated();

                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/search").hasAnyAuthority(perm("RPC_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/export").hasAnyAuthority(perm("RPC_EXPORT", "RPC_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/import").hasAnyAuthority(perm("RPC_IMPORT", "RPC_WRITE"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/rpce-enroll/*/remarks").hasAnyAuthority(perm("RPC_READ", "RPC_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/rpce-enroll/**").hasAuthority("PERMISSION_RPC_UPDATE");
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/rpce-enroll/**").hasAuthority("PERMISSION_RPC_READ");


                        auth.requestMatchers("/api/v1/dashboard/sales-report/**").hasAuthority("PERMISSION_SALES_REPORT_VIEW");
                        auth.requestMatchers("/api/v1/dashboard/**").hasAuthority("PERMISSION_DASHBOARD_VIEW");
                        // Project & Clients
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_READ");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/projects/search").hasAuthority("PERMISSION_PROJECT_READ");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/projects").hasAuthority("PERMISSION_PROJECT_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/projects/**").hasAuthority("PERMISSION_PROJECT_DELETE");
                        auth.requestMatchers("/api/v1/projects/import").hasAuthority("PERMISSION_PROJECT_IMPORT");
                        auth.requestMatchers("/api/v1/projects/import/download-template").hasAuthority("PERMISSION_PROJECT_READ");
                        auth.requestMatchers("/api/v1/projects/export").hasAuthority("PERMISSION_PROJECT_EXPORT");

                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/orders/*/cancel").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/replacements/**").authenticated();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/replacements/user/**").authenticated();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/replacements").hasAuthority("PERMISSION_ORDER_READ");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/replacements/**").hasAuthority("PERMISSION_ORDER_UPDATE");

                         // Product categories (store tabs)
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/product-categories/**").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/product-categories/**").hasAuthority("PERMISSION_PRODUCT_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/product-categories/**").hasAuthority("PERMISSION_PRODUCT_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/product-categories/**").hasAuthority("PERMISSION_PRODUCT_DELETE");

                        // Products
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/**").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products").hasAuthority("PERMISSION_PRODUCT_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasAuthority("PERMISSION_PRODUCT_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasAuthority("PERMISSION_PRODUCT_DELETE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/*/restore").hasAuthority("PERMISSION_PRODUCT_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/products/**").hasAnyAuthority(perm("PRODUCT_UPDATE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/products/**").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/products").hasAuthority("PERMISSION_PRODUCT_WRITE");

                        // Orders
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/orders/**").hasAnyAuthority(perm("ORDER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/orders/**").hasAnyAuthority(perm("ORDER_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/orders/**").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/orders/**").hasAnyAuthority(perm("ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/orders/**").hasAnyAuthority(perm("ORDER_DELETE"));
                        auth.requestMatchers("/api/admin/orders/import").hasAnyAuthority(perm("ORDER_IMPORT"));
                        auth.requestMatchers("/api/admin/orders/export").hasAnyAuthority(perm("ORDER_EXPORT"));

                         // Pilots: customer Discover (public), pilot app (pilot token), admin dashboard (permission)
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/pilots/discover/**", "/api/v1/pilots/profile/*", "/api/v1/pilots/services").permitAll();
                        auth.requestMatchers("/api/v1/pilot-auth/**").permitAll();
                        auth.requestMatchers("/api/v1/pilots/me", "/api/v1/pilots/me/**").hasRole("PILOT");
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/pilots/live").hasAuthority("PERMISSION_LIVE_MAP_VIEW");
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/pilots/**", "/api/v1/admin/pilot-training-sessions/**").hasAuthority("PERMISSION_PILOT_READ");
                        auth.requestMatchers("/api/v1/admin/pilots/**", "/api/v1/admin/pilot-training-sessions/**").hasAuthority("PERMISSION_PILOT_UPDATE");


                        // Services (GET shared with mobile app
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/services/**").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/services/search").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/services").hasAuthority("PERMISSION_SERVICE_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/services/**").hasAuthority("PERMISSION_SERVICE_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/services/**").hasAuthority("PERMISSION_SERVICE_DELETE");
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/services/**").authenticated();
                        auth.requestMatchers("/api/v1/services/export").hasAuthority("PERMISSION_SERVICE_EXPORT");
                        auth.requestMatchers("/api/v1/services/import").hasAuthority("PERMISSION_SERVICE_IMPORT");
                        auth.requestMatchers("/api/v1/services/import/download-template").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/services/search").authenticated();

                        //service categories creation
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-categories").permitAll();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-categories/*/services").permitAll();
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/service-categories/*").hasAnyAuthority(perm("SERVICE_UPDATE", "SERVICE_WRITE"));
                        auth.requestMatchers("/api/v1/service-categories/**").hasAuthority("PERMISSION_SERVICE_WRITE");

                        // Service Enrollments
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/service-enrollments/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/service-enrollments/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/service-enrollments/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/service-enrollments/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/service-enrollments/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_DELETE"));
                        auth.requestMatchers("/api/admin/service-enrollments/import").hasAnyAuthority(perm("SERVICE_ENROLLMENT_IMPORT"));
                        auth.requestMatchers("/api/admin/service-enrollments/export").hasAnyAuthority(perm("SERVICE_ENROLLMENT_EXPORT"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/services/*/permanent").hasAuthority("PERMISSION_SERVICE_DELETE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/services/*/restore").hasAuthority("PERMISSION_SERVICE_UPDATE");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments").authenticated();

                        // Courses (GET shared with mobile app)
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/courses/**").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/courses/enroll").authenticated();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/courses").hasAuthority("PERMISSION_COURSE_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/courses/**").hasAuthority("PERMISSION_COURSE_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/courses/**").hasAuthority("PERMISSION_COURSE_DELETE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/status").hasAuthority("PERMISSION_COURSE_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/archive").hasAuthority("PERMISSION_COURSE_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/*/restore").hasAuthority("PERMISSION_COURSE_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/progress/*/*").authenticated();
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/courses/**").hasAnyAuthority(perm("COURSE_UPDATE"));
                        auth.requestMatchers("/api/v1/courses/import").hasAuthority("PERMISSION_COURSE_IMPORT");
                        auth.requestMatchers("/api/v1/courses/import/download-template").authenticated();
                        auth.requestMatchers("/api/v1/courses/export").hasAuthority("PERMISSION_COURSE_EXPORT");

                        // Course Enrollments
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/course-enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/course-enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/course-enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/course-enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/course-enrollments/**").hasAnyAuthority(perm("COURSE_ENROLLMENT_DELETE"));
                        auth.requestMatchers("/api/admin/course-enrollments/import").hasAnyAuthority(perm("COURSE_ENROLLMENT_IMPORT"));
                        auth.requestMatchers("/api/admin/course-enrollments/export").hasAnyAuthority(perm("COURSE_ENROLLMENT_EXPORT"));

                        // RPC
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/rpc/**").hasAnyAuthority(perm("RPC_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/rpc/**").hasAnyAuthority(perm("RPC_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/rpc/**").hasAnyAuthority(perm("RPC_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/rpc/**").hasAnyAuthority(perm("RPC_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/rpc/**").hasAnyAuthority(perm("RPC_DELETE"));
                        auth.requestMatchers("/api/admin/rpc/import").hasAnyAuthority(perm("RPC_IMPORT"));
                        auth.requestMatchers("/api/admin/rpc/export").hasAnyAuthority(perm("RPC_EXPORT"));

                        // Mobile app users (customers)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/customers/**").hasAnyAuthority(perm("USER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/customers/**").hasAnyAuthority(perm("USER_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/customers/**").hasAnyAuthority(perm("USER_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/customers/**").hasAnyAuthority(perm("USER_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/customers/**").hasAnyAuthority(perm("USER_DELETE"));

                        auth.requestMatchers(HttpMethod.POST, "/api/admin/mobile-users/export").hasAnyAuthority(perm("USER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/mobile-users/**").hasAnyAuthority(perm("USER_WRITE"));
                        auth.requestMatchers("/api/admin/mobile-users/**").hasAnyAuthority(perm("USER_READ"));

                        // Company users (admin/sales accounts)
                        // the "assign lead" popup on the Booking and RPC pages needs the staff list
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/users").hasAnyAuthority(perm("COMPANY_USER_READ", "ORDER_READ", "RPC_READ", "META_LEAD_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/users/export").hasAnyAuthority(perm("COMPANY_USER_READ"));
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/users/**").hasAnyAuthority(perm("COMPANY_USER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/users/**").hasAnyAuthority(perm("COMPANY_USER_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/users/**").hasAnyAuthority(perm("COMPANY_USER_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/users/**").hasAnyAuthority(perm("COMPANY_USER_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/users/**").hasAnyAuthority(perm("COMPANY_USER_DELETE"));

                        // Roles (the add-user form needs the role list)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/roles").hasAnyAuthority(perm("ROLE_READ", "COMPANY_USER_READ", "COMPANY_USER_WRITE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/roles/**").hasAnyAuthority(perm("ROLE_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/roles/**").hasAnyAuthority(perm("ROLE_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/roles/**").hasAnyAuthority(perm("ROLE_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/roles/**").hasAnyAuthority(perm("ROLE_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/roles/**").hasAnyAuthority(perm("ROLE_DELETE"));

                        // Students
                        //  (separate from mobile app users)
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_READ");
                        auth.requestMatchers("/api/v1/students/import").hasAuthority("PERMISSION_STUDENT_WRITE");
                        auth.requestMatchers("/api/v1/students/import/download-template").authenticated();
                        auth.requestMatchers("/api/v1/students/export").hasAuthority("PERMISSION_STUDENT_READ");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/students/search").hasAuthority("PERMISSION_STUDENT_READ");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/students").hasAuthority("PERMISSION_STUDENT_WRITE");
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_UPDATE");
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_UPDATE");
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/students/**").hasAuthority("PERMISSION_STUDENT_DELETE");

                        // User Addresses (mobile app)
                            auth.requestMatchers(HttpMethod.GET, "/api/v1/users/*/address/**").authenticated();
                            auth.requestMatchers(HttpMethod.POST, "/api/v1/users/*/address").authenticated();
                            auth.requestMatchers(HttpMethod.PUT, "/api/v1/users/*/address/**").authenticated();
                            auth.requestMatchers(HttpMethod.PATCH, "/api/v1/users/*/address/**").authenticated();
                            auth.requestMatchers(HttpMethod.DELETE, "/api/v1/users/*/address/**").authenticated();

                            // Dashboard
                            auth.requestMatchers("/api/admin/dashboard/**").hasAnyAuthority(perm("DASHBOARD_VIEW"));
                          // oodo
                             auth.requestMatchers("/api/v1/odoo/**").hasAuthority("PERMISSION_DASHBOARD_VIEW");
                        //reviews
                        auth.requestMatchers("/api/v1/reviews/**").permitAll();

                        //testimonials
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/testimonials/visible").permitAll();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/testimonials").hasAuthority("PERMISSION_DASHBOARD_VIEW");
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/testimonials/import-google").hasAuthority("PERMISSION_DASHBOARD_VIEW");

                         // Mobile test: admin dashboard
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/mobile-tests/**").hasAnyAuthority(perm("MOBILE_TEST_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/mobile-tests/**").hasAnyAuthority(perm("MOBILE_TEST_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/mobile-tests/**").hasAnyAuthority(perm("MOBILE_TEST_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/mobile-tests/**").hasAnyAuthority(perm("MOBILE_TEST_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/mobile-tests/**").hasAnyAuthority(perm("MOBILE_TEST_DELETE"));

                         // Targeted notifications (admin dashboard)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/notifications/**").hasAnyAuthority(perm("NOTIFICATION_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/notifications/**").hasAnyAuthority(perm("NOTIFICATION_SEND"));

                         // Automatic notifications: Cloud Scheduler hits this (secret header is checked in the controller)
                        auth.requestMatchers(HttpMethod.POST, "/api/internal/notifications/run").permitAll();

                        // Targeted notifications (admin dashboard)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/notifications/**").hasAnyAuthority(perm("NOTIFICATION_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/notifications/**").hasAnyAuthority(perm("NOTIFICATION_SEND"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/notifications/**").hasAnyAuthority(perm("NOTIFICATION_SEND"));
                        // Home banner offers: only coupons staff chose to advertise
                        auth.requestMatchers(HttpMethod.GET, "/api/mobile/coupons/home").permitAll();
                        auth.requestMatchers("/api/mobile/**").authenticated();

                        // Drone Repair Requests (admin)
                         auth.requestMatchers(HttpMethod.GET, "/api/admin/repairs/**").hasAnyAuthority(perm("REPAIR_READ"));
                         auth.requestMatchers(HttpMethod.POST, "/api/admin/repairs/**").hasAnyAuthority(perm("REPAIR_WRITE"));
                         auth.requestMatchers(HttpMethod.PUT, "/api/admin/repairs/**").hasAnyAuthority(perm("REPAIR_UPDATE"));
                         auth.requestMatchers(HttpMethod.PATCH, "/api/admin/repairs/**").hasAnyAuthority(perm("REPAIR_UPDATE"));
                         auth.requestMatchers(HttpMethod.DELETE, "/api/admin/repairs/**").hasAnyAuthority(perm("REPAIR_DELETE"));

                        // Business Enquiries (admin)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/business-enquiries/**").hasAnyAuthority(perm("BUSINESS_ENQUIRY_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/business-enquiries/**").hasAnyAuthority(perm("BUSINESS_ENQUIRY_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/business-enquiries/**").hasAnyAuthority(perm("BUSINESS_ENQUIRY_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/business-enquiries/**").hasAnyAuthority(perm("BUSINESS_ENQUIRY_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/business-enquiries/**").hasAnyAuthority(perm("BUSINESS_ENQUIRY_DELETE"));

                        // Jobs on the website: open positions only
                        auth.requestMatchers(HttpMethod.GET, "/api/jobs/public").permitAll();

                        // Jobs (admin)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/jobs/**").hasAnyAuthority(perm("JOB_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/jobs/**").hasAnyAuthority(perm("JOB_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/admin/jobs/**").hasAnyAuthority(perm("JOB_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/admin/jobs/**").hasAnyAuthority(perm("JOB_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/jobs/**").hasAnyAuthority(perm("JOB_DELETE"));

                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/pilot-payouts/**").hasAuthority("PERMISSION_PILOT_READ");
                        auth.requestMatchers("/api/v1/admin/pilot-payouts/**").hasAuthority("PERMISSION_PILOT_UPDATE");

                        auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/service-enrollments/*/refund-retry").hasAuthority("PERMISSION_SERVICE_ENROLLMENT_UPDATE");
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/service-enrollments/*/pilots").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE", "ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/service-enrollments/*/pilot").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE", "ORDER_UPDATE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/meta/leads/export").hasAnyAuthority(perm("META_LEAD_EXPORT"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/meta/leads/**").hasAnyAuthority(perm("META_LEAD_READ"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/admin/meta/leads/**").hasAnyAuthority(perm("META_LEAD_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/admin/meta/leads/**").hasAnyAuthority(perm("META_LEAD_DELETE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/meta/config").hasAnyAuthority(perm("META_CONFIG_READ"));
                        auth.requestMatchers("/api/v1/admin/meta/config/**").hasAnyAuthority(perm("META_CONFIG_UPDATE"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/app-promos/report").hasAnyAuthority(perm("ADS_REPORT_VIEW"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/app-promos/**").hasAnyAuthority(perm("AD_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/app-promos/**").hasAnyAuthority(perm("AD_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/admin/app-promos/**").hasAnyAuthority(perm("AD_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/admin/app-promos/**").hasAnyAuthority(perm("AD_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/admin/app-promos/**").hasAnyAuthority(perm("AD_DELETE"));
                        auth.requestMatchers("/api/v1/app-promos/**").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/activity-log").hasAnyAuthority(perm("ACTIVITY_LOG_VIEW"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/service-enrollments/*/work").hasAnyAuthority(perm("SERVICE_ENROLLMENT_READ", "ORDER_READ"));
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/service-enrollments/*/reschedule/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_READ", "ORDER_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/service-enrollments/*/reschedule/**").hasAnyAuthority(perm("SERVICE_ENROLLMENT_UPDATE", "ORDER_UPDATE"));
                        auth.requestMatchers("/api/v1/service-enrollments/*/reschedule/**").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/service-enrollments/*/cancel-preview").permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/service-enrollments/*/cancel").permitAll();

                        // Special events: the app reads the tab switch and published events without login
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/app-config", "/api/v1/events/published").permitAll();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/app-versions").hasAnyAuthority(perm("WEB_SETTINGS_READ"));
                        auth.requestMatchers("/api/v1/admin/company-address").hasAnyAuthority(perm("COURSE_UPDATE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/admin/app-versions").hasAnyAuthority(perm("WEB_SETTINGS_UPDATE"));
                        auth.requestMatchers("/api/v1/events/bookings", "/api/v1/events/bookings/my").hasAuthority(UserTypes.MOBILE);
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/events/**").hasAnyAuthority(perm("EVENT_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/events/**").hasAnyAuthority(perm("EVENT_WRITE"));
                        auth.requestMatchers(HttpMethod.PUT, "/api/v1/admin/events/**").hasAnyAuthority(perm("EVENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.PATCH, "/api/v1/admin/events/**").hasAnyAuthority(perm("EVENT_UPDATE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/v1/admin/events/**").hasAnyAuthority(perm("EVENT_DELETE"));

                        // Tasks (admin)
                        auth.requestMatchers(HttpMethod.GET, "/api/admin/tasks/**").hasAnyAuthority(perm("TASK_READ"));
                        auth.requestMatchers(HttpMethod.POST, "/api/admin/tasks/**").hasAnyAuthority(perm("TASK_WRITE"));
                        auth.requestMatchers(HttpMethod.DELETE, "/api/admin/tasks/**").hasAnyAuthority(perm("TASK_DELETE"));

                        // Safety net: an admin path without its own rule is never open to customers or pilots
                        auth.requestMatchers("/api/admin/**", "/api/v1/admin/**").hasAuthority(UserTypes.COMPANY);

                        auth.anyRequest().authenticated();
                }).addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) ->
                                writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Please log in to continue"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeErrorResponse(response, HttpServletResponse.SC_FORBIDDEN,
                                        "You do not have permission to do this. Please contact your admin"))
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** The given permissions, or a full admin role. */
    private static String[] perm(String... permissions) {
        return Stream.concat(
                Arrays.stream(permissions).map(p -> "PERMISSION_" + p),
                Stream.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
        ).toArray(String[]::new);
    }

    private static String[] withType(String userType, String[] authorities) {
        return Stream.concat(Stream.of(userType), Arrays.stream(authorities)).toArray(String[]::new);
    }

    private void writeErrorResponse(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"success\":false,\"statusCode\":" + status + ",\"message\":\"" + escapeJson(message) + "\",\"data\":null}");
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}