package com.vayurathaEcom.vayuecom.service.pilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayoutAccount;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

@Slf4j
@Component
public class RazorpayXClient {

    private static final String BASE = "https://api.razorpay.com/v1";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}")
    private String keyId;

    @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}")
    private String keySecret;

    @Value("${razorpayx.account-number:${RAZORPAYX_ACCOUNT_NUMBER:}}")
    private String accountNumber;

    @Value("${razorpayx.enabled:${RAZORPAYX_ENABLED:false}}")
    private boolean enabled;

    public boolean isEnabled() {
        return enabled && notBlank(keyId) && notBlank(keySecret) && notBlank(accountNumber);
    }

    public static class RejectedException extends RuntimeException {
        public RejectedException(String message) { super(message); }
    }

    public static class UnknownResultException extends RuntimeException {
        public UnknownResultException(String message) { super(message); }
    }

    public String createContact(Pilot p) {
        ObjectNode body = mapper.createObjectNode()
                .put("name", p.getFullName())
                .put("type", "vendor")
                .put("reference_id", "pilot-" + p.getId());
        if (notBlank(p.getMobile())) body.put("contact", p.getMobile());
        if (notBlank(p.getEmail())) body.put("email", p.getEmail());
        return requireId(post("/contacts", body, null));
    }

    public String createFundAccount(String contactId, PilotPayoutAccount a) {
        ObjectNode body = mapper.createObjectNode().put("contact_id", contactId);
        if (a.getMethod() == PilotPayoutAccount.Method.UPI) {
            body.put("account_type", "vpa");
            body.putObject("vpa").put("address", a.getUpiId());
        } else {
            body.put("account_type", "bank_account");
            body.putObject("bank_account")
                    .put("name", a.getAccountHolderName())
                    .put("ifsc", a.getIfsc())
                    .put("account_number", a.getAccountNumber());
        }
        return requireId(post("/fund_accounts", body, null));
    }

    public JsonNode createPayout(String fundAccountId, long amountPaise, PilotPayoutAccount.Method method,
                                 String referenceId, String idempotencyKey) {
        ObjectNode body = mapper.createObjectNode()
                .put("account_number", accountNumber)
                .put("fund_account_id", fundAccountId)
                .put("amount", amountPaise)
                .put("currency", "INR")
                .put("mode", method == PilotPayoutAccount.Method.UPI ? "UPI" : "IMPS")
                .put("purpose", "payout")
                .put("queue_if_low_balance", true)
                .put("reference_id", referenceId)
                .put("narration", "Vayuratha Partner Payout");
        return post("/payouts", body, idempotencyKey);
    }

    public JsonNode fetchPayout(String payoutId) {
        return send(HttpRequest.newBuilder(URI.create(BASE + "/payouts/" + payoutId)).GET(), null);
    }



    private JsonNode post(String path, ObjectNode body, String idempotencyKey) {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(BASE + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        return send(req, idempotencyKey);
    }

    private JsonNode send(HttpRequest.Builder req, String idempotencyKey) {
        if (!isEnabled()) throw new RejectedException("RazorpayX is not configured");
        String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
        req.header("Authorization", "Basic " + auth).timeout(Duration.ofSeconds(30));
        if (idempotencyKey != null) req.header("X-Payout-Idempotency", idempotencyKey);

        HttpRequest built = req.build();
        HttpResponse<String> res;
        try {
            res = http.send(built, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UnknownResultException("Could not reach Razorpay: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UnknownResultException("Interrupted while calling Razorpay");
        }

        int code = res.statusCode();
        JsonNode json;
        try {
            json = mapper.readTree(res.body() == null || res.body().isBlank() ? "{}" : res.body());
        } catch (IOException e) {
            json = mapper.createObjectNode();
        }
        if (code >= 200 && code < 300) return json;

        String message = json.path("error").path("description").asText("Razorpay error " + code);
        log.warn("RazorpayX {} -> {} {}", built.uri().getPath(), code, message);
        if (code >= 500 || code == 429) throw new UnknownResultException(message);
        throw new RejectedException(message);
    }

    private static String requireId(JsonNode json) {
        String id = json.path("id").asText(null);
        if (id == null || id.isBlank()) throw new UnknownResultException("Razorpay did not return an id");
        return id;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}