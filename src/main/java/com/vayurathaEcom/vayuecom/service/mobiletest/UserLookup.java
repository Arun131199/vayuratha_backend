package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class UserLookup {

    public record UserInfo(String name, String profile, String email, String mobile) {
    }

    private final UserRepository userRepository;

    public Map<Long, UserInfo> findAll(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(
                        User::getId,
                        u -> new UserInfo(u.getName(), u.getProfileImage(), u.getEmail(), u.getMobile()),
                        (a, b) -> a));
    }
}