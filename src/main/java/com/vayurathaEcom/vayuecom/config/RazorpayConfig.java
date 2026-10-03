package com.vayurathaEcom.vayuecom.config;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RazorpayConfig {

    @Bean
    public RazorpayClient razorpayClient(
            @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}") String keyId,
            @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}") String keySecret
    ) throws RazorpayException {
        return new RazorpayClient(keyId, keySecret);
    }
}
