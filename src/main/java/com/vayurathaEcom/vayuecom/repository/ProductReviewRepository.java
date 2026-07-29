package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.ProductReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductReviewRepository extends JpaRepository<ProductReview,Long>, JpaSpecificationExecutor<ProductReview> {
    List<ProductReview> findByProductId(Long id);
    List<ProductReview> findByProductIdAndIsVisibleTrue(Long id);

    boolean existsByUserIdAndProductId(Long userId, Long productId);
    Optional<ProductReview> findByUserIdAndProductId(Long userId, Long productId);

    @Query("SELECT AVG(r.rating) FROM " +"ProductReview r WHERE " +"r.product.id = :productId " +"AND r.isVisible = true")
    Double getAverageRating(@Param("productId") Long productId);

    @Query("SELECT COUNT(r) FROM ProductReview r " +"WHERE r.product.id = :productId " +"AND r.isVisible = true")
    Integer getTotalReviews(@Param("productId") Long productId);

    List<ProductReview> findByUserId(Long userId);

}
