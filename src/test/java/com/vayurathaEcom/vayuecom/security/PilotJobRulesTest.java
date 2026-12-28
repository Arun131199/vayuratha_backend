package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import com.vayurathaEcom.vayuecom.service.pilot.PilotJobReminderService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** One job per time slot, giving a job back, and reminders. */
class PilotJobRulesTest extends SecurityTestBase {

    @Autowired PilotRepository pilots;
    @Autowired PilotJobRepository jobs;
    @Autowired PilotJobCancellationRepository cancellations;
    @Autowired PilotJobPhotoRepository photos;
    @Autowired PilotJobReminderService reminders;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    private final String day = LocalDate.now().plusDays(5).toString();
    private ServiceEntity service;
    private Pilot pilot;
    private String token;

    @BeforeEach
    void newPilot() {
        service = tx.execute(s -> {
            ServiceEntity x = ServiceEntity.builder().serviceId("S" + unique()).serviceName("Spray").aboutService("Crop spraying by drone")
                    .serviceImage("x").useCases(new ArrayList<>()).traditionalSpecific(new ArrayList<>()).droneSpecific(new ArrayList<>())
                    .photos(new ArrayList<>()).basePrice(new BigDecimal("1180")).build();
            em.persist(x);
            return x;
        });
        pilot = pilot();
        token = jwt.generatePilotToken(pilot.getMobile(), pilot.getId());
    }

    private Pilot pilot() {
        return pilots.save(Pilot.builder().mobile("9" + unique().substring(1)).fullName("Test Pilot").city("Salem")
                .status(PilotStatus.APPROVED).online(true).specialities(new ArrayList<>(List.of(service))).build());
    }

    private ServiceEnrollment open(String date, String slot) {
        return jobs.save(ServiceEnrollment.builder().serviceEnrollmentId("T" + unique()).fullName("Customer").serviceName("Spray")
                .email("c@test.local").mobileNumber("9000000000").bookingDate(date).slotTime(slot).address("x").additionalNotes("x")
                .serviceId(service.getId()).paymentStatus("PAID").amount(new BigDecimal("1180")).startJobOtp("1234").build());
    }

    private int post(String token, long job, String action, String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/v1/pilots/me/jobs/" + job + "/" + action).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(body)).andReturn().getResponse().getStatus();
    }

    private String available(String token) throws Exception {
        return mvc.perform(get("/api/v1/pilots/me/jobs/available").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void oneJobPerTimeSlot() throws Exception {
        ServiceEnrollment first = open(day, "07:00 AM"), same = open(day, "7:00 AM"), near = open(day, "08:30 AM"),
                later = open(day, "09:30 AM"), nextDay = open(LocalDate.parse(day).plusDays(1).toString(), "07:00 AM");
        assertThat(available(token)).contains(same.getServiceEnrollmentId());
        assertThat(post(token, first.getId(), "accept", "{}")).isEqualTo(200);
        assertThat(available(token)).doesNotContain(same.getServiceEnrollmentId()).contains(later.getServiceEnrollmentId());
        assertThat(post(token, same.getId(), "accept", "{}")).isEqualTo(409);
        assertThat(post(token, near.getId(), "accept", "{}")).isEqualTo(409);
        assertThat(post(token, later.getId(), "accept", "{}")).isEqualTo(200);
        assertThat(post(token, nextDay.getId(), "accept", "{}")).isEqualTo(200);

        Pilot other = pilot();
        assertThat(post(jwt.generatePilotToken(other.getMobile(), other.getId()), same.getId(), "accept", "{}")).isEqualTo(200);
    }

    @Test
    void twoTapsAtOnceGetOnlyOneJob() throws Exception {
        ServiceEnrollment a = open(day, "04:30 PM"), b = open(day, "04:30 PM");
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Callable<Integer>> calls = List.of(() -> post(token, a.getId(), "accept", "{}"), () -> post(token, b.getId(), "accept", "{}"));
            List<Integer> codes = new ArrayList<>();
            for (var f : pool.invokeAll(calls)) codes.add(f.get());
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
        }
    }

    @Test
    void aCancelledJobGoesBackToTheOtherPilots() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        post(token, job.getId(), "accept", "{}");
        assertThat(post(token, job.getId(), "cancel", "{}")).as("no reason").isEqualTo(400);
        assertThat(post(token, job.getId(), "cancel", "{\"reason\":\"OTHER\"}")).as("other without text").isEqualTo(400);

        Pilot other = pilot();
        String otherToken = jwt.generatePilotToken(other.getMobile(), other.getId());
        assertThat(post(otherToken, job.getId(), "cancel", "{\"reason\":\"UNWELL\"}")).as("not their job").isEqualTo(404);

        assertThat(post(token, job.getId(), "cancel", "{\"reason\":\"DRONE_ISSUE\",\"comment\":\"motor\"}")).isEqualTo(200);
        ServiceEnrollment freed = jobs.findById(job.getId()).orElseThrow();
        assertThat(freed.getAssignedPilotId()).isNull();
        assertThat(freed.getPilotJobStatus()).isNull();
        assertThat(freed.getPilotPayout()).isNull();
        assertThat(freed.getCancelledAt()).as("the booking itself stays").isNull();
        verify(pilotNotifications).customerPilotCancelled(any());
        verify(pilotNotifications).pilotsNewJob(any());

        String home = mvc.perform(get("/api/v1/dashboard/insights").header("Authorization", "Bearer " + staffToken("ops", Set.of(Permission.DASHBOARD_VIEW, Permission.SERVICE_ENROLLMENT_READ))))
                .andReturn().getResponse().getContentAsString();
        assertThat(home).as("shown to staff until another pilot takes it").contains("PILOT_CANCELLED_JOBS");

        assertThat(available(token)).as("not offered again").doesNotContain(job.getServiceEnrollmentId());
        assertThat(post(otherToken, job.getId(), "accept", "{}")).isEqualTo(200);

        String admin = staffToken("ops", Set.of(Permission.SERVICE_ENROLLMENT_READ));
        String overview = mvc.perform(get("/api/v1/admin/pilots/" + pilot.getId() + "/overview")
                .header("Authorization", "Bearer " + admin)).andReturn().getResponse().getContentAsString();
        assertThat(overview).contains("Drone or battery problem: motor", job.getServiceEnrollmentId());
    }

