package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class ReferralCodeService {

    private final UserRepository userRepository;

    private final SecureRandom random = new SecureRandom();

    private static final String CHARACTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public String generateReferralCode() {

        String code;
        do {
            StringBuilder builder = new StringBuilder();

            for (int i = 0; i < 8; i++) {
                builder.append(
                        CHARACTERS.charAt(
                                random.nextInt(CHARACTERS.length())
                        )
                );
            }

            code = builder.toString();

        } while (userRepository.existsByReferralCode(code));

        return code;
    }
}
