package com.vayurathaEcom.vayuecom.controller.poducts;


import com.vayurathaEcom.vayuecom.DTO.products.ProductCategoryDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.products.ProductCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;

@RestController
@RequestMapping("/api/v1/product-categories")
@RequiredArgsConstructor
public class ProductCategoryController {

    private final ProductCategoryService service;
    private final ObjectMapper objectMapper;

    @GetMapping
    public ResponseEntity<ApiResponseDto<List<ProductCategoryResponse>>> list(
            @RequestParam(defaultValue = "false") boolean all) {
        return ok("Product categories", service.list(all));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<ProductCategoryResponse>> create(
            @RequestPart("data") String data,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ok("Category created", service.create(parse(data), image));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<ProductCategoryResponse>> update(
            @PathVariable Long id,
            @RequestPart("data") String data,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ok("Category updated", service.update(id, parse(data), image));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<String>> delete(@PathVariable Long id) {
        service.delete(id);
        return ok("Category deleted", "deleted");
    }

    private ProductCategoryRequest parse(String json) {
        try {
            return objectMapper.readValue(json, ProductCategoryRequest.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category data");
        }
    }
}
