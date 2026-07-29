package com.vayurathaEcom.vayuecom.specification;


import com.vayurathaEcom.vayuecom.DTO.request.EnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RpcSpecification {
    private RpcSpecification() {
    }

    public static Specification<RpcEnroll> search(EnrollmentSearchRequest request){
        return (root,query,cb)->{
            List<Predicate> predicates = new ArrayList<>();

            addGlobalSearch(predicates, root, cb, request.getSearch());

            addEqualPredicate(predicates, root, cb, RpcFields.GENDER, request.getGender());

            addEqualPredicate(predicates, root, cb, RpcFields.CITY, request.getCity());

            addEqualPredicate(predicates, root, cb, RpcFields.STATE, request.getState());

            addEqualPredicate(predicates, root, cb, RpcFields.COUNTRY, request.getCountry());

            addInPredicate(predicates, root, RpcFields.STATUS, request.getStatuses());

            addMinPredicate(predicates, root, cb, RpcFields.AGE, request.getMinAge());

            addMaxPredicate(predicates, root, cb, RpcFields.AGE, request.getMaxAge());

            addInPredicate(predicates, root,
                    RpcFields.ENROLLMENT_ID, request.getEnrollmentId());

            addDateRangePredicate(
                    predicates,
                    root,
                    cb,
                    request.getFromDate(),
                    request.getToDate()
            );
            return cb.and(predicates.toArray(new Predicate[0]));
        };

    }
    private static void addGlobalSearch(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            CriteriaBuilder cb,
            String keyword
    ) {

        if (keyword == null || keyword.isBlank()) {
            return;
        }

        String search = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        predicates.add(
                cb.or(
                        cb.like(cb.lower(root.get(RpcFields.USERNAME)), search),
                        cb.like(cb.lower(root.get(RpcFields.EMAIL)), search),
                        cb.like(cb.lower(root.get(RpcFields.MOBILE)), search),
                        cb.like(cb.lower(root.get(RpcFields.ENROLLMENT_ID)), search)
                )
        );
    }

    private static void addEqualPredicate(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            CriteriaBuilder cb,
            String field,
            String value

    ) {

        if (value == null || value.isBlank()) {
            return;
        }

        predicates.add(
                cb.equal(
                        cb.lower(root.get(field)),
                        value.trim().toLowerCase(Locale.ROOT)
                )
        );
    }

    private static <T> void addInPredicate(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            String field,
            List<T> values
    ) {

        if (values == null || values.isEmpty()) {
            return;
        }

        predicates.add(root.get(field).in(values));
    }

    private static <T extends Comparable<? super T>> void addMinPredicate(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            CriteriaBuilder cb,
            String field,
            T value
    ) {

        if (value == null) {
            return;
        }

        predicates.add(
                cb.greaterThanOrEqualTo(root.get(field), value)
        );
    }
    private static <T extends Comparable<? super T>> void addMaxPredicate(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            CriteriaBuilder cb,
            String field,
            T value
    ) {

        if (value == null) {
            return;
        }

        predicates.add(
                cb.lessThanOrEqualTo(root.get(field), value)
        );
    }

    private static void addDateRangePredicate(
            List<Predicate> predicates,
            Root<RpcEnroll> root,
            CriteriaBuilder cb,
            java.time.LocalDate fromDate,
            java.time.LocalDate toDate
    ) {

        Path<LocalDateTime> createdAt = root.get(RpcFields.CREATED_AT);

        if (fromDate != null) {

            predicates.add(
                    cb.greaterThanOrEqualTo(
                            createdAt,
                            fromDate.atStartOfDay()
                    )
            );

        }

        if (toDate != null) {

            predicates.add(
                    cb.lessThanOrEqualTo(
                            createdAt,
                            toDate.atTime(23, 59, 59)
                    )
            );

        }

    }


}
