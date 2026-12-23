package com.vayurathaEcom.vayuecom.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vayurathaEcom.vayuecom.enitity.pilot.*;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import com.vayurathaEcom.vayuecom.service.pilot.PilotPayoutService;
import com.vayurathaEcom.vayuecom.service.pilot.RazorpayXClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Weekly bonus and its payment, the earnings PDF, a Complete sent late, and crash reports. */
class PilotBonusTest extends SecurityTestBase {

    private static final String RULES = "/api/v1/admin/pilots/bonus-rules";

    @Autowired PilotRepository pilots;
    @Autowired PilotJobRepository jobs;
    @Autowired PilotBonusRepository bonuses;
    @Autowired PilotBonusRuleRepository rules;
    @Autowired PilotPayoutRepository payouts;
    @Autowired PilotPayoutAccountRepository accounts;
    @Autowired PilotPayoutService payoutService;
    @MockitoBean RazorpayXClient razorpayX;

    private Pilot pilot;
    private String token;

    @BeforeEach
    void setUp() {
        rules.deleteAll();
        rules.save(PilotBonusRule.builder().jobs(2).amount(new BigDecimal("200")).build());
        pilot = pilots.save(Pilot.builder().mobile("9" + unique().substring(1)).fullName("Test Pilot").city("Salem").status(PilotStatus.APPROVED).build());
        token = jwt.generatePilotToken(pilot.getMobile(), pilot.getId());
    }

    @AfterEach
    void noRulesLeft() {
        rules.deleteAll();
    }

