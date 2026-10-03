package com.vayurathaEcom.vayuecom.service;

public interface InvoiceService {
    byte[] generateOrderInvoice(String orderId);
    void emailInvoice(String orderId);
}