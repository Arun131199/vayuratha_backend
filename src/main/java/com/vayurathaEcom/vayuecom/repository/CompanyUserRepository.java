package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyUserRepository extends JpaRepository<CompanyUser, Long> {
    Optional<CompanyUser> findByEmail(String email);
    boolean existsByRoleId(Long roleId);

    @Query("""
            select c from CompanyUser c
            where c.active is null or c.active = true
            order by lower(c.name) asc
            """)
    List<CompanyUser> findAllActiveOrdered();
}
