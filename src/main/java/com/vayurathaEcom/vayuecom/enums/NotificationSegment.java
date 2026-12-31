package com.vayurathaEcom.vayuecom.enums;


import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public enum NotificationSegment {
    CART_PRODUCTS("Cart"),
    CART_SERVICES("Cart"),
    WISHLIST_COURSES("MyWishList"),
    WISHLIST_PRODUCTS("MyWishList"),
    WISHLIST_SERVICES("MyWishList"),
    PENDING_PAYMENT_COURSES("MyCourses"),
    /** Paid the initial amount of a course or RPC; the rest is still to pay. */
    BALANCE_DUE_COURSES("MyCourses"),
    PENDING_PAYMENT_PRODUCTS("TrackOrders"),
    PENDING_PAYMENT_SERVICES("MyBookings");

    private final String target;

    NotificationSegment(String target) {
        this.target=target;
    }

    public String getTarget(){
        return target;
    }

    public static NotificationSegment from(String raw){
        try {
            return NotificationSegment. valueOf(raw==null?"":raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Notification Segment Type");
        }
    }


}
