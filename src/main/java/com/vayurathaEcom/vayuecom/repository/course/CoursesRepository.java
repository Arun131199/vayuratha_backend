package com.vayurathaEcom.vayuecom.repository.course;

import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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
    List<CoursesEntity> findByComboFirstIdOrComboSecondId(Long first, Long second);
    long countByCourseImage(String url);
    List<CoursesEntity> findByCourseNameContainingIgnoreCaseOrCourseDescriptionContainingIgnoreCase(String name, String desc);
    List<CoursesEntity> findByCourseIdIn(List<String> courseIds);

    @Modifying
    @Query("UPDATE CoursesEntity c SET " +
            "c.enrolledCount = c.enrolledCount + 1 " +
            "WHERE c.id = :id")
    void incrementEnrolledCount(Long id);

    @Query("SELECT c FROM CoursesEntity c WHERE " +
            // older apps can't book a combo, and they use this search
            "c.comboFirstId IS NULL AND (" +
            "LOWER(c.courseName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(c.courseCategory) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<CoursesEntity> searchByNameOrCategory(@Param("query") String query);

    Optional<CoursesEntity> findByCourseNameIgnoreCase(String courseName);

    List<CoursesEntity> findByCategory_IdAndCourseStatusOrderByDisplayOrderAscIdAsc(Long categoryId, CourseStatus status);
    List<CoursesEntity> findByCourseCategoryIgnoreCaseAndCourseStatusOrderByDisplayOrderAscIdAsc(String courseCategory, CourseStatus status);
    long countByCategory_IdAndCourseStatus(Long categoryId, CourseStatus status);
}
