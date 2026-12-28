package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotKycStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotTrainingStatus;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDayOffRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobDeclineRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotNotificationService {

    private static final int DEFAULT_REACH_KM = 25;
    private static final int MAX_NEW_JOB_PUSHES = 200;

    private final ExpoPushService pushService;
    private final UserRepository userRepository;
    private final PilotRepository pilotRepository;
    private final PilotJobRepository jobRepository;
    private final PilotJobDeclineRepository declineRepository;
    private final PilotDayOffRepository dayOffRepository;


    public void customerPilotAssigned(ServiceEnrollment e) {
        toCustomer(e, "Pilot assigned 🚁",
                e.getAssignedPilotName() + " has picked your " + e.getServiceName() + " booking. You can track them in the app.");
    }

    /** The pilot gave the job back; the booking is still valid. */
    public void customerPilotCancelled(ServiceEnrollment e) {
        toCustomer(e, "Finding you another pilot", "Your pilot can't make it for your " + e.getServiceName()
                + " booking. Your booking is safe and we are looking for another pilot.");
    }

    /** Staff gave this booking to the pilot from the dashboard. */
    public void pilotJobAssigned(Pilot p, ServiceEnrollment e) {
        String area = PilotJobService.areaPreview(e.getAddress());
        toPilotJob(p, "New job for you: " + e.getServiceName(), (area == null ? "" : area + " • ") + e.getBookingDate() + " " + e.getSlotTime()
                + ". Our team assigned this job to you. Call support if you cannot go.", Map.of("type", "JOB_REMINDER", "jobId", e.getId()));
    }

    /** JOB_CANCELLED without a job id: the pilot app stops location sharing and opens the home page. */
    public void pilotJobMoved(Pilot p, ServiceEnrollment e) {
        toPilotJob(p, "Job given to another pilot", e.getServiceName() + " (" + e.getServiceEnrollmentId() + ") on " + e.getBookingDate()
                + " is no longer yours. You don't need to go.", Map.of("type", "JOB_CANCELLED"));
    }

    private void toPilotJob(Pilot p, String title, String body, Map<String, Object> data) {
        try {
            if (p.getPushToken() != null && !p.getPushToken().isBlank()) pushService.sendPushNotification(p.getPushToken(), title, body, data);
        } catch (Exception ex) {
            log.warn("Pilot push failed for pilot {}: {}", p.getId(), ex.getMessage());
        }
    }

    public void pilotJobReminder(ServiceEnrollment e, boolean soon) {
        pilotRepository.findById(e.getAssignedPilotId()).ifPresent(p -> {
            if (p.getPushToken() == null || p.getPushToken().isBlank()) return;
            String area = PilotJobService.areaPreview(e.getAddress());
            String what = e.getServiceName() + (area == null ? "" : " • " + area);
            pushService.sendPushNotification(p.getPushToken(),
                    soon ? "Your job is at " + e.getSlotTime() + " today ⏰" : "Job tomorrow at " + e.getSlotTime() + " 🚁",
                    what + (soon ? ". Start your trip in time." : ". Charge your batteries and check your drone tonight."),
                    Map.of("type", "JOB_REMINDER", "jobId", e.getId()));
        });
    }

    public void customerPilotArrived(ServiceEnrollment e) {
        toCustomer(e, "Your pilot has arrived 📍",
                e.getAssignedPilotName() + " has reached your location. Share your Start Job OTP to begin.");
    }

    public void customerJobStarted(ServiceEnrollment e) {
        toCustomer(e, "Service started", "Your " + e.getServiceName() + " service has started.");
    }

    public void customerJobCompleted(ServiceEnrollment e) {
        toCustomer(e, "Service completed ✅",
                "Your " + e.getServiceName() + " service is finished. Tap to rate " + e.getAssignedPilotName() + ".");
    }

    public void customerBookingCancelled(ServiceEnrollment e) {
        java.math.BigDecimal r = e.getRefundAmount();
        String refund = (r != null && r.signum() > 0)
                ? " Refund of ₹" + r.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString()
                  + " has been initiated to your original payment method (5–7 working days)."
                : "";
        toCustomer(e, "Booking cancelled", "Your " + e.getServiceName() + " booking " + e.getServiceEnrollmentId()
                + " has been cancelled." + refund);
    }

    public void customerRefundUpdate(ServiceEnrollment e, boolean processed) {
        String amt = e.getRefundAmount() == null ? "" : "₹" + e.getRefundAmount().setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " ";
        if (processed) {
            toCustomer(e, "Refund processed 💸", "Your refund " + amt + "for booking " + e.getServiceEnrollmentId()
                    + " has been processed. It will reflect in your account shortly.");
        } else {
            toCustomer(e, "Refund delayed", "We couldn't process your refund " + amt + "for booking "
                    + e.getServiceEnrollmentId() + " yet. Our team is on it and will retry automatically.");
        }
    }

    public void customerBookingRescheduled(ServiceEnrollment e) {
        toCustomer(e, "Booking date changed", "Your " + e.getServiceName() + " booking " + e.getServiceEnrollmentId()
                + " is now on " + e.getBookingDate() + ", " + e.getSlotTime() + ". We will tell you when a pilot accepts it.");
    }

    /** JOB_CANCELLED without a job id: the pilot app stops location sharing and opens the home page. */
    public void pilotJobRescheduled(Long pilotId, ServiceEnrollment e) {
        if (pilotId == null) return;
        pilotRepository.findById(pilotId).ifPresent(p -> {
            try {
                if (p.getPushToken() == null || p.getPushToken().isBlank()) return;
                pushService.sendPushNotification(p.getPushToken(), "Job date changed",
                        e.getServiceName() + " (" + e.getServiceEnrollmentId() + ") moved to " + e.getBookingDate() + ", "
                                + e.getSlotTime() + ". It is no longer yours. If the new time suits you, accept it again.",
                        Map.of("type", "JOB_CANCELLED"));
            } catch (Exception ex) {
                log.warn("Pilot reschedule push failed for booking {}: {}", e.getId(), ex.getMessage());
            }
        });
    }

    public void pilotJobCancelled(ServiceEnrollment e) {
        if (e.getAssignedPilotId() == null) return;
        pilotRepository.findById(e.getAssignedPilotId()).ifPresent(p -> {
            try {
                if (p.getPushToken() == null || p.getPushToken().isBlank()) return;
                pushService.sendPushNotification(p.getPushToken(), "Job cancelled ❌",
                        "Customer cancelled " + e.getServiceName() + " (" + e.getServiceEnrollmentId() + "). You don't need to go.",
                        Map.of("type", "JOB_CANCELLED", "jobId", e.getId()));
            } catch (Exception ex) {
                log.warn("Pilot cancel push failed for booking {}: {}", e.getId(), ex.getMessage());
            }
        });
    }

    private void toCustomer(ServiceEnrollment e, String title, String body) {
        try {
            if (e.getEmail() == null || e.getEmail().isBlank()) return;
            userRepository.findByEmail(e.getEmail().trim().toLowerCase())
                    .map(u -> u.getPushToken())
                    .filter(t -> t != null && !t.isBlank())
                    .ifPresent(token -> pushService.sendPushNotification(token, title, body,
                            Map.of("type", "BOOKING_UPDATE", "bookingId", e.getId(),
                                    "jobStatus", e.getPilotJobStatus() == null ? "" : e.getPilotJobStatus().name())));
        } catch (Exception ex) {
            log.warn("Customer push failed for booking {}: {}", e.getId(), ex.getMessage());
        }
    }

    public void pilotsNewJob(ServiceEnrollment e) {
        try {
            if (e.getServiceId() == null || !"PAID".equals(e.getPaymentStatus()) || e.getAssignedPilotId() != null) return;
            String area = PilotJobService.areaPreview(e.getAddress());
            String title = "New job: " + e.getServiceName();
            String body = (area == null ? "" : area + " • ")
                    + (e.getBookingDate() == null ? "" : e.getBookingDate() + " ")
                    + (e.getSlotTime() == null ? "" : e.getSlotTime())
                    + ". Tap to view and accept.";
            Set<Long> saidNo = declineRepository.findPilotIdsByEnrollmentId(e.getId());
            Set<Long> busy = PilotJobService.pilotsBusyAt(e, jobRepository.findByPilotJobStatusIn(PilotJobService.ACTIVE));
            Set<Long> onLeave = dayOffRepository.findPilotIdsByDay(PilotJobService.parseDate(e.getBookingDate()));
            int sent = 0;
            for (Pilot p : pilotRepository.findAllWithSpecialitiesByStatus(PilotStatus.APPROVED)) {
                if (sent >= MAX_NEW_JOB_PUSHES) break;
                if (p.getPushToken() == null || p.getPushToken().isBlank()) continue;
                if (p.getSpecialities().stream().noneMatch(s -> Objects.equals(s.getId(), e.getServiceId()))) continue;
                if (!withinReach(e, p) || saidNo.contains(p.getId()) || busy.contains(p.getId())) continue;
                if (onLeave.contains(p.getId()) || !PilotAvailabilityService.inHours(p, e)) continue;
                pushService.sendPushNotification(p.getPushToken(), title, body.trim(),
                        Map.of("type", "NEW_JOB", "jobId", e.getId()));
                sent++;
            }
            log.info("New job {} pushed to {} pilots", e.getServiceEnrollmentId(), sent);
        } catch (Exception ex) {
            log.warn("New job push failed for booking {}: {}", e.getId(), ex.getMessage());
        }
    }

    private static boolean withinReach(ServiceEnrollment e, Pilot p) {
        if (e.getSiteLat() == null || e.getSiteLng() == null || p.getLat() == null || p.getLng() == null) return true;
        int reach = p.getServiceRadiusKm() == null ? DEFAULT_REACH_KM : p.getServiceRadiusKm();
        return PilotService.distanceKm(p.getLat(), p.getLng(), e.getSiteLat(), e.getSiteLng()) <= reach;
    }

    public void pilotKyc(Pilot p, PilotKycStatus status, String note) {
        if (status == PilotKycStatus.VERIFIED) {
            toPilot(p, "Documents verified ✅", "Your documents are verified. Book your training slot to continue.", "KYC");
        } else if (status == PilotKycStatus.REJECTED) {
            toPilot(p, "Documents need attention", reason("Please re-upload your documents.", note), "KYC");
        }
    }

    public void pilotTraining(Pilot p, PilotTrainingStatus result) {
        if (result == PilotTrainingStatus.COMPLETED) {
            toPilot(p, "Training completed 🎓", "You passed the training. Your profile is now with our team for final approval.", "TRAINING");
        } else if (result == PilotTrainingStatus.FAILED) {
            toPilot(p, "Training not cleared", "You can book another training batch from the app.", "TRAINING");
        }
    }

    public void pilotStatus(Pilot p, PilotStatus status, String note) {
        switch (status) {
            case APPROVED -> toPilot(p, "You're approved! 🎉", "Welcome to Vayuratha Partner. Go online to start receiving jobs.", "STATUS");
            case REJECTED -> toPilot(p, "Profile not approved", reason("Open the app to see details.", note), "STATUS");
            case SUSPENDED -> toPilot(p, "Account suspended", reason("Contact Vayuratha support.", note), "STATUS");
            default -> { }
        }
    }

    public void pilotUin(Pilot p, DroneUinStatus status, String note) {
        if (status == DroneUinStatus.VERIFIED) {
            toPilot(p, "Drone UIN verified ✅", "Your drone UIN " + p.getDroneUin() + " is verified.", "UIN");
        } else if (status == DroneUinStatus.REJECTED) {
            toPilot(p, "Drone UIN rejected", reason("Update your UIN in Profile.", note), "UIN");
        }
    }

    private void toPilot(Pilot p, String title, String body, String type) {
        try {
            if (p.getPushToken() == null || p.getPushToken().isBlank()) return;
            pushService.sendPushNotification(p.getPushToken(), title, body, Map.of("type", type));
        } catch (Exception ex) {
            log.warn("Pilot push failed for pilot {}: {}", p.getId(), ex.getMessage());
        }
    }

    private static String reason(String fallback, String note) {
        return note == null || note.isBlank() ? fallback : "Reason: " + note.trim();
    }
}
