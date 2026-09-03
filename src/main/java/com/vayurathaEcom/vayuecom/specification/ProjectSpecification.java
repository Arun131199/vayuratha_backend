    package com.vayurathaEcom.vayuecom.specification;

    import com.vayurathaEcom.vayuecom.DTO.request.ProjectSearchRequest;
    import com.vayurathaEcom.vayuecom.enitity.Project;
    import jakarta.persistence.criteria.Path;
    import jakarta.persistence.criteria.Predicate;
    import org.springframework.data.jpa.domain.Specification;

    import java.time.LocalDateTime;
    import java.util.ArrayList;
    import java.util.List;
    import java.util.Locale;

    public class ProjectSpecification {
        private ProjectSpecification() {}

        public static Specification<Project> search(ProjectSearchRequest request) {
            return (root, query, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                predicates.add(cb.equal(root.get("archived"), false));

                if (request.getSearch() != null && !request.getSearch().isBlank()) {
                    String pattern = "%" + request.getSearch().trim().toLowerCase(Locale.ROOT) + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("projectName")), pattern),
                            cb.like(cb.lower(root.get("location")), pattern),
                            cb.like(cb.lower(root.get("projectCode")), pattern),
                            cb.like(cb.lower(root.get("client").get("company")), pattern),
                            cb.like(cb.lower(root.get("client").get("contactPerson")), pattern)
                    ));
                }

                if (request.getStatus() != null) {
                    predicates.add(cb.equal(root.get("status"), request.getStatus()));
                }

                if (request.getCategory() != null) {
                    predicates.add(cb.equal(root.get("category"), request.getCategory()));
                }

                if (request.getProjectCodes() != null && !request.getProjectCodes().isEmpty()) {
                    predicates.add(root.get("projectCode").in(request.getProjectCodes()));
                }

                Path<LocalDateTime> createdAt = root.get("createdAt");

                if (request.getDateFrom() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(createdAt, request.getDateFrom().atStartOfDay()));
                }

                if (request.getDateTo() != null) {
                    predicates.add(cb.lessThanOrEqualTo(createdAt, request.getDateTo().atTime(23, 59, 59)));
                }

                return cb.and(predicates.toArray(new Predicate[0]));
            };
        }
    }