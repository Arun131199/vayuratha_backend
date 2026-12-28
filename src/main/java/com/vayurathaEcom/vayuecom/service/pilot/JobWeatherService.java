package com.vayurathaEcom.vayuecom.service.pilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.JobWeather;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Google's forecast for the place and time of a pilot's job: the exact hour on the last day, before that the daytime of the date. */
@Slf4j
@Service
public class JobWeatherService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Set<String> LANGUAGES = Set.of("en", "ta", "hi");
    /** Google's terms: a forecast may be kept for one hour at most, in memory only. */
    private static final Duration KEEP = Duration.ofMinutes(45);

    private record Saved(Instant at, JsonNode forecast) {}

    private final Map<String, Saved> saved = new ConcurrentHashMap<>();
    private final ObjectMapper json = new ObjectMapper();
    private final RestTemplate http;

    @Value("${google.weather.base-url:https://weather.googleapis.com}")
    private String baseUrl;
    @Value("${google.weather.api-key:}")
    private String apiKey;
    @Value("${weather.warn.rain-percent:50}")
    private int warnRain;
    @Value("${weather.warn.wind-kmh:29}")
    private int warnWind;
    @Value("${weather.warn.gust-kmh:36}")
    private int warnGust;
    @Value("${weather.warn.storm-percent:30}")
    private int warnStorm;

    public JobWeatherService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(6000);
        http = new RestTemplate(factory);
    }

    public JobWeather forJob(ServiceEnrollment job, String lang) {
        return forJob(job, lang, LocalDateTime.now(IST));
    }

    JobWeather forJob(ServiceEnrollment job, String lang, LocalDateTime now) {
        if (job.getSiteLat() == null || job.getSiteLng() == null) return JobWeather.none("NO_LOCATION");

        boolean atWork = job.getPilotJobStatus() == PilotJobStatus.ARRIVED || job.getPilotJobStatus() == PilotJobStatus.IN_PROGRESS;
        LocalDateTime start = atWork ? now : BookingRescheduleService.slotStart(job);
        if (start == null) { // a time typed by hand: the forecast of the day is still useful
            LocalDate day = PilotJobService.parseDate(job.getBookingDate());
            if (day == null) return JobWeather.none("UNAVAILABLE");
            start = day.atTime(12, 0);
        }
        boolean isNow = !start.isAfter(now);
        if (isNow) start = now;
        if (start.toLocalDate().isAfter(now.toLocalDate().plusDays(9))) return JobWeather.none("TOO_EARLY");
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GOOGLE_WEATHER_API_KEY is not set: pilots see no weather");
            return JobWeather.none("UNAVAILABLE");
        }

        String language = LANGUAGES.contains(lang) ? lang : "en";
        try {
            if (start.isBefore(now.plusHours(23))) {
                JsonNode hour = hour(forecast("hours", "hours=24&pageSize=24", job, language), start.atZone(IST).toInstant());
                if (hour != null) return view(isNow ? "NOW" : "HOUR", hour, number(hour.path("temperature").path("degrees")));
            } else {
                JsonNode day = day(forecast("days", "days=10&pageSize=10", job, language), start.toLocalDate());
                if (day != null) return view("DAY", day.path("daytimeForecast"), number(day.path("maxTemperature").path("degrees")));
            }
        } catch (RestClientResponseException e) {
            log.error("Google Weather answered {} for job {}: {}", e.getStatusCode().value(), job.getServiceEnrollmentId(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.warn("Weather for job {} failed: {}", job.getServiceEnrollmentId(), e.getClass().getSimpleName());
        }
        return JobWeather.none("UNAVAILABLE");
    }

    private JsonNode forecast(String kind, String range, ServiceEnrollment job, String language) throws Exception {
        // About 1 km: exact enough for weather, and Google does not get the customer's exact place
        String place = String.format(Locale.ENGLISH, "location.latitude=%.2f&location.longitude=%.2f", job.getSiteLat(), job.getSiteLng());
        String path = "/v1/forecast/" + kind + ":lookup?" + place + "&" + range + "&languageCode=" + language;
        Saved known = saved.get(path);
        if (known != null && fresh(known)) return known.forecast();

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Goog-Api-Key", apiKey);
        String body = http.exchange(java.net.URI.create(baseUrl + path), HttpMethod.GET, new HttpEntity<>(headers), String.class).getBody();
        JsonNode forecast = json.readTree(body == null ? "{}" : body);
        saved.put(path, new Saved(Instant.now(), forecast));
        return forecast;
    }

    private static boolean fresh(Saved s) {
        return s.at().isAfter(Instant.now().minus(KEEP));
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    void forgetOld() {
        saved.values().removeIf(s -> !fresh(s));
    }

    private static JsonNode hour(JsonNode forecast, Instant at) {
        for (JsonNode h : forecast.path("forecastHours")) {
            Instant from = Instant.parse(h.path("interval").path("startTime").asText());
            if (!at.isBefore(from) && at.isBefore(from.plusSeconds(3600))) return h;
        }
        return null;
    }

    private static JsonNode day(JsonNode forecast, LocalDate day) {
        for (JsonNode d : forecast.path("forecastDays")) {
            JsonNode date = d.path("displayDate");
            if (date.path("year").asInt() == day.getYear() && date.path("month").asInt() == day.getMonthValue()
                    && date.path("day").asInt() == day.getDayOfMonth()) return d;
        }
        return null;
    }

    private JobWeather view(String period, JsonNode part, Integer temperature) {
        Integer rain = number(part.path("precipitation").path("probability").path("percent"));
        Integer wind = number(part.path("wind").path("speed").path("value"));
        Integer gust = number(part.path("wind").path("gust").path("value"));
        Integer storm = number(part.path("thunderstormProbability"));
        List<String> warnings = new ArrayList<>();
        if (reaches(storm, warnStorm)) warnings.add("STORM");
        if (reaches(rain, warnRain)) warnings.add("RAIN");
        if (reaches(wind, warnWind) || reaches(gust, warnGust)) warnings.add("WIND");
        String condition = part.path("weatherCondition").path("description").path("text").asText(null);
        return new JobWeather("OK", period, condition, temperature, rain, wind, gust, warnings);
    }

    private static boolean reaches(Integer value, int limit) {
        return value != null && value >= limit;
    }

    private static Integer number(JsonNode n) {
        return n.isNumber() ? (int) Math.round(n.asDouble()) : null;
    }
}
