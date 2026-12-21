package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.PaymentProofService;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Product orders: paid online only, the customer pays what the app shows
 * (items after coupon + ₹40 delivery up to ₹500), and the order saves that same amount.
 */
class OrderAmountTest extends SecurityTestBase {

    @Autowired ProductRepository products;
    @MockitoBean PaymentProofService paymentProof; // stands in for the Razorpay check; records the amount asked for

    private ProductEntity product(String name, int price) {
        return products.save(ProductEntity.builder().productId("T" + unique()).productName(name)
                .description("test").price(new BigDecimal(price)).stock(50).category("DRONES").brand("Vayu")
                .isActive(true).build());
    }

    private JSONObject order(User user, long productId, String paymentType, String coupon) throws Exception {
        String body = new JSONObject()
                .put("userId", user.getId()).put("customerName", "Test").put("customerMobile", "9000000000").put("customerEmail", "t@test.local")
                .put("address", "1 Test St").put("city", "Salem").put("state", "TN").put("postalCode", "636001")
                .put("items", new org.json.JSONArray().put(new JSONObject().put("productId", productId).put("quantity", 1)))
                .put("paymentType", paymentType).put("paymentId", "pay_TEST" + unique())
                .put("couponCode", coupon == null ? JSONObject.NULL : coupon).toString();
        var res = mvc.perform(request(HttpMethod.POST, "/api/v1/products/orders")
                .contentType("application/json").content(body).header("Authorization", "Bearer " + tokenFor(user)))
                .andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        JSONObject json = new JSONObject(res.getContentAsString());
        json.put("_status", res.getStatus());
        return json;
    }

    private BigDecimal lastCharged() {
        ArgumentCaptor<BigDecimal> amount = ArgumentCaptor.forClass(BigDecimal.class);
        Mockito.verify(paymentProof, Mockito.atLeastOnce()).requirePaid(Mockito.anyString(), amount.capture(), Mockito.anyString());
        return amount.getValue();
    }

    @Test
    void cashOnDeliveryIsRefused() throws Exception {
        User me = customer("cod");
        JSONObject res = order(me, product("Cheap", 300).getId(), "CASH_ON_DELIVERY", null);
        assertEquals(400, res.getInt("_status"));
    }

    @Test
    void smallOrderAddsFortyRupeesDelivery() throws Exception {
        User me = customer("small");
        JSONObject res = order(me, product("Prop", 300).getId(), "RAZORPAY", null);
        org.junit.jupiter.api.Assertions.assertTrue(res.getInt("_status") < 300, res.toString());
        assertEquals(0, new BigDecimal("340").compareTo(lastCharged()), "charged amount");
        JSONObject data = res.getJSONObject("data");
        assertEquals(0, new BigDecimal("340").compareTo(new BigDecimal(data.get("totalAmount").toString())), "saved total");
        assertEquals(0, new BigDecimal("40").compareTo(new BigDecimal(data.get("shippingFee").toString())), "saved delivery");
    }

    @Test
    void orderAboveFiveHundredHasFreeDelivery() throws Exception {
        User me = customer("big");
        JSONObject data = order(me, product("Drone", 600).getId(), "RAZORPAY", null).getJSONObject("data");
        assertEquals(0, new BigDecimal("600").compareTo(lastCharged()));
        assertEquals(0, new BigDecimal("600").compareTo(new BigDecimal(data.get("totalAmount").toString())));
        assertEquals(0, BigDecimal.ZERO.compareTo(new BigDecimal(data.get("shippingFee").toString())));
    }

    @Test
    void couponLowersItemsButNotDelivery() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        String code = "SHIP" + unique().substring(0, 6);
        var r = mvc.perform(request(HttpMethod.POST, "/api/admin/promo-coupons").contentType("application/json")
                .header("Authorization", "Bearer " + admin)
                .content("{\"code\":\"" + code + "\",\"title\":\"t\",\"discountType\":\"PERCENT\",\"discountValue\":10,"
                        + "\"appliesTo\":[\"PRODUCT\"],\"welcomeOffer\":false,\"newUsersOnly\":false}"))
                .andReturn().getResponse();
        assertEquals(200, r.getStatus(), r.getContentAsString());

        User me = customer("coupon");
        JSONObject data = order(me, product("Battery", 300).getId(), "RAZORPAY", code).getJSONObject("data");
        // 300 - 10% = 270, plus 40 delivery
        assertEquals(0, new BigDecimal("310").compareTo(lastCharged()));
        assertEquals(0, new BigDecimal("310").compareTo(new BigDecimal(data.get("totalAmount").toString())));
    }
}
