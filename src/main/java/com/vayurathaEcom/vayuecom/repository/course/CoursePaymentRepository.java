package com.vayurathaEcom.vayuecom.repository.course;

import com.vayurathaEcom.vayuecom.enitity.course.CoursePayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CoursePaymentRepository extends JpaRepository<CoursePayment, Long> {
    Optional<CoursePayment> findByRazorpayOrderId(String razorpayOrderId);
}
