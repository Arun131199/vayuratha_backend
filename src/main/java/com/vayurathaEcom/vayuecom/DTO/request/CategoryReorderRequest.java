package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.Data;

import java.util.List;

/** Category ids in the order they should be shown (first = top). */
@Data
public class CategoryReorderRequest {
    private List<Long> categoryIds;
}
