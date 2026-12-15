package com.vayurathaEcom.vayuecom.specification;


import com.vayurathaEcom.vayuecom.DTO.request.ServiceSearchRequest;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ServiceSpecification {
    private ServiceSpecification(){}

    public static Specification<ServiceEntity> search(ServiceSearchRequest request){
        return (root, query, cb) ->{
            List<Predicate> predicates=new ArrayList<>();
            // archived (inactive) services are listed only via /archived
            predicates.add(cb.isTrue(root.<Boolean>get("active")));
            if(request.getSearch()!=null && !request.getSearch().isEmpty()){
                String pattern="%"+request.getSearch().trim().toLowerCase(Locale.ROOT)+"%";
                predicates.add(cb.or(
                        cb.like(cb.lower(
                                        root.get("serviceName")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get("aboutService")),
                                pattern),
                        cb.like(cb.lower(
                                        root.get("serviceId")),
                                pattern)
                ));
            }

            if(request.getServiceIds()!=null && !request.getServiceIds().isEmpty()){
                predicates.add(
                        root.get("serviceId")
                                .in(request.getServiceIds())
                );
            }

            if(request.getServiceName()!=null && !request.getServiceName().isBlank()){
                predicates.add(cb.like(
                        cb.lower(root.get("serviceName")),
                        "%" + request.getServiceName()
                                .trim()
                                .toLowerCase(Locale.ROOT)
                                + "%"
                ));
            }

            Path<LocalDateTime> createdAt =root.get("createdAt");

            if(request.getFromDate()!=null){
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                createdAt,
                                request.getFromDate()
                                        .atStartOfDay()
                        )
                );
            }

            if (request.getToDate() != null) {
                predicates.add(
                        cb.lessThanOrEqualTo(
                                createdAt,
                                request.getToDate()
                                        .atTime(23, 59, 59)
                        )
                );
            }

            return cb.and(predicates.toArray(
                    new Predicate[0]));
        };
    }

}
