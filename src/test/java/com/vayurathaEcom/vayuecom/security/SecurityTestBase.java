package com.vayurathaEcom.vayuecom.security;

import com.razorpay.RazorpayClient;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.InvoiceService;
import com.vayurathaEcom.vayuecom.service.SmsService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Shared setup for the security tests. They need an EMPTY Postgres database that is only for tests,
 * because some endpoints use Postgres-only SQL. Run them with:
 *
 *   TEST_DB_URL=jdbc:postgresql://localhost:5432/vayuecom_test TEST_DB_USERNAME=postgres TEST_DB_PASSWORD=... ./mvnw test
 *
 * Without TEST_DB_URL they are skipped. The database name must contain "test" so they never touch real data.
 * Email, SMS, Razorpay, Google Cloud, Cloudinary and Odoo are replaced with mocks: nothing is sent anywhere.
 */
@ExtendWith(SecurityTestBase.NeedsTestDatabase.class)
@SpringBootTest(properties = {
        "spring.config.import=optional:classpath:security/test-env.properties",
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.datasource.username=${TEST_DB_USERNAME:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:}",
        "spring.datasource.hikari.maximum-pool-size=4", // each test class with its own mocks keeps a pool open
        "spring.jpa.hibernate.ddl-auto=update",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "jwt.secret=dGVzdC1vbmx5LXNlY3JldC10ZXN0LW9ubHktc2VjcmV0LXRlc3Qtb25seS1zZWNyZXQtdGVzdC1vbmx5LXNlY3JldA==",
        "razorpay.key-id=rzp_test_dummy", "razorpay.key-secret=dummysecret",
        "odoo.username=x", "odoo.api-key=x", "odoo.sync.enabled=false", "odoo.url=http://127.0.0.1:1",
        "gcp.storage.bucket-name=x", "twofactor.api-key=x", "spring.mail.password=x", "cloudinary.api-secret=x",
        "notifications.auto.scheduler-enabled=false", "expo.push.base-url=http://127.0.0.1:1"})
abstract class SecurityTestBase {

    /** An extension, because @EnabledIfEnvironmentVariable on this class does not count for the test classes that extend it. */
    static class NeedsTestDatabase implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            String url = System.getenv("TEST_DB_URL");
            return url != null && url.contains("test") ? ConditionEvaluationResult.enabled("Test database is set")
                    : ConditionEvaluationResult.disabled("TEST_DB_URL is not set to a test database");
        }
    }

    @Autowired protected WebApplicationContext ctx;
    @Autowired protected JwtUtils jwt;
    @Autowired protected UserRepository users;
    @Autowired protected CompanyUserRepository staff;
    @Autowired protected RoleRepository roles;
    @Autowired protected PasswordEncoder encoder;

    @MockitoBean protected com.google.cloud.storage.Storage storage;
    @MockitoBean protected SmsService sms;
    @MockitoBean protected EmailService mail;
    @MockitoBean protected RazorpayClient razorpay;
    @MockitoBean protected InvoiceService invoices;
    @MockitoBean protected com.vayurathaEcom.vayuecom.service.pilot.PilotNotificationService pilotNotifications;
    @MockitoBean protected com.vayurathaEcom.vayuecom.serviceImpl.CloudinaryServiceImpl cloudinary;
    @MockitoBean protected com.vayurathaEcom.vayuecom.serviceImpl.OdooProductStatusService odoo;

    protected MockMvc mvc;

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx)
                .addFilters(ctx.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    protected static String unique() {
        return Long.toString(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L));
    }

    protected User customer(String name) {
        String n = unique();
        return users.save(User.builder().name(name).email(name + n + "@test.local").mobile(n)
                .password(encoder.encode("secret")).authProvider(AuthProvider.LOCAL)
                .emailVerified(true).mobileVerified(true).active(true).build());
    }

    protected String tokenFor(User user) {
        return jwt.generateToken(user.getEmail(), user.getId());
    }

    protected String staffToken(String name, Set<Permission> permissions) {
        String n = unique();
        Role role = roles.save(Role.builder().name(name + n).permissions(permissions).build());
        CompanyUser user = staff.save(CompanyUser.builder().name(name).email(name + n + "@test.local")
                .password(encoder.encode("secret")).role(role).active(true).build());
        return jwt.generateCompanyToken(user.getEmail(), user.getId(), role.getName(), permissions);
    }

    /** Calls an endpoint and returns the HTTP status. Write calls send an empty JSON body. */
    protected int call(HttpMethod method, String url, String token) throws Exception {
        MockHttpServletRequestBuilder r = request(method, url);
        if (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH) {
            r.contentType("application/json").content("{}");
        }
        if (token != null) r.header("Authorization", "Bearer " + token);
        return mvc.perform(r).andReturn().getResponse().getStatus();
    }

    protected static boolean blocked(int status) {
        return status == 401 || status == 403;
    }
}
