package com.vayurathaEcom.vayuecom.service.products;


import com.vayurathaEcom.vayuecom.DTO.products.ProductCategoryDtos.*;
import com.vayurathaEcom.vayuecom.enitity.products.ProductCategoryEntity;
import com.vayurathaEcom.vayuecom.repository.products.ProductCategoryRepository;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.serviceImpl.CloudinaryServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCategoryService {

    private static final String FOLDER = "product-categories";

    private static final String[][] DEFAULTS = {
            {"DRONE", "Drones", "airplane-outline"},
            {"SPARE_PARTS", "Spare Parts", "construct-outline"},
            {"ACCESSORIES", "Accessories", "headset-outline"},
            {"BATTERIES", "Batteries", "battery-charging-outline"},
            {"CAMERAS", "Cameras", "camera-outline"},
            {"CONTROLLERS", "Controllers", "game-controller-outline"},
            {"ESC", "ESC", "flash-outline"},
            {"GPS", "GPS", "navigate-outline"},
            {"MOTOR", "Motors", "cog-outline"},
            {"FLIGHT_CONTROL_BOARD", "Flight Control Boards", "hardware-chip-outline"},
            {"FRAMES", "Frames", "grid-outline"},
            {"OTHER", "Other", "pricetags-outline"},
    };

    private final ProductCategoryRepository repository;
    private final ProductRepository productRepository;
    private final CloudinaryService cloudinary;
    private final CloudinaryServiceImpl cloudinaryImpl;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        try {
            Map<String, ProductCategoryEntity> byCode = new HashMap<>();
            repository.findAll().forEach(c -> byCode.put(c.getCode(), c));
            Set<String> existing = new HashSet<>(byCode.keySet());
            int order = existing.size();
            for (String[] d : DEFAULTS) {
                ProductCategoryEntity old = byCode.get(d[0]);
                if (old == null) {
                    existing.add(d[0]);
                    repository.save(ProductCategoryEntity.builder().code(d[0]).name(d[1]).icon(d[2]).displayOrder(++order).build());
                } else if (old.getIcon() == null) {
                    old.setIcon(d[2]);
                    repository.save(old);
                }
            }
            for (String code : productRepository.findDistinctCategories()) {
                if (code != null && !code.isBlank() && existing.add(code)) {
                    repository.save(ProductCategoryEntity.builder().code(code).name(prettify(code)).displayOrder(++order).build());
                }
            }
        } catch (Exception e) {
            log.warn("Product category seed skipped: {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ProductCategoryResponse> list(boolean includeInactive) {
        Map<String, Long> counts = new HashMap<>();
        for (Object[] row : productRepository.countActiveProductsByCategory()) {
            counts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<ProductCategoryEntity> rows = includeInactive
                ? repository.findAllByOrderByDisplayOrderAscNameAsc()
                : repository.findByActiveTrueOrderByDisplayOrderAscNameAsc();
        return rows.stream().map(c -> toResponse(c, counts.getOrDefault(c.getCode(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public String requireCode(String value) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category required");
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        if (!repository.existsByCode(code)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Category '" + value + "' not found. Create it under Products → Categories first");
        }
        return code;
    }


    @Transactional
    public ProductCategoryResponse create(ProductCategoryRequest body, MultipartFile image) {
        String name = cleanName(body);
        if (repository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category '" + name + "' already exists");
        }
        String code = uniqueCode(toCode(name));
        ProductCategoryEntity c = ProductCategoryEntity.builder()
                .code(code)
                .name(name)
                .description(trimOrNull(body.description()))
                .icon(cleanIcon(body.icon()))
                .displayOrder(body.displayOrder() != null ? body.displayOrder() : (int) repository.count() + 1)
                .active(body.active() == null || body.active())
                .build();
        if (image != null && !image.isEmpty()) c.setImageUrl(cloudinary.uploadFile(image, FOLDER));
        c = repository.save(c);
        return toResponse(c, 0);
    }

    @Transactional
    public ProductCategoryResponse update(Long id, ProductCategoryRequest body, MultipartFile image) {
        ProductCategoryEntity c = load(id);
        String name = cleanName(body);
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category '" + name + "' already exists");
        }
        c.setName(name);
        c.setDescription(trimOrNull(body.description()));
        c.setIcon(cleanIcon(body.icon()));
        if (Boolean.TRUE.equals(body.removeImage()) && (image == null || image.isEmpty())) {
            deleteImage(c.getImageUrl());
            c.setImageUrl(null);
        }
        if (body.displayOrder() != null) c.setDisplayOrder(body.displayOrder());
        if (body.active() != null) c.setActive(body.active());
        if (image != null && !image.isEmpty()) {
            deleteImage(c.getImageUrl());
            c.setImageUrl(cloudinary.uploadFile(image, FOLDER));
        }
        c = repository.save(c);
        return toResponse(c, productRepository.countByCategory(c.getCode()));
    }

    @Transactional
    public void delete(Long id) {
        ProductCategoryEntity c = load(id);
        long used = productRepository.countByCategory(c.getCode());
        if (used > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    used + " product(s) use this category. Move them to another category or turn the category off instead");
        }
        deleteImage(c.getImageUrl());
        repository.delete(c);
    }

    private ProductCategoryEntity load(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
    }

    private void deleteImage(String url) {
        if (url == null || url.isBlank()) return;
        try {
            String publicId = cloudinaryImpl.extractPublicId(url);
            if (publicId != null) cloudinary.deleteFile(publicId);
        } catch (Exception e) {
            log.warn("Could not delete old category image: {}", e.getMessage());
        }
    }

    private String uniqueCode(String base) {
        String code = base;
        int i = 2;
        while (repository.existsByCode(code)) code = base + "_" + i++;
        return code;
    }

    private static String cleanName(ProductCategoryRequest body) {
        String name = body == null ? null : trimOrNull(body.name());
        if (name == null || name.length() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name required");
        }
        if (name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name is too long");
        }
        return name;
    }

    private static String toCode(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (code.isEmpty()) code = "CATEGORY";
        return code.length() > 50 ? code.substring(0, 50) : code;
    }

    private static String prettify(String code) {
        StringBuilder sb = new StringBuilder();
        for (String part : code.toLowerCase(Locale.ROOT).split("_")) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    private static String cleanIcon(String icon) {
        String v = trimOrNull(icon);
        if (v == null) return null;
        v = v.toLowerCase(Locale.ROOT);
        return v.matches("[a-z0-9-]{1,60}") ? v : null;
    }

    private static String trimOrNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ProductCategoryResponse toResponse(ProductCategoryEntity c, long count) {
        return new ProductCategoryResponse(c.getId(), c.getCode(), c.getName(), c.getDescription(), c.getImageUrl(),
                c.getIcon(), c.getDisplayOrder(), c.getActive(), count, c.getCreatedAt());
    }
}