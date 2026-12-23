package com.vayurathaEcom.vayuecom.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public page for the Play Console "Delete account URL" of both apps. */
@RestController
public class AccountDeletionPageController {

    @GetMapping("/delete-account")
    public ResponseEntity<ClassPathResource> page() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .body(new ClassPathResource("pages/delete-account.html"));
    }
}
