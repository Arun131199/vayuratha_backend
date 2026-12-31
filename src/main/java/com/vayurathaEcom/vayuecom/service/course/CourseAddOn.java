package com.vayurathaEcom.vayuecom.service.course;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A course on the same payment as another booking, with its seat held.
 * price and basePrice: this course and the booked one. In a combo they add up to the combo price.
 * initial: the initial amount of this course, or of the whole combo. Null: full payment only.
 */
public record CourseAddOn(String enrollmentId, BigDecimal price, BigDecimal basePrice, boolean combo, BigDecimal initial) {

    /** What is paid with this order for the booked course and for the add-on. */
    public record PayNow(BigDecimal base, BigDecimal addOn) {
        public BigDecimal total() {
            return base.add(addOn);
        }
    }

    /** What the add-on costs after its fair share of the coupon, in whole rupees off. */
    public BigDecimal afterDiscount(BigDecimal discount, BigDecimal total) {
        return price.subtract(discount.multiply(price).divide(total, 0, RoundingMode.HALF_UP).min(price));
    }

    /**
     * FULL or INITIAL. base and addOnFee are the fees after the coupon. A course without an initial amount is paid in full.
     * The app shows the same sums before the customer pays.
     */
    public static PayNow payNow(String option, BigDecimal base, BigDecimal baseInitial, CourseAddOn addOn, BigDecimal addOnFee) {
        if ("FULL".equals(option)) return new PayNow(base, addOnFee);
        if (!"INITIAL".equals(option)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a payment option");
        BigDecimal addOnInitial = addOn == null ? null : addOn.initial();
        BigDecimal total = base.add(addOnFee);
        if (addOn != null && addOn.combo() && addOnInitial != null && total.signum() > 0) {
            BigDecimal now = addOnInitial.min(total);
            BigDecimal share = now.multiply(addOnFee).divide(total, 0, RoundingMode.HALF_UP).min(addOnFee).min(now);
            return new PayNow(now.subtract(share).min(base), share);
        }
        if (baseInitial == null && addOnInitial == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This booking takes full payment only");
        }
        return new PayNow(baseInitial == null ? base : baseInitial.min(base), addOnInitial == null ? addOnFee : addOnInitial.min(addOnFee));
    }
}
