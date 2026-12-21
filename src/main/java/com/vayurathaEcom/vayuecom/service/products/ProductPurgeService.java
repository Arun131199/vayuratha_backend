package com.vayurathaEcom.vayuecom.service.products;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.serviceImpl.CloudinaryServiceImpl;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/** Deletes an archived product for good. A product that was ever ordered stays, because orders and invoices need it. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductPurgeService {

    private final ProductRepository productRepo;
    private final EntityManager em;
    private final CloudinaryService cloudinary;
    private final CloudinaryServiceImpl cloudinaryImpl;

    @Transactional
    public String deleteForever(Long id) {
        ProductEntity product = productRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (product.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Archive the product first, then delete it from the archive");
        }
        long orders = em.createQuery("select count(i) from OrderItem i where i.product.id = :id", Long.class)
                .setParameter("id", id).getSingleResult();
        if (orders > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This product is in " + orders
                    + " order(s), so it can't be deleted. Orders and invoices need it. Keep it in the archive.");
        }

        // Reviews go one by one so their photos and videos (a separate table) go with them
        em.createQuery("select r from ProductReview r where r.product.id = :id", com.vayurathaEcom.vayuecom.enitity.ProductReview.class)
                .setParameter("id", id).getResultList().forEach(em::remove);
        em.createQuery("delete from CartItem c where c.itemType = com.vayurathaEcom.vayuecom.enums.CartItemType.PRODUCTS and c.itemId = :id")
                .setParameter("id", id).executeUpdate();
        em.createQuery("delete from WishlistItem w where w.itemType = com.vayurathaEcom.vayuecom.enums.WishlistItemType.PRODUCTS and w.itemId = :id")
                .setParameter("id", id).executeUpdate();
        em.createQuery("delete from UserEngagementItem e where e.itemType = com.vayurathaEcom.vayuecom.enums.ItemType.PRODUCT and e.itemId = :id")
                .setParameter("id", String.valueOf(id)).executeUpdate();

        List<String> pictures = new ArrayList<>();
        if (product.getMainImage() != null) pictures.add(product.getMainImage());
        if (product.getImages() != null) pictures.addAll(product.getImages());
        String video = product.getVideoUrl();
        String name = product.getProductName();

        productRepo.delete(product);

        // Files go only once the database change is saved, so a failed delete never leaves a product without pictures
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    cloudinary.deleteFiles(pictures.stream().map(cloudinaryImpl::extractPublicId).filter(p -> p != null).distinct().toList());
                    if (video != null && !video.isBlank()) cloudinary.deleteVideo(video);
                } catch (Exception e) {
                    log.warn("Product {} deleted, but some of its files are still in Cloudinary: {}", id, e.getMessage());
                }
            }
        });
        log.info("Product {} ({}) deleted permanently", id, name);
        return name;
    }
}
