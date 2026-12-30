package com.vayurathaEcom.vayuecom.security;

import com.google.cloud.storage.BlobId;
import com.vayurathaEcom.vayuecom.enitity.pilot.*;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.*;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Deleting a pilot account: what goes, what stays, and when it is refused. */
class PilotAccountDeletionTest extends SecurityTestBase {

    private static final String ME = "/api/v1/pilots/me";

    @Autowired PilotRepository pilots;
    @Autowired com.vayurathaEcom.vayuecom.service.pilot.PilotAccountService accountService;
    @Autowired PilotDocumentRepository documents;
    @Autowired PilotOtpRepository otps;
    @Autowired PilotJobDeclineRepository declines;
    @Autowired PilotJobRepository jobs;
    @Autowired PilotPayoutRepository payouts;
    @Autowired PilotPayoutAccountRepository accounts;

    private Pilot pilot;
    private String token;

    @BeforeEach
    void newPilot() {
        String mobile = "9" + unique().substring(1);
        pilot = pilots.save(Pilot.builder().mobile(mobile).fullName("Test Pilot").city("Salem").build());
        token = jwt.generatePilotToken(mobile, pilot.getId());
    }

    private ServiceEnrollment job(PilotJobStatus status, Long payoutId) {
        boolean done = status == PilotJobStatus.COMPLETED;
        return jobs.save(ServiceEnrollment.builder().serviceEnrollmentId("T" + unique()).fullName("Customer").serviceName("Spray")
                .email("c@test.local").mobileNumber("9000000000").bookingDate("2026-12-01").slotTime("10:00").address("x").additionalNotes("x")
                .assignedPilotId(pilot.getId()).assignedPilotName("Test Pilot").assignedPilotPhone(pilot.getMobile())
                .pilotLat(11.0).pilotLng(78.0).pilotJobStatus(status).pilotPayout(new BigDecimal("500")).pilotPayoutId(payoutId)
                .jobCompletedAt(done ? LocalDateTime.now().minusDays(1) : null).build());
    }

    private PilotPayout payout(PilotPayout.Status status) {
        return payouts.save(PilotPayout.builder().pilotId(pilot.getId()).amount(new BigDecimal("500")).jobCount(1)
                .status(status).destination("HDFC ••1234").build());
    }

    @Test
    void personalDataGoesAndBusinessRecordsStayWithoutTheName() throws Exception {
        documents.save(PilotDocument.builder().pilotId(pilot.getId()).type(PilotDocumentType.AADHAAR_FRONT).storageKey("pilots/kyc/a.jpg").build());
        accounts.save(PilotPayoutAccount.builder().pilotId(pilot.getId()).method(PilotPayoutAccount.Method.UPI)
                .upiId("a@upi").status(PilotPayoutAccount.Status.VERIFIED).build());
        otps.save(PilotOtp.builder().mobile(pilot.getMobile()).purpose(PilotOtpPurpose.LOGIN).otpHash("x").expiresAt(LocalDateTime.now()).build());
        declines.save(PilotJobDecline.builder().pilotId(pilot.getId()).enrollmentId(1L).build());
        PilotPayout paid = payout(PilotPayout.Status.PAID);
        ServiceEnrollment done = job(PilotJobStatus.COMPLETED, paid.getId());

        assertThat(call(HttpMethod.DELETE, ME, token)).isEqualTo(200);
        assertThat(call(HttpMethod.GET, ME, token)).as("signed out at once").isEqualTo(401);
        waited(29);
        accountService.deleteWaitingAccounts();
        verify(storage, never()).delete(any(BlobId.class));
        assertThat(pilots.existsById(pilot.getId())).as("kept for 30 days").isTrue();
        waited(31);
        accountService.deleteWaitingAccounts();

        verify(storage).delete(BlobId.of("x", "pilots/kyc/a.jpg"));
        assertThat(pilots.existsById(pilot.getId())).isFalse();
        assertThat(documents.findByPilotId(pilot.getId())).isEmpty();
        assertThat(accounts.findByPilotId(pilot.getId())).isEmpty();
        assertThat(declines.findEnrollmentIdsByPilotId(pilot.getId())).isEmpty();
        assertThat(otps.countByMobileAndCreatedAtAfter(pilot.getMobile(), LocalDateTime.now().minusDays(1))).isZero();

        ServiceEnrollment kept = jobs.findById(done.getId()).orElseThrow();
        assertThat(kept.getAssignedPilotName()).isEqualTo("Former partner");
        assertThat(kept.getAssignedPilotPhone()).isNull();
        assertThat(kept.getPilotLat()).isNull();
        PilotPayout keptPayout = payouts.findById(paid.getId()).orElseThrow();
        assertThat(keptPayout.getAmount()).isEqualByComparingTo("500");
        assertThat(keptPayout.getDestination()).isNull();

        assertThat(call(HttpMethod.GET, ME, token)).as("old sign-in").isEqualTo(401);
    }

