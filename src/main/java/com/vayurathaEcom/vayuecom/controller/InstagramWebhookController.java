package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.service.InstagramWebhookService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks/instagram")
public class InstagramWebhookController {

    private static final Logger log = LoggerFactory.getLogger(InstagramWebhookController.class);

    private final InstagramWebhookService service;

    public InstagramWebhookController(InstagramWebhookService service) {
        this.service = service;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verify(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {

        if (service.isVerifyRequestValid(mode, token) && challenge != null) {
            log.info("Instagram webhook verified");
            return ResponseEntity.ok(challenge);
        }
        log.error("Instagram webhook verification failed (mode={})", mode);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification failed");
    }

    @PostMapping(consumes = MediaType.ALL_VALUE)
    public ResponseEntity<String> receive(
            @RequestBody String rawBody,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature) {

        if (!service.isSignatureValid(rawBody, signature)) {
            log.error("Instagram webhook signature mismatch");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Invalid signature");
        }
        service.handleIncoming(rawBody, signature);
        return ResponseEntity.ok("EVENT_RECEIVED");
    }
}