    @Test
    void aStartedJobCannotBeCancelled() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        post(token, job.getId(), "accept", "{}");
        assertThat(post(token, job.getId(), "start", "{\"otp\":\"1234\"}")).isEqualTo(200);
        assertThat(post(token, job.getId(), "cancel", "{\"reason\":\"UNWELL\"}")).isEqualTo(409);
        assertThat(cancellations.findByPilotIdOrderByCreatedAtDesc(pilot.getId())).isEmpty();
    }

    @Test
    void remindersGoOutOnceAndAgainForANewPilot() throws Exception {
        ServiceEnrollment job = open(day, "09:30 AM");
        post(token, job.getId(), "accept", "{}");
        LocalDate date = LocalDate.parse(day);
        LocalDateTime evening = date.minusDays(1).atTime(18, 5), soon = date.atTime(7, 40);

        remind(evening);
        verify(pilotNotifications, never()).pilotJobReminder(isJob(job), anyBoolean()); // accepted just now

        acceptedAnHourAgo(job);
        remind(evening.minusHours(3));
        remind(date.atTime(6, 0));
        remind(date.atTime(10, 0));
        verify(pilotNotifications, never()).pilotJobReminder(isJob(job), anyBoolean());

        remind(evening);
        remind(evening.plusMinutes(5));
        remind(soon);
        remind(soon.plusMinutes(5));
        verify(pilotNotifications, times(1)).pilotJobReminder(isJob(job), eq(false));
        verify(pilotNotifications, times(1)).pilotJobReminder(isJob(job), eq(true));

        post(token, job.getId(), "cancel", "{\"reason\":\"UNWELL\"}");
        remind(soon);
        verify(pilotNotifications, times(1)).pilotJobReminder(isJob(job), eq(true));
        Pilot other = pilot();
        post(jwt.generatePilotToken(other.getMobile(), other.getId()), job.getId(), "accept", "{}");
        acceptedAnHourAgo(job);
        remind(soon);
        verify(pilotNotifications, times(2)).pilotJobReminder(isJob(job), eq(true));
    }

    // ---- Staff choose the pilot in the dashboard ----

    private String staffPilot(String staff, long job, Long pilotId) throws Exception {
        var r = pilotId == null ? get("/api/v1/admin/service-enrollments/" + job + "/pilots")
                : org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/admin/service-enrollments/" + job + "/pilot")
                .contentType("application/json").content("{\"pilotId\":" + pilotId + "}");
        var res = mvc.perform(r.header("Authorization", "Bearer " + staff)).andReturn().getResponse();
        return res.getStatus() + " " + res.getContentAsString();
    }

    @Test
    void staffAssignAndChangeThePilot() throws Exception {
        String staff = staffToken("ops", Set.of(Permission.ORDER_UPDATE));
        ServiceEnrollment job = open(day, "07:00 AM"), near = open(day, "08:00 AM");
        Pilot second = pilot();
        String choices = staffPilot(staff, job.getId(), null);
        assertThat(choices).startsWith("200").contains("\"id\":" + pilot.getId(), "\"id\":" + second.getId());

        assertThat(staffPilot(staff, job.getId(), pilot.getId())).startsWith("200");
        ServiceEnrollment now = jobs.findById(job.getId()).orElseThrow();
        assertThat(now.getAssignedPilotId()).isEqualTo(pilot.getId());
        assertThat(now.getPilotPayout()).isEqualByComparingTo("800");
        verify(pilotNotifications).pilotJobAssigned(any(), isJob(job));
        verify(pilotNotifications).customerPilotAssigned(isJob(job));
        assertThat(staffPilot(staff, job.getId(), pilot.getId())).as("same pilot").startsWith("409");
        assertThat(staffPilot(staff, near.getId(), null)).contains("Has job " + job.getServiceEnrollmentId());
        assertThat(staffPilot(staff, near.getId(), pilot.getId())).as("too close").startsWith("409");

        post(token, job.getId(), "arrived", "{}");
        assertThat(photo(token, job.getId(), "BEFORE", "image/jpeg")).isEqualTo(200);
        assertThat(staffPilot(staff, job.getId(), second.getId())).startsWith("200");
        now = jobs.findById(job.getId()).orElseThrow();
        assertThat(now.getAssignedPilotId()).isEqualTo(second.getId());
        assertThat(now.getPilotJobStatus()).isEqualTo(PilotJobStatus.ASSIGNED);
        assertThat(photos.findByEnrollmentIdAndPilotIdOrderById(job.getId(), pilot.getId())).isEmpty();
        verify(pilotNotifications).pilotJobMoved(argThat(p -> p.getId().equals(pilot.getId())), isJob(job));
        assertThat(post(token, job.getId(), "start", "{\"otp\":\"1234\"}")).as("the old pilot is out").isEqualTo(404);

        String secondToken = jwt.generatePilotToken(second.getMobile(), second.getId());
        assertThat(post(secondToken, job.getId(), "start", "{\"otp\":\"1234\"}")).isEqualTo(200);
        assertThat(staffPilot(staff, job.getId(), pilot.getId())).as("already started").startsWith("409");
    }

    @Test
    void whoAndWhatCannotBeAssigned() throws Exception {
        String staff = staffToken("ops", Set.of(Permission.SERVICE_ENROLLMENT_UPDATE));
        ServiceEnrollment unpaid = open(day, "07:00 AM"), old = open(LocalDate.now().minusDays(3).toString(), "07:00 AM"), job = open(day, "12:00 PM");
        unpaid.setPaymentStatus("PENDING_PAYMENT");
        jobs.save(unpaid);
        assertThat(staffPilot(staff, unpaid.getId(), pilot.getId())).startsWith("409");
        assertThat(staffPilot(staff, old.getId(), pilot.getId())).startsWith("409");
        assertThat(staffPilot(staff, job.getId(), -1L)).startsWith("404");
        for (String other : List.of(staffToken("reader", Set.of(Permission.SERVICE_ENROLLMENT_READ)), token, tokenFor(customer("c")))) {
            assertThat(staffPilot(other, job.getId(), pilot.getId())).startsWith("403");
            assertThat(staffPilot(other, job.getId(), null)).startsWith("403");
        }
    }

    // ---- Work proof (the new app sends X-Pilot-App: 2) ----

    private static final String CHECKLIST = "[\"BATTERY\",\"PROPELLER\",\"WEATHER\",\"AIRSPACE\"]";

    private int postNew(long job, String action, String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/v1/pilots/me/jobs/" + job + "/" + action).header("Authorization", "Bearer " + token).header("X-Pilot-App", "2")
                .contentType("application/json").content(body)).andReturn().getResponse().getStatus();
    }

    private int photo(String token, long job, String stage, String type) throws Exception {
        return mvc.perform(multipart("/api/v1/pilots/me/jobs/" + job + "/photos/" + stage)
                .file(new MockMultipartFile("file", "a.jpg", type, new byte[]{1, 2, 3}))
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    @Test
    void theNewAppNeedsArrivalPhotosAndChecklist() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        job.setSiteLat(11.7000);
        job.setSiteLng(78.0000);
        jobs.save(job);
        long id = job.getId();
        post(token, id, "accept", "{}");
        String ready = "{\"otp\":\"1234\",\"checklist\":" + CHECKLIST + "}";

        assertThat(photo(token, id, "BEFORE", "image/jpeg")).as("not at the site yet").isEqualTo(409);
        assertThat(postNew(id, "start", ready)).as("not arrived").isEqualTo(409);
        assertThat(postNew(id, "arrived", "{}")).as("no location").isEqualTo(422);
        assertThat(postNew(id, "arrived", "{\"lat\":11.75,\"lng\":78.0}")).as("5.5 km away").isEqualTo(422);
        assertThat(postNew(id, "arrived", "{\"lat\":11.702,\"lng\":78.0}")).as("220 m away").isEqualTo(200);
        assertThat(jobs.findById(id).orElseThrow().getPilotArrivalDistanceM()).isBetween(200, 240);

        assertThat(postNew(id, "start", ready)).as("no before photo").isEqualTo(409);
        assertThat(photo(token, id, "BEFORE", "application/pdf")).isEqualTo(400);
        assertThat(photo(token, id, "AFTER", "image/jpeg")).as("too early").isEqualTo(409);
        for (int i = 0; i < 4; i++) assertThat(photo(token, id, "BEFORE", "image/jpeg")).isEqualTo(200);
        assertThat(photo(token, id, "BEFORE", "image/jpeg")).as("limit").isEqualTo(409);
        assertThat(postNew(id, "start", "{\"otp\":\"1234\",\"checklist\":[\"BATTERY\"]}")).as("checklist").isEqualTo(409);
        assertThat(jobs.findById(id).orElseThrow().getStartOtpAttempts()).as("no OTP try used").isZero();
        assertThat(postNew(id, "start", ready)).isEqualTo(200);

        assertThat(postNew(id, "complete", "{}")).as("no after photo").isEqualTo(409);
        assertThat(photo(token, id, "AFTER", "image/jpeg")).isEqualTo(200);
        var owner = customer("owner");
        ServiceEnrollment mine = jobs.findById(id).orElseThrow();
        mine.setEmail(owner.getEmail());
        jobs.save(mine);
        assertThat(customerPhotos(id, owner)).as("not finished").doesNotContain("BEFORE");
        assertThat(postNew(id, "complete", "{}")).isEqualTo(200);
        assertThat(customerPhotos(id, owner)).contains("\"BEFORE\"", "\"AFTER\"");
        assertThat(customerPhotos(id, customer("other"))).as("someone else").doesNotContain("BEFORE").contains("Booking not found");
        assertThat(photo(token, id, "AFTER", "image/jpeg")).as("proof is fixed").isEqualTo(409);

        String url = "/api/v1/admin/service-enrollments/" + id + "/work";
        String work = mvc.perform(get(url).header("Authorization", "Bearer " + staffToken("ops", Set.of(Permission.ORDER_READ))))
                .andReturn().getResponse().getContentAsString();
        assertThat(work).contains("Test Pilot", "\"BEFORE\"", "\"AFTER\"");
        assertThat(blocked(call(org.springframework.http.HttpMethod.GET, url, token))).as("pilot").isTrue();
        assertThat(blocked(call(org.springframework.http.HttpMethod.GET, url, tokenFor(customer("c"))))).as("customer").isTrue();
        assertThat(call(org.springframework.http.HttpMethod.GET, url, null)).isEqualTo(401);
    }

    private String customerPhotos(long job, com.vayurathaEcom.vayuecom.enitity.User user) throws Exception {
        return mvc.perform(get("/api/v1/service-enrollments/" + job + "/photos").header("Authorization", "Bearer " + tokenFor(user)))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void farAwayNeedsAReasonAndStaffSeeIt() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        job.setSiteLat(11.7);
        job.setSiteLng(78.0);
        jobs.save(job);
        post(token, job.getId(), "accept", "{}");
        assertThat(postNew(job.getId(), "arrived", "{\"lat\":11.75,\"lng\":78.0,\"reason\":\"Map pin is wrong\"}")).isEqualTo(200);
        assertThat(jobs.findById(job.getId()).orElseThrow().getPilotArrivalNote()).isEqualTo("Map pin is wrong");
    }

    @Test
    void theAppAlreadyInThePlayStoreStillWorks() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        job.setSiteLat(11.7);
        job.setSiteLng(78.0);
        jobs.save(job);
        assertThat(post(token, job.getId(), "accept", "{}")).isEqualTo(200);
        assertThat(post(token, job.getId(), "arrived", "{}")).isEqualTo(200);
        assertThat(post(token, job.getId(), "start", "{\"otp\":\"1234\"}")).isEqualTo(200);
        assertThat(post(token, job.getId(), "complete", "{}")).isEqualTo(200);
    }

    @Test
    void photosBelongToOnePilotAndGoWhenTheJobIsGivenBack() throws Exception {
        ServiceEnrollment job = open(day, "07:00 AM");
        post(token, job.getId(), "accept", "{}");
        post(token, job.getId(), "arrived", "{}");
        assertThat(photo(token, job.getId(), "BEFORE", "image/jpeg")).isEqualTo(200);
        long photoId = photos.findByEnrollmentIdAndPilotIdOrderById(job.getId(), pilot.getId()).getFirst().getId();

        Pilot other = pilot();
        String otherToken = jwt.generatePilotToken(other.getMobile(), other.getId());
        String url = "/api/v1/pilots/me/jobs/" + job.getId() + "/photos/" + photoId;
        assertThat(photo(otherToken, job.getId(), "BEFORE", "image/jpeg")).isEqualTo(404);
        assertThat(call(org.springframework.http.HttpMethod.DELETE, url, otherToken)).isEqualTo(404);
        assertThat(call(org.springframework.http.HttpMethod.DELETE, url, token)).isEqualTo(200);

        photo(token, job.getId(), "BEFORE", "image/jpeg");
        assertThat(post(token, job.getId(), "cancel", "{\"reason\":\"UNWELL\"}")).isEqualTo(200);
        assertThat(photos.findByEnrollmentIdAndPilotIdOrderById(job.getId(), pilot.getId())).isEmpty();
        verify(storage, times(2)).delete(any(com.google.cloud.storage.BlobId.class));
    }

    @Test
    void noJobsOnLeaveOrOutsideWorkingHours() throws Exception {
        ServiceEnrollment morning = open(day, "07:00 AM"), evening = open(day, "04:30 PM");
        assertThat(availability("{\"workFrom\":\"08:00\",\"workTo\":\"18:00\",\"daysOff\":[]}")).isEqualTo(200);
        assertThat(available(token)).contains(evening.getServiceEnrollmentId()).doesNotContain(morning.getServiceEnrollmentId());
        assertThat(post(token, morning.getId(), "accept", "{}")).isEqualTo(409);

        assertThat(availability("{\"daysOff\":[\"" + day + "\"]}")).isEqualTo(200);
        assertThat(availability("{\"daysOff\":[\"" + day + "\"]}")).as("saving twice").isEqualTo(200);
        assertThat(available(token)).doesNotContain(evening.getServiceEnrollmentId());
        assertThat(post(token, evening.getId(), "accept", "{}")).isEqualTo(409);

        assertThat(availability("{\"daysOff\":[]}")).isEqualTo(200);
        assertThat(post(token, evening.getId(), "accept", "{}")).isEqualTo(200);
        assertThat(availability("{\"daysOff\":[\"" + day + "\"]}")).as("a job that day").isEqualTo(409);
        assertThat(availability("{\"workFrom\":\"18:00\",\"workTo\":\"08:00\"}")).isEqualTo(400);
        assertThat(availability("{\"workFrom\":\"08:00\"}")).isEqualTo(400);
    }

    private int availability(String body) throws Exception {
        return mvc.perform(put("/api/v1/pilots/me/availability").header("Authorization", "Bearer " + token)
                .contentType("application/json").content(body)).andReturn().getResponse().getStatus();
    }

    private void remind(LocalDateTime now) {
        ReflectionTestUtils.invokeMethod(reminders, "remind", now);
    }

    private void acceptedAnHourAgo(ServiceEnrollment job) {
        ServiceEnrollment e = jobs.findById(job.getId()).orElseThrow();
        e.setPilotAssignedAt(LocalDateTime.now().minusHours(1));
        jobs.save(e);
    }

    private static ServiceEnrollment isJob(ServiceEnrollment job) {
        return argThat(e -> e != null && e.getId() == job.getId());
    }
}
