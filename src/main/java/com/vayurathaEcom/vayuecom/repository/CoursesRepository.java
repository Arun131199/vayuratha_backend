package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;


@Repository
public interface CoursesRepository extends JpaRepository<CoursesEntity,Long>, JpaSpecificationExecutor<CoursesEntity> {
    Optional<CoursesEntity> findByCourseId(String courseId);
    boolean existsByCourseName(String name);
    boolean existsByCourseCode(String code);
    List<CoursesEntity> findByCourseStatus(CourseStatus status);

    boolean existsByCourseId(String courseId);

    List<CoursesEntity> findByCourseIdIn(
            List<String> courseIds);

    @Modifying
    @Query("UPDATE CoursesEntity c SET " +
            "c.enrolledCount = c.enrolledCount + 1 " +
            "WHERE c.id = :id")
    void incrementEnrolledCount(Long id);
}
