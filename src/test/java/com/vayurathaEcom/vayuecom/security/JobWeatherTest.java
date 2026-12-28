package com.vayurathaEcom.vayuecom.security;

import com.sun.net.httpserver.HttpServer;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.pilot.JobWeatherService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Weather on the pilot's job page. Google is replaced by a small local server: no real calls. */
class JobWeatherTest extends SecurityTestBase {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    @Autowired JobWeatherService weather;
    @Autowired PilotRepository pilots;
    @Autowired PilotJobRepository jobs;
    private final List<String> calls = new CopyOnWriteArrayList<>();
    private HttpServer google;
    private int status = 200;
    private Pilot pilot;

    @BeforeEach
    void fakeGoogle() throws Exception {
        google = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        google.createContext("/", ex -> {
            String url = ex.getRequestURI().toString();
            calls.add(url + " key=" + ex.getRequestHeaders().getFirst("X-Goog-Api-Key"));
            byte[] out = (status != 200 ? "{}" : url.contains("hours:") ? hours() : days()).getBytes();
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        google.start();
        set("baseUrl", "http://127.0.0.1:" + google.getAddress().getPort());
        set("apiKey", "test-key");
        ((Map<?, ?>) ReflectionTestUtils.getField(weather, "saved")).clear();
        pilot = pilots.save(Pilot.builder().mobile("9" + unique().substring(1)).fullName("P").city("Salem").status(PilotStatus.APPROVED).online(true).build());
    }

    @AfterEach
    void stop() {
        set("apiKey", "");
        google.stop(0);
    }

    @Test
    void theHourOfTheJobOnTheLastDay() throws Exception {
        LocalDateTime in3h = LocalDateTime.now(IST).plusHours(3);
        var job = job(in3h.toLocalDate(), in3h.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a", java.util.Locale.ENGLISH)), 11.123456);
        String body = body(job, pilot);
        // hour number 3 of the fake forecast
        assertThat(body).contains("\"status\":\"OK\"", "\"period\":\"HOUR\"", "\"temperatureC\":33", "\"rainPercent\":60", "\"windKmh\":10", "[\"RAIN\"]");
        assertThat(calls).singleElement().asString().contains("location.latitude=11.12&", "key=test-key").doesNotContain("11.1234");
        body(job, pilot);
        assertThat(calls).as("kept for a while").hasSize(1);
    }

    @Test
    void theDayBeforeThatAndWhatIsMissing() throws Exception {
        LocalDate today = LocalDate.now(IST);
        assertThat(body(job(today.plusDays(4), "10:00 AM", 11.0), pilot))
                .contains("\"period\":\"DAY\"", "Windy", "\"temperatureC\":31", "\"gustKmh\":40", "[\"STORM\",\"WIND\"]");
        assertThat(body(job(today.plusDays(12), "10:00 AM", 11.0), pilot)).contains("TOO_EARLY");
        assertThat(body(job(today.plusDays(4), "10:00 AM", null), pilot)).contains("NO_LOCATION");
        assertThat(calls).hasSize(1);
    }

    @Test
    void currentHourAtTheSiteAndGoogleProblems() throws Exception {
        var job = job(LocalDate.now(IST).plusDays(4), "10:00 AM", 12.0);
        job.setPilotJobStatus(PilotJobStatus.ARRIVED);
        jobs.save(job);
        assertThat(body(job, pilot)).contains("\"period\":\"NOW\"", "\"temperatureC\":30");

        ((Map<?, ?>) ReflectionTestUtils.getField(weather, "saved")).clear();
        status = 403;
        assertThat(body(job, pilot)).contains("\"success\":true", "UNAVAILABLE");
        set("apiKey", "");
        assertThat(body(job, pilot)).contains("UNAVAILABLE");
        Pilot other = pilots.save(Pilot.builder().mobile("9" + unique().substring(1)).fullName("O").city("Salem").status(PilotStatus.APPROVED).build());
        assertThat(body(job, other)).as("another pilot's job").contains("\"success\":false").doesNotContain("UNAVAILABLE");
    }

    private void set(String field, String value) {
        ReflectionTestUtils.setField(weather, field, value);
    }

    private ServiceEnrollment job(LocalDate day, String slot, Double lat) {
        return jobs.save(ServiceEnrollment.builder().serviceEnrollmentId("T" + unique()).fullName("C").serviceName("Spray")
                .email("c@test.local").mobileNumber("9000000000").bookingDate(day.toString()).slotTime(slot).address("x").additionalNotes("x")
                .paymentStatus("PAID").amount(BigDecimal.TEN).startJobOtp("1234").assignedPilotId(pilot.getId())
                .pilotJobStatus(PilotJobStatus.ASSIGNED).siteLat(lat).siteLng(lat == null ? null : 78.0).build());
    }

    private String body(ServiceEnrollment job, Pilot p) throws Exception {
        return mvc.perform(get("/api/v1/pilots/me/jobs/" + job.getId() + "/weather")
                .header("Authorization", "Bearer " + jwt.generatePilotToken(p.getMobile(), p.getId()))).andReturn().getResponse().getContentAsString();
    }

    private static String hours() {
        Instant first = Instant.now().truncatedTo(ChronoUnit.HOURS);
        // India is 5:30 ahead, Google's hours start on the UTC hour
        StringBuilder s = new StringBuilder("{\"forecastHours\":[");
        for (int i = 0; i < 24; i++) {
            s.append(i == 0 ? "" : ",").append("""
                    {"interval":{"startTime":"%s"},"weatherCondition":{"description":{"text":"Rain"}},"temperature":{"degrees":%d.2},
                    "precipitation":{"probability":{"percent":%d}},"wind":{"speed":{"value":10},"gust":{"value":18}},"thunderstormProbability":5}"""
                    .formatted(first.plusSeconds(3600L * i), 30 + i, i == 3 ? 60 : 10));
        }
        return s.append("]}").toString();
    }

    private static String days() {
        LocalDate d = LocalDate.now(IST).plusDays(4);
        return """
                {"forecastDays":[{"displayDate":{"year":%d,"month":%d,"day":%d},"maxTemperature":{"degrees":31.4},
                "daytimeForecast":{"weatherCondition":{"description":{"text":"Windy"}},"precipitation":{"probability":{"percent":20}},
                "wind":{"speed":{"value":22},"gust":{"value":40}},"thunderstormProbability":35}}]}""".formatted(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
    }
}
