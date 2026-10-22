package com.vayurathaEcom.vayuecom.service;

import java.util.List;
import java.util.Map;

public interface OdooService {
    Integer authenticate();
    List<Map<String, Object>> getProducts();
    Map<String, Object> getProduct(Integer productId);
    Integer createProduct(String name, Double price);
    Integer createProduct(String name, Double price, String sku);
    Integer updateProductStock(Integer odooProductId, Double quantity);
    List<Map<String, Object>> getInternalLocations();
    List<Map<String, Object>> getStockQuants(Integer odooProductId);
    String deleteProduct(Integer odooProductId);
    void setProductActive(Integer odooProductId, boolean active);
}