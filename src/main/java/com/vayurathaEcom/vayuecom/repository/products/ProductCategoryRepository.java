package com.vayurathaEcom.vayuecom.repository.products;

import com.vayurathaEcom.vayuecom.enitity.products.ProductCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductCategoryRepository extends JpaRepository<ProductCategoryEntity,Long> {
    Optional<ProductCategoryEntity> findByCode(String code);
    boolean existsByCode(String code);
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
    List<ProductCategoryEntity> findAllByOrderByDisplayOrderAscNameAsc();
    List<ProductCategoryEntity> findByActiveTrueOrderByDisplayOrderAscNameAsc();
}
