package com.dienmay.catalog.web;

import com.dienmay.catalog.dto.*;
import com.dienmay.catalog.entity.*;
import com.dienmay.catalog.service.*;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.config.SecurityConfig;
import com.dienmay.support.InventoryTestUsers;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(QuickProductApiController.class)
@Import(SecurityConfig.class)
class QuickProductApiWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean ProductService products;
    @MockitoBean CategoryService categories;
    @MockitoBean BrandService brands;
    @MockitoBean ProductInventoryGuard inventoryGuard;

    private ProductView sample(Long id, String sku, String name, boolean tracksSerial, SerialType type) {
        return new ProductView(id, 1L, "Phụ kiện", 2L, "Apple", sku, name, "Mô tả",
            new BigDecimal("490000"), tracksSerial, type, 12, null, ProductStatus.ACTIVE, null, null);
    }

    @Test void meta_admin_returnsCategoriesAndBrands() throws Exception {
        when(categories.list()).thenReturn(List.of(new CategoryView(1L, "Phụ kiện", null, null, null)));
        when(brands.list()).thenReturn(List.of(new BrandView(2L, "Apple", null)));
        mvc.perform(get("/admin/catalog/products/quick/meta").with(user(InventoryTestUsers.user("ADMIN", 1, 1))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.categories[0].name").value("Phụ kiện"))
            .andExpect(jsonPath("$.brands[0].name").value("Apple"));
    }

    @Test void meta_warehouse_returns403() throws Exception {
        mvc.perform(get("/admin/catalog/products/quick/meta").with(user(InventoryTestUsers.user("WAREHOUSE", 1, 1))))
            .andExpect(status().isForbidden());
        verifyNoInteractions(categories, brands);
    }

    @Test void meta_staff_returns403() throws Exception {
        mvc.perform(get("/admin/catalog/products/quick/meta").with(user(InventoryTestUsers.user("STAFF", 1, 1))))
            .andExpect(status().isForbidden());
        verifyNoInteractions(categories, brands);
    }

    @Test void create_admin_validProduct_returns201() throws Exception {
        when(products.create(any())).thenReturn(sample(99L, "NEW-SKU-01", "Cáp sạc nhanh", false, null));
        mvc.perform(post("/admin/catalog/products/quick")
                .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"NEW-SKU-01\",\"name\":\"Cáp sạc nhanh\",\"categoryId\":1,\"brandId\":2,\"price\":490000,\"warrantyMonths\":12,\"tracksSerial\":false}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(99))
            .andExpect(jsonPath("$.sku").value("NEW-SKU-01"))
            .andExpect(jsonPath("$.inventoryLocked").value(false));
    }

    @Test void create_admin_duplicateSku_returns400() throws Exception {
        when(products.create(any())).thenThrow(new BusinessException("SKU đã tồn tại."));
        mvc.perform(post("/admin/catalog/products/quick")
                .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"DUP-01\",\"name\":\"Trùng\",\"categoryId\":1,\"brandId\":2,\"price\":100000,\"warrantyMonths\":12,\"tracksSerial\":false}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("SKU đã tồn tại."));
    }

    @Test void create_admin_missingCsrf_returns403() throws Exception {
        mvc.perform(post("/admin/catalog/products/quick")
                .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"NEW-01\"}"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(products);
    }

    @Test void detail_admin_lockedProduct_reportsInventoryLocked() throws Exception {
        when(products.getById(5L)).thenReturn(sample(5L, "LOCKED-01", "Máy lạnh", true, SerialType.GENERIC));
        when(inventoryGuard.hasInventoryData(5L)).thenReturn(true);
        mvc.perform(get("/admin/catalog/products/quick/5").with(user(InventoryTestUsers.user("ADMIN", 1, 1))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inventoryLocked").value(true))
            .andExpect(jsonPath("$.tracksSerial").value(true));
    }

    @Test void update_admin_lockedSkuChange_returns400() throws Exception {
        when(products.getByIdForUpdate(5L)).thenReturn(sample(5L, "LOCKED-01", "Máy lạnh", true, SerialType.GENERIC));
        when(inventoryGuard.hasInventoryData(5L)).thenReturn(true);
        mvc.perform(post("/admin/catalog/products/quick/5")
                .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"OTHER-SKU\",\"name\":\"Máy lạnh v2\",\"categoryId\":1,\"brandId\":2,\"price\":9990000,\"warrantyMonths\":24,\"tracksSerial\":true,\"serialType\":\"GENERIC\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Không được đổi SKU khi sản phẩm đã có dữ liệu kho hoặc giao dịch."));
        verify(products, never()).update(anyLong(), any());
    }

    @Test void update_admin_validMetadata_returns200() throws Exception {
        when(products.getByIdForUpdate(5L)).thenReturn(sample(5L, "LOCKED-01", "Máy lạnh", true, SerialType.GENERIC));
        when(inventoryGuard.hasInventoryData(5L)).thenReturn(true);
        when(products.update(eq(5L), any())).thenReturn(sample(5L, "LOCKED-01", "Máy lạnh Inverter", true, SerialType.GENERIC));
        mvc.perform(post("/admin/catalog/products/quick/5")
                .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"LOCKED-01\",\"name\":\"Máy lạnh Inverter\",\"categoryId\":1,\"brandId\":2,\"price\":9990000,\"warrantyMonths\":24,\"tracksSerial\":true,\"serialType\":\"GENERIC\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Máy lạnh Inverter"))
            .andExpect(jsonPath("$.inventoryLocked").value(true));
    }
}
