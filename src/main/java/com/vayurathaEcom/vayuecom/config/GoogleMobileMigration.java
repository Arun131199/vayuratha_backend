package com.vayurathaEcom.vayuecom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Google logins used to get "GOOGLE_<id>" as their mobile, because the column could not be empty.
 * Now it stays empty until the customer verifies a real number. Runs on every start; does nothing once it is done.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GoogleMobileMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("alter table ecom.users alter column mobile drop not null");
            int cleared = jdbc.update("update ecom.users set mobile = null, mobile_verified = false where mobile like 'GOOGLE\\_%'");
            if (cleared > 0) log.info("Removed the Google id from the mobile number of {} users", cleared);
        } catch (Exception e) {
            log.error("Could not clean up the mobile numbers of Google users", e);
        }
    }
}