    /** As if the pilot had asked this many days ago. */
    private void waited(int days) {
        Pilot p = pilots.findById(pilot.getId()).orElseThrow();
        p.setDeletionRequestedAt(LocalDateTime.now().minusDays(days));
        pilots.save(p);
    }

    @Test
    void signingInAgainKeepsTheAccount() throws Exception {
        pilot.setStatus(PilotStatus.APPROVED);
        pilot.setOnline(true);
        pilots.save(pilot);
        assertThat(call(HttpMethod.DELETE, ME, token)).isEqualTo(200);
        Pilot closed = pilots.findById(pilot.getId()).orElseThrow();
        assertThat(closed.getStatus()).as("hidden from jobs and customers").isEqualTo(PilotStatus.SUSPENDED);
        assertThat(closed.getOnline()).isFalse();

        String admin = staffToken("ops", java.util.EnumSet.of(com.vayurathaEcom.vayuecom.enums.Permission.PILOT_READ, com.vayurathaEcom.vayuecom.enums.Permission.PILOT_UPDATE));
        var approve = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/admin/pilots/" + pilot.getId() + "/status")
                .header("Authorization", "Bearer " + admin).contentType("application/json").content("{\"status\":\"SUSPENDED\"}")).andReturn().getResponse();
        assertThat(approve.getStatus()).as("staff cannot change it").isEqualTo(409);
        assertThat(mvc.perform(get("/api/v1/admin/pilots").header("Authorization", "Bearer " + admin)).andReturn().getResponse().getContentAsString()).contains("\"deletesAt\":\"20");

        otps.save(PilotOtp.builder().mobile(pilot.getMobile()).purpose(PilotOtpPurpose.LOGIN).otpHash(encoder.encode("123456")).expiresAt(LocalDateTime.now().plusMinutes(5)).build());
        String body = "{\"mobile\":\"" + pilot.getMobile() + "\",\"purpose\":\"LOGIN\",\"otp\":\"123456\"}";
        String signedIn = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/pilot-auth/verify-otp")
                .contentType("application/json").content(body)).andReturn().getResponse().getContentAsString();
        assertThat(signedIn).contains("\"restored\":true");
        assertThat(pilots.findById(pilot.getId()).orElseThrow().getStatus()).isEqualTo(PilotStatus.APPROVED);
        assertThat(call(HttpMethod.GET, ME, token)).isEqualTo(200);
        accountService.deleteWaitingAccounts();
        assertThat(pilots.existsById(pilot.getId())).isTrue();
    }

    @Test
    void refusedWithAJobInProgress() throws Exception {
        job(PilotJobStatus.ASSIGNED, null);
        assertThat(call(HttpMethod.DELETE, ME, token)).isEqualTo(409);
        assertThat(pilots.existsById(pilot.getId())).isTrue();
    }

    @Test
    void refusedWhileMoneyIsOwed() throws Exception {
        ServiceEnrollment done = job(PilotJobStatus.COMPLETED, null);
        assertThat(call(HttpMethod.DELETE, ME, token)).as("unpaid job").isEqualTo(409);
        done.setPilotPayoutId(payout(PilotPayout.Status.PROCESSING).getId());
        jobs.save(done);
        assertThat(call(HttpMethod.DELETE, ME, token)).as("payout on its way").isEqualTo(409);
        assertThat(pilots.existsById(pilot.getId())).isTrue();
    }

    @Test
    void nothingIsDeletedWhenAFileCannotBeRemoved() throws Exception {
        documents.save(PilotDocument.builder().pilotId(pilot.getId()).type(PilotDocumentType.AADHAAR_FRONT).storageKey("k").build());
        when(storage.delete(any(BlobId.class))).thenThrow(new RuntimeException("down"));
        assertThat(call(HttpMethod.DELETE, ME, token)).isEqualTo(200);
        waited(31);
        accountService.deleteWaitingAccounts();
        assertThat(pilots.existsById(pilot.getId())).isTrue();
        assertThat(documents.findByPilotId(pilot.getId())).as("tried again later").hasSize(1);
        reset(storage);
        accountService.deleteWaitingAccounts();
        assertThat(pilots.existsById(pilot.getId())).isFalse();
    }

    @Test
    void onlyThePilotCanDeleteAndThePageIsPublic() throws Exception {
        assertThat(call(HttpMethod.DELETE, ME, null)).isEqualTo(401);
        assertThat(blocked(call(HttpMethod.DELETE, ME, tokenFor(customer("cust"))))).isTrue();
        assertThat(pilots.existsById(pilot.getId())).isTrue();

        var page = mvc.perform(get("/delete-account")).andReturn().getResponse();
        assertThat(page.getStatus()).isEqualTo(200);
        assertThat(page.getContentType()).startsWith("text/html");
        assertThat(page.getContentAsString()).contains("V1 Operators", "Delete your account");
    }
}
