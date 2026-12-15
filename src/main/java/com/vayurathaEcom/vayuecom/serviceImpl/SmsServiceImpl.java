package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.service.SmsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Service
public class SmsServiceImpl implements SmsService {

    @Value("${twofactor.api-key}")
    private String apiKey;

    @Value("${twofactor.template-name}")
    private String templateName;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public void sendOtp(String mobile, String otp) {
        String toNumber = mobile.startsWith("+91") ? mobile.substring(3) : mobile;

        String url = String.format(
                "https://2factor.in/API/V1/%s/SMS/+91%s/%s/%s",
                apiKey, toNumber, otp, templateName
        );

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if (response == null || !"Success".equals(response.get("Status"))) {
                log.error("2Factor OTP send failed for {}: {}", toNumber, response);
                throw new RuntimeException("Failed to send SMS OTP");
            }

            log.info("SMS sent to {} via 2Factor | SessionId: {}", toNumber, response.get("Details"));
        } catch (Exception e) {
            // the exception text contains the request URL (API key + OTP): log only its type
            log.error("Failed to send SMS OTP to {}: {}", toNumber, e.getClass().getSimpleName());
            throw new RuntimeException("Failed to send SMS OTP");
        }
    }
}