    private ServiceEnrollment started() {
        return jobs.save(ServiceEnrollment.builder().serviceEnrollmentId("T" + unique()).fullName("Customer").serviceName("Spray")
                .email("c@test.local").mobileNumber("9000000000").bookingDate("2026-12-01").slotTime("10:00").address("x").additionalNotes("x")
                .assignedPilotId(pilot.getId()).pilotJobStatus(PilotJobStatus.IN_PROGRESS).pilotPayout(new BigDecimal("500"))
                .jobStartedAt(LocalDateTime.now().minusSeconds(30)).build());
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder r, String token, String body) throws Exception {
        if (body != null) r.contentType("application/json").content(body);
        return mvc.perform(r.header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    private int complete(ServiceEnrollment job, String body) throws Exception {
        return send(post("/api/v1/pilots/me/jobs/" + job.getId() + "/complete"), token, body).getStatus();
    }

    private List<PilotBonus> earned() {
        return bonuses.findByPilotIdOrderByEarnedAtDesc(pilot.getId());
    }

    @Test
    void theBonusComesOnceAtTheTarget() throws Exception {
        assertThat(complete(started(), null)).isEqualTo(200);
        assertThat(earned()).isEmpty();
        ServiceEnrollment second = started();
        assertThat(complete(second, null)).isEqualTo(200);
        assertThat(earned()).hasSize(1);
        assertThat(complete(second, null)).as("sent twice").isEqualTo(200);
        assertThat(complete(started(), null)).isEqualTo(200);
        assertThat(earned()).hasSize(1);
        assertThat(pilots.findById(pilot.getId()).orElseThrow().getCompletedJobs()).isEqualTo(3);

        var data = new ObjectMapper().readTree(send(get("/api/v1/pilots/me/earnings"), token, null).getContentAsString()).path("data");
        assertThat(data.path("total").decimalValue()).isEqualByComparingTo("1700");
        assertThat(data.path("bonus").path("weekJobs").asInt()).isEqualTo(3);
        assertThat(data.path("bonus").path("targets").path(0).path("earned").asBoolean()).isTrue();
    }

    @Test
    void aFailedPayoutKeepsTheBonusAndTheNextOnePaysIt() throws Exception {
        complete(started(), null);
        complete(started(), null);
        accounts.save(PilotPayoutAccount.builder().pilotId(pilot.getId()).method(PilotPayoutAccount.Method.UPI).upiId("a@upi")
                .rzpFundAccountId("fa_1").status(PilotPayoutAccount.Status.VERIFIED).build());
        when(razorpayX.isEnabled()).thenReturn(true);
        when(razorpayX.createPayout(any(), anyLong(), any(), any(), any())).thenThrow(new RazorpayXClient.RejectedException("no"));
        payoutService.payNow(pilot.getId());
        verify(razorpayX).createPayout(eq("fa_1"), eq(120_000L), any(), any(), any());
        assertThat(earned().getFirst().getPayoutId()).as("released").isNull();
        assertThat(call(HttpMethod.DELETE, "/api/v1/pilots/me", token)).as("money is owed").isEqualTo(409);

        reset(razorpayX);
        when(razorpayX.isEnabled()).thenReturn(true);
        when(razorpayX.createPayout(any(), anyLong(), any(), any(), any()))
                .thenReturn(new ObjectMapper().readTree("{\"id\":\"p1\",\"status\":\"processed\",\"utr\":\"UTR1\"}"));
        payoutService.payNow(pilot.getId());
        payoutService.payNow(pilot.getId());
        verify(razorpayX, times(1)).createPayout(eq("fa_1"), eq(120_000L), any(), any(), any());
        assertThat(earned().getFirst().getPayoutId()).isNotNull();
        assertThat(payoutService.summary(pilot.getId()).unpaidAmount()).isEqualByComparingTo("0");
    }

    @Test
    void aBonusWithoutUnpaidJobsIsStillPaid() {
        bonuses.save(PilotBonus.builder().pilotId(pilot.getId()).weekStart(LocalDate.of(2026, 11, 30)).jobs(2)
                .amount(new BigDecimal("200")).earnedAt(LocalDateTime.now().minusDays(1)).build());
        assertThat(payoutService.board(null).due()).anySatisfy(d -> {
            assertThat(d.pilotId()).isEqualTo(pilot.getId());
            assertThat(d.unpaidAmount()).isEqualByComparingTo("200");
        });
        assertThat(payoutService.summary(pilot.getId()).unpaidAmount()).isEqualByComparingTo("200");
    }

    @Test
    void onlyStaffWithThePermissionChangeBonuses() throws Exception {
        String editor = staffToken("ops", Set.of(Permission.SERVICE_ENROLLMENT_READ, Permission.SERVICE_ENROLLMENT_UPDATE));
        String reader = staffToken("view", Set.of(Permission.SERVICE_ENROLLMENT_READ));
        assertThat(send(post(RULES), editor, "{\"jobs\":2,\"amount\":300}").getStatus()).isEqualTo(200);
        assertThat(rules.findAllByOrderByJobs()).singleElement().satisfies(r -> assertThat(r.getAmount()).isEqualByComparingTo("300"));
        assertThat(send(post(RULES), editor, "{\"jobs\":0,\"amount\":300}").getStatus()).isEqualTo(400);
        assertThat(send(post(RULES), editor, "{\"jobs\":5,\"amount\":-1}").getStatus()).isEqualTo(400);
        assertThat(blocked(send(post(RULES), reader, "{\"jobs\":5,\"amount\":1}").getStatus())).isTrue();
        assertThat(blocked(send(post(RULES), token, "{\"jobs\":1,\"amount\":1}").getStatus())).isTrue();
        assertThat(send(get(RULES), reader, null).getStatus()).isEqualTo(200);
        assertThat(send(delete(RULES + "/" + rules.findAll().getFirst().getId()), editor, null).getStatus()).isEqualTo(200);
        assertThat(rules.count()).isZero();
    }

    @Test
    void aLateCompleteKeepsTheTimeOfTheTapWhenPossible() throws Exception {
        ServiceEnrollment job = started();
        Instant tap = Instant.now().minusSeconds(10);
        assertThat(complete(job, "{\"completedAt\":\"" + tap + "\"}")).isEqualTo(200);
        assertThat(jobs.findById(job.getId()).orElseThrow().getJobCompletedAt())
                .isBetween(LocalDateTime.ofInstant(tap, ZoneId.systemDefault()).minusSeconds(1), LocalDateTime.ofInstant(tap, ZoneId.systemDefault()).plusSeconds(1));
        for (String impossible : List.of("2030-01-01T00:00:00Z", "2020-01-01T00:00:00Z")) {
            ServiceEnrollment other = started();
            assertThat(complete(other, "{\"completedAt\":\"" + impossible + "\"}")).isEqualTo(200);
            assertThat(jobs.findById(other.getId()).orElseThrow().getJobCompletedAt()).isAfter(LocalDateTime.now().minusMinutes(1)).isBefore(LocalDateTime.now().plusSeconds(1));
        }
    }

    @Test
    void theStatementIsAPdfOfThatMonth() throws Exception {
        complete(started(), null);
        complete(started(), null);
        String url = "/api/v1/pilots/me/earnings/statement?month=";
        String month = YearMonth.now(ZoneId.of("Asia/Kolkata")).toString();
        MockHttpServletResponse r = send(get(url + month), token, null);
        assertThat(r.getStatus()).isEqualTo(200);
        assertThat(new String(r.getContentAsByteArray(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        com.itextpdf.text.pdf.PdfReader pdf = new com.itextpdf.text.pdf.PdfReader(r.getContentAsByteArray());
        assertThat(com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(pdf, 1)).contains("Rs. 1,200.00", "Rs. 200.00", "Test Pilot");
        if (System.getenv("STATEMENT_OUT") != null) java.nio.file.Files.write(java.nio.file.Path.of(System.getenv("STATEMENT_OUT")), r.getContentAsByteArray());
        assertThat(send(get(url + "2099-01"), token, null).getStatus()).isEqualTo(400);
        assertThat(send(get(url + "abc"), token, null).getStatus()).isEqualTo(400);
    }

    @Test
    void crashesReachStaffAndOnePhoneCannotFloodUs() throws Exception {
        String message = "Crash " + unique();
        for (int i = 0; i < 25; i++) {
            assertThat(send(post("/api/v1/pilots/me/app-errors"), token,
                    "{\"message\":\"" + message + "\\u0000\",\"screen\":\"/home\",\"fatal\":true}").getStatus()).isEqualTo(200);
        }
        String url = "/api/v1/admin/pilots/app-errors";
        var list = new ObjectMapper().readTree(send(get(url), staffToken("ops", Set.of(Permission.SERVICE_ENROLLMENT_READ)), null).getContentAsString()).path("data");
        var mine = java.util.stream.StreamSupport.stream(list.spliterator(), false).filter(x -> message.equals(x.path("message").asText())).toList();
        assertThat(mine).singleElement().satisfies(x -> assertThat(x.path("count").asInt()).isEqualTo(20));
        assertThat(blocked(call(HttpMethod.GET, url, token))).isTrue();
    }
}
