package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One photo or video attached to a product review. */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewMedia {
    @Column(name = "url", length = 1000, nullable = false)
    private String url;

    /** IMAGE or VIDEO */
    @Column(name = "media_type", length = 10, nullable = false)
    private String mediaType;
}
