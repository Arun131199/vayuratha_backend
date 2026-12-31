package com.vayurathaEcom.vayuecom.service.course;

import com.vayurathaEcom.vayuecom.DTO.request.CourseBatchRequests;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

public interface CourseBatchService {
    ApiResponseDto<?> getBatches(Long courseId);
    ApiResponseDto<?> getBatchDetail(Long id);
    ApiResponseDto<?> generateBatches(CourseBatchRequests.GenerateBatches request);
    ApiResponseDto<?> createBatch(CourseBatchRequests.CreateBatch request);
    ApiResponseDto<?> updateSeats(Long id, CourseBatchRequests.UpdateSeats request);
    ApiResponseDto<?> deleteBatch(Long id);
    ApiResponseDto<?> getUnassignedStudents(Long courseId);
    ApiResponseDto<?> searchAssignableStudents(Long courseId, String query);
    ApiResponseDto<?> assignStudent(Long batchId, CourseBatchRequests.AssignStudent request);
    ApiResponseDto<?> removeStudent(Long batchId, CourseBatchRequests.AssignStudent request);
    ApiResponseDto<?> getAvailableSlots(Long courseId);
    ApiResponseDto<?> reserveSlot(String enrollmentId, Long slotId);
    ApiResponseDto<?> verifyPayment(CourseBatchRequests.VerifyPayment request);
    List<Long> findExpiredHoldIds();
    boolean releaseExpiredHold(Long enrollmentDbId);

    @Transactional
    ApiResponseDto<?> createPaymentOrder(String enrollmentId);

    ApiResponseDto<?> createPaymentOrder(String enrollmentId, String option, String couponCode, Long addOnSlotId, Long comboId);

    /** Staff got the rest of the fee in cash or by transfer. */
    ApiResponseDto<?> balanceReceived(Long enrollmentDbId);

    /** The initial amount staff set on this RPC course, or null. */
    BigDecimal rpcInitialAmount(Long courseId);

    /** Courses with open batches that the customer does not have yet. courseId: the course being booked, if it is one. */
    ApiResponseDto<?> getAddOns(Long courseId);

    /** Holds a seat of the add-on course and gives back the seat of an add-on picked earlier. Null when no slot is given.
     *  comboId: the booked course and this one are sold together for the combo price. */
    CourseAddOn holdAddOn(String bookingId, Long bookedCourseId, BigDecimal bookedPrice, Long slotId, Long comboId, String name, String email, String mobile);

    /** The order is paid: the add-on course is the customer's now. amount: paid now, fee: the whole fee. Returns the enrollment, or null when there is none. */
    CourseEnrollment confirmAddOn(String enrollmentId, BigDecimal amount, BigDecimal fee, String orderId, String paymentId, String signature);
}