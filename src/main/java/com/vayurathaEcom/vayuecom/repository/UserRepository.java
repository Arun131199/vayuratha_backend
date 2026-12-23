package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User,Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByMobile(String mobile);
    boolean existsByEmail(String email);
    boolean existsByMobile(String mobile);
    boolean existsByEmailAndIdNot(String email, Long id);
    boolean existsByMobileAndIdNot(String mobile, Long id);

    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "update User u set u.pushToken = :token, u.pushSounds = :sounds where u.Id = :userId"
    )
    void updatePushToken(
            @org.springframework.data.repository.query.Param("userId") Long userId,
            @org.springframework.data.repository.query.Param("token") String token,
            @org.springframework.data.repository.query.Param("sounds") Boolean sounds
    );

    /** Does the phone with this token have the app version with the V-One sounds? */
    boolean existsByPushTokenAndPushSoundsTrue(String pushToken);

    /** Forgets a push token Expo says no longer reaches a phone (app removed or logged out). */
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "update User u set u.pushToken = null where u.pushToken = :token"
    )
    int clearPushToken(@org.springframework.data.repository.query.Param("token") String token);

    Optional<User> findByReferralCodeIgnoreCase(String referralCode);
    boolean existsByReferralCode(String referralCode);
    long countByReferredBy_Id(Long userId);
    List<User> findByReferredBy_Id(Long userId);
    Optional<User> findByEmailIgnoreCase(String email);

    @org.springframework.data.jpa.repository.Query("select u.Id from User u where u.pushToken = :token")
    java.util.List<Long> findIdsByPushToken(@org.springframework.data.repository.query.Param("token") String token);
}
