package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<ProductEntity,Long>, JpaSpecificationExecutor<ProductEntity> {
    boolean existsByProductName(String name);
    List<ProductEntity> findByCategory(String category);
    long countByCategory(String category);

    @Query("SELECT p.category, COUNT(p) FROM ProductEntity p WHERE p.isActive = true GROUP BY p.category")
    List<Object[]> countActiveProductsByCategory();

    @Query("SELECT DISTINCT p.category FROM ProductEntity p")
    List<String> findDistinctCategories();

    List<ProductEntity> findByIsActiveTrueAndIsFeaturedTrue();
    List<ProductEntity> findByProductIdIn(List<String> ids );
    List<ProductEntity> findByIsNewArrivalTrueAndIsActiveTrueAndNewArrivalUntilAfter(LocalDateTime now);
    List<ProductEntity> findByIsNewArrivalTrueAndIsFeaturedTrueAndIsActiveTrue();
    List<ProductEntity> findByProductNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String name, String desc);
    @Modifying
    @Query("UPDATE ProductEntity p SET " +"p.stock = :stock WHERE p.id = :id")
    void updateStock(@Param("id") Long id,@Param("stock") Integer stock);
    /** Takes the stock only if enough is left. Returns 0 when another order got it first. */
    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET " +"p.totalSold = p.totalSold + :qty, " +
            "p.stock = p.stock - :qty " +"WHERE p.id = :id AND p.stock >= :qty")
    int incrementSoldAndDecrementStock(@Param("id") Long id,@Param("qty") Integer qty);

    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET " +"p.averageRating = :rating, " +
            "p.totalReviews = :totalReviews " +"WHERE p.id = :id")
    void updateRating(@Param("id") Long id,@Param("rating") Double rating,@Param("totalReviews") Integer totalReviews);

    @Query("SELECT p FROM ProductEntity p WHERE " +
            "LOWER(p.productName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(p.category) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<ProductEntity> searchByNameOrCategory(@Param("query") String query);

    Optional<ProductEntity> findByProductNameIgnoreCase(String productName);
    List<ProductEntity> findAllByProductNameIgnoreCase(String productName);

    Optional<ProductEntity> findByOdooProductId(Integer odooProductId);

    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET p.odooProductId = :odooId WHERE p.id = :id")
    void updateOdooProductId(@Param("id") Long id, @Param("odooId") Integer odooId);

    @Modifying
    @Transactional
    @Query("UPDATE ProductEntity p SET " +
            "p.stock = p.stock + :qty, " +
            "p.totalSold = CASE WHEN p.totalSold >= :qty THEN p.totalSold - :qty ELSE 0 END " +
            "WHERE p.id = :id")
    void restoreStockAndDecrementSold(@Param("id") Long id, @Param("qty") Integer qty);
}