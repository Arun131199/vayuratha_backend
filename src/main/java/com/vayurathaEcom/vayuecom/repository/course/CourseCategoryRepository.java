package com.vayurathaEcom.vayuecom.repository.course;

import com.vayurathaEcom.vayuecom.enitity.course.CourseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseCategoryRepository extends JpaRepository<CourseCategory,Long> {
    boolean existsByNameIgnoreCase(String name);
    Optional<CourseCategory> findByNameIgnoreCase(String name);
    List<CourseCategory> findByActiveTrueOrderByDisplayOrderAscIdAsc();
}
