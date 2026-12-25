package com.vayurathaEcom.vayuecom.security.integrity;

import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Asks Google what a Play Integrity token says. Only Google can open the token. */
@Slf4j
@Component
public class PlayIntegrityDecoder {

    /** Google refused the token itself: it is not a real one. */
    public static class InvalidTokenException extends Exception {
        public InvalidTokenException(String message) {
            super(message);
        }
    }

    private static final String SCOPE = "https://www.googleapis.com/auth/playintegrity";

    private final Resource credentialsFile;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private volatile GoogleCredentials credentials;

    public PlayIntegrityDecoder(
            @Value("${play.integrity.credentials-location:}") Resource credentialsFile,
            ObjectMapper json) {
        this.credentialsFile = credentialsFile;
        this.json = json;
    }

    /** The "tokenPayloadExternal" part of Google's answer. IOException: Google could not be asked. */
    public JsonNode decode(String packageName, String token) throws IOException, InvalidTokenException {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("https://playintegrity.googleapis.com/v1/" + packageName + ":decodeIntegrityToken"))
                .timeout(Duration.ofSeconds(6))
                .header("Authorization", "Bearer " + accessToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("integrity_token", token))))
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
        if (response.statusCode() == 400) throw new InvalidTokenException("Google could not read the token");
        if (response.statusCode() != 200) throw new IOException("Play Integrity answered " + response.statusCode());
        return json.readTree(response.body()).path("tokenPayloadExternal");
    }

    private String accessToken() throws IOException {
        GoogleCredentials c = credentials;
        if (c == null) {
            if (credentialsFile == null || !credentialsFile.exists()) throw new IOException("no Google credentials file");
            try (InputStream in = credentialsFile.getInputStream()) {
                c = GoogleCredentials.fromStream(in).createScoped(List.of(SCOPE));
            }
            credentials = c;
        }
        c.refreshIfExpired();
        return c.getAccessToken().getTokenValue();
    }
}
