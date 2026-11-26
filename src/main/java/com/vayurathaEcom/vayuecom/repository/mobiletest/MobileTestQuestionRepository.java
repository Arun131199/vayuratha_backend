package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MobileTestQuestionRepository extends JpaRepository<MobileTestQuestion, Long> {

    long countByTestId(Long testId);

    Page<MobileTestQuestion> findByTestId(Long testId, Pageable pageable);

    List<MobileTestQuestion> findAllByTestId(Long testId);

    @Modifying(clearAutomatically = true)
    @Query("delete from MobileTestQuestion q where q.test.id = :testId")
    void deleteAllByTestId(@Param("testId") Long testId);
}
