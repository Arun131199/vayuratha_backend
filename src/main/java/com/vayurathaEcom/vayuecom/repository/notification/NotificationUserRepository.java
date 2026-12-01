package com.vayurathaEcom.vayuecom.repository.notification;

import com.vayurathaEcom.vayuecom.enitity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface NotificationUserRepository extends JpaRepository<User, Long> {
    @Query("select u from User u where u.Id in :ids and (u.active is null or u.active = true)")
    List<User> findActiveByIds(@Param("ids") Collection<Long> ids);

    @Query("""
            select u from User u
            where (u.mobile in :mobiles or lower(u.email) in :emails)
              and (u.active is null or u.active = true)
            """)
    List<User> findActiveByContacts(@Param("mobiles") Collection<String> mobiles,
                                    @Param("emails") Collection<String> emails);

    @Query("""
            select u from User u
            where u.pushToken is not null
              and trim(u.pushToken) <> ''
              and (u.active is null or u.active = true)
            """)
    List<User> findAllActiveWithPushToken();
}
