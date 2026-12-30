package com.vayurathaEcom.vayuecom.service.course;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A course on the same payment as another booking, with its seat held.
 * price and basePrice: this course and the booked one. In a combo they add up to the combo price.
 */
public record CourseAddOn(String enrollmentId, BigDecimal price, BigDecimal basePrice) {

    /** What the add-on costs after its fair share of the coupon, in whole rupees off. */
    public BigDecimal afterDiscount(BigDecimal discount, BigDecimal total) {
        return price.subtract(discount.multiply(price).divide(total, 0, RoundingMode.HALF_UP).min(price));
    }
}
