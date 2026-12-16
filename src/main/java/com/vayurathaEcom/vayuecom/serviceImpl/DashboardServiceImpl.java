package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.DashboardResponse;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.AppointmentStatus;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.repository.course.CourseEnrollmentRepository;
import com.vayurathaEcom.vayuecom.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final ServiceEnrollmentRepository serviceEnrollmentRepo;
    private final AppointmentRepository appointmentRepo;
    private final CourseEnrollmentRepository courseEnrollmentRepo;
    private final StudentRepository studentRepo;
    private final RpcRepository rpcRepo;
    private final UserRepository userRepo;

    @Override
    public ApiResponseDto<?> getDashboardOverview() {

        long activeServiceBookings = serviceEnrollmentRepo.countByStatusNotIn(
                List.of(EnrollmentStatus.COMPLETED, EnrollmentStatus.DROPPED, EnrollmentStatus.REJECTED, EnrollmentStatus.CANCELLED));
        long activeAppointments = appointmentRepo.countByStatusNotIn(
                List.of(AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED));
        long activeBookings = activeServiceBookings + activeAppointments;

        long totalUsers = userRepo.count();
        long coursesEnrolledTotal = courseEnrollmentRepo.count();
        long studentsTrainedTotal = studentRepo.countByProgressPercent(100);

        LocalDateTime sixMonthsAgo = LocalDateTime.now().minusMonths(6);

        List<DashboardResponse.MonthlyCount> coursesEnrolledMonthly = new ArrayList<>();
        for (Object[] row : courseEnrollmentRepo.countMonthlyEnrollments(sixMonthsAgo)) {
            coursesEnrolledMonthly.add(DashboardResponse.MonthlyCount.builder()
                    .month((String) row[0])
                    .count(((Number) row[1]).longValue())
                    .build());
        }

        List<DashboardResponse.MonthlyCount> studentsTrainedMonthly = new ArrayList<>();
        for (Object[] row : studentRepo.countMonthlyCompletions(sixMonthsAgo)) {
            studentsTrainedMonthly.add(DashboardResponse.MonthlyCount.builder()
                    .month((String) row[0])
                    .count(((Number) row[1]).longValue())
                    .build());
        }

        Map<String, Long> bookingStatusBreakdown = new LinkedHashMap<>();
        for (Object[] row : serviceEnrollmentRepo.countGroupByStatus()) {
            bookingStatusBreakdown.put((String) row[0], ((Number) row[1]).longValue());
        }

        List<Object> recentBookings = new ArrayList<>();
        for (ServiceEnrollment e : serviceEnrollmentRepo.findTop10ByOrderByCreatedAtDesc()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", e.getId());
            item.put("bookingId", e.getServiceEnrollmentId());
            item.put("name", e.getFullName());
            item.put("service", e.getServiceName());
            item.put("status", e.getStatus());
            item.put("createdAt", e.getCreatedAt());
            recentBookings.add(item);
        }

        List<Object> recentEnquiries = new ArrayList<>();
        for (RpcEnroll r : rpcRepo.findTop10ByOrderByCreatedAtDesc()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.getId());
            item.put("enquiryId", r.getEnrollmentId());
            item.put("name", r.getUsername());
            item.put("email", r.getEmail());
            item.put("status", r.getStatus());
            item.put("createdAt", r.getCreatedAt());
            recentEnquiries.add(item);
        }

        DashboardResponse response = DashboardResponse.builder()
                .activeBookings(activeBookings)
                .totalUsers(totalUsers)
                .coursesEnrolledTotal(coursesEnrolledTotal)
                .studentsTrainedTotal(studentsTrainedTotal)
                .coursesEnrolledMonthly(coursesEnrolledMonthly)
                .studentsTrainedMonthly(studentsTrainedMonthly)
                .bookingStatusBreakdown(bookingStatusBreakdown)
                .recentBookings(recentBookings)
                .recentEnquiries(recentEnquiries)
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Dashboard data fetched successfully")
                .data(response)
                .build();
    }
}