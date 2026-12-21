package com.vayurathaEcom.vayuecom.service.rpto;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the place behind a Google Maps link, so staff never have to type coordinates. */
@Slf4j
@Service
public class MapLinkService {

    public record MapPlace(double latitude, double longitude) {}

    private static final String NUM = "(-?\\d{1,3}(?:\\.\\d+)?)";
    private static final Pattern PIN = Pattern.compile("!3d" + NUM + "!4d" + NUM);
    private static final Pattern PLAIN = Pattern.compile("^\\s*(?:loc:)?" + NUM + "\\s*,\\s*\\+?" + NUM + "\\s*$");
    private static final Pattern QUERY = Pattern.compile("[?&](?:q|query|destination|ll)=([^&#]+)");
    private static final Pattern PATH = Pattern.compile("/maps/(?:place|search)/([^/?#]+)");
    private static final Pattern VIEW = Pattern.compile("@" + NUM + "," + NUM);
    // The map preview page starts with [[[height,longitude,latitude]
    private static final Pattern EMBED = Pattern.compile("\\[\\[\\[([\\d.]+)," + NUM + "," + NUM + "]");
    private static final double WHOLE_WORLD = 1_000_000;
    private static final int MAX_REDIRECTS = 6;
    private static final int MAX_PAGE = 300_000;

    // Redirects are followed by hand, so every hop is checked to be Google Maps
    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build();

    public MapPlace resolve(String link) {
        URI uri = googleMaps(link);
        try {
            for (int i = 0; i <= MAX_REDIRECTS; i++) {
                MapPlace place = fromUrl(uri.toString());
                if (place != null) return place;
                if (!isShort(uri)) break;
                HttpResponse<InputStream> res = get(uri);
                res.body().close();
                String next = res.headers().firstValue("location").orElse(null);
                if (next == null) break;
                uri = googleMaps(uri.resolve(next).toString());
            }
            // Links shared from a phone often carry only the name and address of the place
            String name = placeName(uri.toString());
            MapPlace place = name == null ? null : search(name);
            if (place != null) return place;
        } catch (IOException e) {
            log.warn("Could not read a map link: {}", e.getMessage());
            throw fail(HttpStatus.BAD_GATEWAY, "Google Maps is not answering now. Please try again");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw fail(HttpStatus.BAD_GATEWAY, "Google Maps is not answering now. Please try again");
        }
        throw fail(HttpStatus.BAD_REQUEST, "Could not find the place in this link. In Google Maps, open the place, tap Share and copy that link");
    }

    /** The link when it is a Google Maps one, else a clear message. Nothing else may be opened or saved. */
    public static URI googleMaps(String link) {
        try {
            URI uri = URI.create(link == null ? "" : link.trim().replace(" ", "%20").replace("|", "%7C"));
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath();
            boolean google = host.equals("maps.app.goo.gl")
                    || host.equals("goo.gl") && path.startsWith("/maps")
                    || host.matches("maps\\.google\\.(com|co\\.in)")
                    || host.matches("(www\\.)?google\\.(com|co\\.in)") && path.startsWith("/maps");
            if (google && uri.getUserInfo() == null && uri.getPort() == -1 && scheme.matches("https?")) {
                return scheme.equals("https") ? uri : URI.create("https" + uri.toString().substring(4));
            }
        } catch (IllegalArgumentException ignored) {
            // not a link at all
        }
        throw fail(HttpStatus.BAD_REQUEST, "Please paste a Google Maps link");
    }

    private static boolean isShort(URI uri) {
        return uri.getHost().toLowerCase(Locale.ROOT).endsWith("goo.gl");
    }

    /** Location written in the link itself: the pin first, the middle of the map last. */
    static MapPlace fromUrl(String url) {
        String text = url.replace("%21", "!").replace("%40", "@").replace("%2C", ",").replace("%2c", ",");
        Matcher m = PIN.matcher(text);
        if (m.find()) return checked(m.group(1), m.group(2));
        String name = placeName(url);
        if (name != null) {
            m = PLAIN.matcher(name);
            if (m.matches()) return checked(m.group(1), m.group(2));
        }
        m = VIEW.matcher(text);
        return m.find() ? checked(m.group(1), m.group(2)) : null;
    }

    private static String placeName(String url) {
        for (Pattern p : new Pattern[]{PATH, QUERY}) {
            Matcher m = p.matcher(url);
            if (m.find()) {
                String name = URLDecoder.decode(m.group(1), StandardCharsets.UTF_8).trim();
                if (!name.isEmpty()) return name;
            }
        }
        return null;
    }

    private MapPlace search(String name) throws IOException, InterruptedException {
        URI uri = URI.create("https://www.google.com/maps?output=embed&q=" + URLEncoder.encode(name, StandardCharsets.UTF_8));
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            HttpResponse<InputStream> res = get(uri);
            try (InputStream body = res.body()) {
                String next = res.headers().firstValue("location").orElse(null);
                if (res.statusCode() / 100 == 3 && next != null) {
                    uri = googleMaps(uri.resolve(next).toString());
                    continue;
                }
                Matcher m = EMBED.matcher(new String(body.readNBytes(MAX_PAGE), StandardCharsets.UTF_8));
                // A view of the whole world means Google did not find it
                return m.find() && Double.parseDouble(m.group(1)) < WHOLE_WORLD ? checked(m.group(3), m.group(2)) : null;
            }
        }
        return null;
    }

    /** Protected so a test can stand in for Google. */
    protected HttpResponse<InputStream> get(URI uri) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8)).header("User-Agent", "Mozilla/5.0")
                .GET().build(), HttpResponse.BodyHandlers.ofInputStream());
    }

    private static MapPlace checked(String lat, String lng) {
        double a = Double.parseDouble(lat);
        double b = Double.parseDouble(lng);
        if (Math.abs(a) > 90 || Math.abs(b) > 180) {
            throw fail(HttpStatus.BAD_REQUEST, "Could not find the place in this link");
        }
        return new MapPlace(a, b);
    }

    private static ResponseStatusException fail(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
