package com.vayurathaEcom.vayuecom.service.meta;

/** A problem with the Facebook connection, in words staff can act on. */
public class MetaException extends RuntimeException {
    /** Meta did not accept one of the asked fields. */
    final boolean badRequest;

    MetaException(String message) {
        this(message, false);
    }

    MetaException(String message, boolean badRequest) {
        super(message);
        this.badRequest = badRequest;
    }
}
