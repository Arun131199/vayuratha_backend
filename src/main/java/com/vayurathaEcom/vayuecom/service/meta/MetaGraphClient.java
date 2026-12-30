package com.vayurathaEcom.vayuecom.service.meta;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/** Reads from Meta's Graph API. The token goes in a header, so it never shows up in an address or a log. */
@Slf4j
@Component
class MetaGraphClient {

    @Value("${meta.graph.base-url:https://graph.facebook.com/v26.0}")
    private String baseUrl;

    private final ObjectMapper json = new ObjectMapper();
    private final RestTemplate http;

    MetaGraphClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(20000);
        http = new RestTemplate(factory);
    }

    JsonNode get(String path, Map<String, String> params, String token) {
        UriComponentsBuilder url = UriComponentsBuilder.fromUriString(baseUrl + "/" + path);
        params.forEach((k, v) -> url.queryParam(k, "{" + k + "}"));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        try {
            return json.readTree(http.exchange(url.encode().buildAndExpand(params).toUri(), HttpMethod.GET, new HttpEntity<>(headers), String.class).getBody());
        } catch (RestClientResponseException e) {
            throw explain(path, e);
        } catch (Exception e) {
            log.warn("Facebook could not be reached for {}: {}", path, e.getClass().getSimpleName());
            throw new MetaException("Facebook could not be reached. It will try again soon");
        }
    }

    private MetaException explain(String path, RestClientResponseException e) {
        JsonNode error;
        try {
            error = json.readTree(e.getResponseBodyAsString()).path("error");
        } catch (Exception ignored) {
            error = json.createObjectNode();
        }
        int code = error.path("code").asInt();
        String said = error.path("message").asText("");
        log.warn("Facebook answered {} for {}: code {} {}", e.getStatusCode().value(), path, code, said);
        if (code == 190) return new MetaException("The access token is wrong or has expired. Please enter a new one");
        if (code == 4 || code == 17 || code == 32 || code == 613 || code >= 80000 && code < 80100)
            return new MetaException("Facebook's limit is reached for now. It will try again soon");
        if (code == 10 || code >= 200 && code < 300) return new MetaException("The token has no permission for this. Facebook says: " + cut(said));
        return new MetaException(said.isBlank() ? "Facebook did not answer correctly. It will try again soon" : "Facebook says: " + cut(said), code == 100);
    }

    private static String cut(String s) {
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
