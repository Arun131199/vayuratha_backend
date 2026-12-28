package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.products.ProductCategoryService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Editing a product: remove a saved image, add new ones, change the main one. */
class ProductImagesTest extends SecurityTestBase {

    @Autowired ProductRepository products;
    @MockitoBean ProductCategoryService categories;
    private String token;
    private ProductEntity product;

    @BeforeEach
    void setUp() {
        token = staffToken("Editor", EnumSet.allOf(Permission.class));
        when(categories.requireCode(any())).thenAnswer(i -> i.getArgument(0));
        when(cloudinary.extractPublicId(any())).thenAnswer(i -> i.getArgument(0, String.class).isEmpty() ? null : i.getArgument(0));
        when(cloudinary.uploadFile(any(), eq("products")))
                .thenAnswer(i -> "new-" + i.getArgument(0, org.springframework.web.multipart.MultipartFile.class).getOriginalFilename());
        product = products.save(ProductEntity.builder().productId("T" + unique()).productName("Drone " + unique())
                .description("d").price(BigDecimal.TEN).stock(1).category("DRONES").brand("b").isActive(true)
                .mainImage("main").images(List.of("a", "b", "c")).build());
    }

    private int save(JSONArray remove, String main, String... added) throws Exception {
        JSONObject data = new JSONObject().put("productName", product.getProductName()).put("description", "d").put("price", 10)
                .put("stock", 1).put("category", "DRONES").put("brand", "b").put("highlights", new JSONArray().put("h"))
                .put("isFeatured", false).put("isNewArrival", false);
        if (remove != null) data.put("removeImages", remove);
        var req = multipart(HttpMethod.PUT, "/api/v1/products/" + product.getId())
                .file(new MockMultipartFile("data", "", "application/json", data.toString().getBytes()));
        if (main != null) req.file(new MockMultipartFile("mainImage", main, "image/png", new byte[5]));
        for (String name : added) req.file(new MockMultipartFile("images", name, "image/png", new byte[5]));
        return mvc.perform(req.header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    private JSONObject saved() throws Exception {
        return new JSONObject(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/products/" + product.getId())).andReturn().getResponse().getContentAsString()).getJSONObject("data");
    }

    private void assertImages(String main, String... images) throws Exception {
        JSONObject p = saved();
        assertEquals(main, p.getString("mainImage"));
        assertEquals(new JSONArray(List.of(images)).toString(), p.getJSONArray("images").toString());
    }

    @Test
    void removesOnlyTheChosenImageAndAddsNewOnes() throws Exception {
        assertEquals(200, save(new JSONArray().put("b"), null, "x.png"));
        assertImages("main", "a", "c", "new-x.png");
        verify(cloudinary).deleteFiles(List.of("b"));
    }

    @Test
    void addingAnImageKeepsTheSavedOnes() throws Exception {
        assertEquals(200, save(new JSONArray(), null, "x.png"));
        assertImages("main", "a", "b", "c", "new-x.png");
        verify(cloudinary, never()).deleteFiles(any());
    }

    @Test
    void allCanBeRemovedAndTheMainImageReplaced() throws Exception {
        assertEquals(200, save(new JSONArray().put("a").put("b").put("c"), "m.png"));
        assertImages("new-m.png");
        verify(cloudinary).deleteFiles(List.of("main", "a", "b", "c"));
    }

    @Test
    void anImageFromAnotherProductIsIgnored() throws Exception {
        assertEquals(200, save(new JSONArray().put("someone-elses"), null));
        assertImages("main", "a", "b", "c");
        verify(cloudinary, never()).deleteFiles(any());
    }

    @Test
    void aFailedUploadChangesNothing() throws Exception {
        when(cloudinary.uploadFile(any(), any())).thenThrow(new RuntimeException("The file could not be uploaded. Please try again"));
        assertNotEquals(200, save(new JSONArray().put("a"), null, "x.png"));
        assertImages("main", "a", "b", "c");
        verify(cloudinary, never()).deleteFiles(any());
    }

    @Test
    void theOlderDashboardStillReplacesAll() throws Exception {
        assertEquals(200, save(null, null, "x.png"));
        assertImages("main", "new-x.png");
    }
}
