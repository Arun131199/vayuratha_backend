package com.vayurathaEcom.vayuecom.specification;

import com.vayurathaEcom.vayuecom.DTO.request
        .ServiceEnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain
        .Specification;

import java.time.LocalDateTime;
import java.util.*;

public class ServiceEnrollmentSpecification {
    private ServiceEnrollmentSpecification() {}

    public static Specification<ServiceEnrollment>
    search(ServiceEnrollmentSearchRequest
                   request) {

        return (root, query, cb) -> {
            List<Predicate> predicates =
                    new ArrayList<>();

            if (request.getOwnerEmail() != null) {
                predicates.add(cb.equal(cb.lower(root.get("email")), request.getOwnerEmail().trim().toLowerCase()));
            }

            // ── Global Search ──
            if (request.getSearch() != null &&
                    !request.getSearch().isBlank()) {

                String pattern = "%" +
                        request.getSearch()
                                .trim().toLowerCase() + "%";

                predicates.add(cb.or(
                        cb.like(cb.lower(
                                        root.get("fullName")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get("email")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get("mobileNumber")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get("serviceName")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get(
                                                "serviceEnrollmentId")),
                                pattern)
                ));
            }

            if (request.getEnrollmentIds() != null &&
                    !request.getEnrollmentIds().isEmpty()) {
                predicates.add(
                        root.get("serviceEnrollmentId")
                                .in(request.getEnrollmentIds())
                );
            }

            if (request.getStatuses() != null &&
                    !request.getStatuses().isEmpty()) {
                predicates.add(
                        root.get("status")
                                .in(request.getStatuses())
                );
            }

            if (request.getServiceName() != null &&
                    !request.getServiceName().isBlank()) {
                predicates.add(cb.like(
                        cb.lower(
                                root.get("serviceName")),
                        "%" + request.getServiceName()
                                .trim().toLowerCase() + "%"
                ));
            }


            Path<LocalDateTime> createdAt =
                    root.get("createdAt");

            if (request.getFromDate() != null) {
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                createdAt,
                                request.getFromDate()
                                        .atStartOfDay()));
            }

            if (request.getToDate() != null) {
                predicates.add(
                        cb.lessThanOrEqualTo(
                                createdAt,
                                request.getToDate()
                                        .atTime(23, 59, 59)));
            }

            return cb.and(predicates.toArray(
                    new Predicate[0]));
        };
    }
}
