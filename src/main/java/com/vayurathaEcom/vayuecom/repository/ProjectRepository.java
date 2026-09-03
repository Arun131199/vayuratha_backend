package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.Project;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long>, JpaSpecificationExecutor<Project> {

    boolean existsByProjectCode(String projectCode);

    Optional<Project> findByProjectCode(String projectCode);

    long countByStatusAndArchivedFalse(ProjectStatus status);

    long countByArchivedFalse();

    @Query("select coalesce(sum(p.budget), 0) from Project p where p.status = :status and p.archived = false")
    BigDecimal sumBudgetByStatus(ProjectStatus status);

    List<Project> findByProjectCodeIn(List<String> projectCodes);

    List<Project> findByArchivedTrue();

    List<Project> findByArchivedFalseOrderByCreatedAtDesc();
}