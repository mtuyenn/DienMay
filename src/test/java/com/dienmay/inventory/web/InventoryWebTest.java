package com.dienmay.inventory.web;

import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.service.*;
import com.dienmay.inventory.security.CurrentInventoryUser;
import com.dienmay.inventory.serial.SerialStatus;
import com.dienmay.catalog.entity.SerialType;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import com.dienmay.support.InventoryTestUsers;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={GoodsReceiptController.class,SupplierController.class,InventoryStockController.class})
@Import({SecurityConfig.class,CurrentInventoryUser.class})
class InventoryWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean GoodsReceiptService receipts;
    @MockitoBean GoodsReceiptEvidenceService evidence;
    @MockitoBean SupplierService suppliers;
    @MockitoBean InventoryChoiceService choices;
    @MockitoBean StockQueryService stock;

    @Test void receipts_cashier_isForbidden() throws Exception {
        mvc.perform(get("/inventory/receipts").with(user(InventoryTestUsers.user("STAFF",1,1)))).andExpect(status().isForbidden());
        verifyNoInteractions(receipts);
    }
    @Test void receipts_admin_rendersList() throws Exception {
        when(receipts.search(any(),any(),any(),any(),any(),any())).thenReturn(Page.empty());
        mvc.perform(get("/inventory/receipts").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Phiếu nhập kho")));
    }
    @Test void create_missingCsrf_isForbidden() throws Exception {
        mvc.perform(post("/inventory/receipts").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isForbidden());
        verifyNoInteractions(receipts);
    }
    @Test @com.dienmay.support.TestCase("TC-INV-16")
    void detail_missingReceipt_returnsNotFound() throws Exception {
        when(receipts.getById(eq(7L),any())).thenThrow(new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        mvc.perform(get("/inventory/receipts/7").with(user(InventoryTestUsers.user("ADMIN",2,1)))).andExpect(status().isNotFound());
    }
    @Test void newReceipt_admin_rendersDynamicRows() throws Exception {
        when(choices.products(any())).thenReturn(List.of(new ReceiptProductChoice(1L,"PHONE","Điện thoại",true,SerialType.IMEI)));
        when(choices.branches(any())).thenReturn(List.of(new InventoryChoice(1L,"Chi nhánh A")));
        mvc.perform(get("/inventory/receipts/new").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk()).andExpect(content().string(containsString("line-template")))
                .andExpect(content().string(containsString("action=\"/inventory/receipts/draft\"")))
                .andExpect(content().string(not(containsString("receipt-submit-btn"))))
                .andExpect(content().string(containsString("data-serial=\"true\"")))
                .andExpect(content().string(containsString("Chi nhánh A")));
    }
    @Test void create_multipleErrors_redirectsAndPreservesRows() throws Exception {
        when(receipts.saveDraft(any(),any())).thenThrow(new ReceiptValidationException(List.of("Dòng 1: IMEI sai số kiểm tra","Dòng 2: Serial bị trùng")));
        var result=mvc.perform(post("/inventory/receipts").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())
                .param("lines[0].productId","1").param("lines[0].serialText","MY-INPUT").param("lines[0].unitCost","10"))
                .andExpect(redirectedUrl("/inventory/receipts/new")).andReturn();
        mvc.perform(get("/inventory/receipts/new").with(user(InventoryTestUsers.user("ADMIN",1,1))).flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Dòng 1: IMEI sai số kiểm tra")))
                .andExpect(content().string(containsString("MY-INPUT")));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"/inventory/receipts", "/inventory/receipts/draft"})
    void create_currentAndLegacyForm_saveOnlyDraft(String path) throws Exception {
        when(receipts.saveDraft(any(),any())).thenReturn(7L);
        mvc.perform(post(path).with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf()))
                .andExpect(redirectedUrl("/inventory/receipts/7")).andExpect(flash().attribute("success", containsString("chưa tăng tồn")));
        verify(receipts).saveDraft(any(), any());
        verifyNoMoreInteractions(receipts);
    }
    @Test void supplier_admin_rendersListAndForm() throws Exception {
        when(suppliers.search(any(),any(),any())).thenReturn(new PageImpl<>(List.of(new SupplierView(1L,"ABC","0900","Hà Nội",true))));
        mvc.perform(get("/inventory/suppliers").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk());
        mvc.perform(get("/inventory/suppliers/new").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk());
    }
    @Test void stock_admin_rendersAllStatusColumns() throws Exception {
        when(stock.search(any(),any(),any(),any())).thenReturn(List.of(new StockRowView(1L,"A",1L,"SKU","Điện thoại","Danh mục",true,2,0,Map.of(SerialStatus.IN_STOCK,2L))));
        mvc.perform(get("/inventory/stock").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk()).andExpect(content().string(containsString("IN_STOCK")));
    }
    @Test void stock_damagedOnlyFilter_rendersOnlyDamagedRowsAndSerialList() throws Exception {
        var healthy=new StockRowView(1L,"A",1L,"SKU-OK","Máy khỏe","Danh mục",true,10,0,Map.of(SerialStatus.IN_STOCK,10L));
        var damaged=new StockRowView(1L,"A",2L,"SKU-ERR","iPhone 13","Danh mục",true,2,0,Map.of(SerialStatus.IN_STOCK,1L,SerialStatus.DAMAGED,1L));
        when(stock.search(any(),any(),any(),any())).thenReturn(List.of(healthy,damaged));
        when(stock.damagedSerials(any(),any(),any(),any())).thenReturn(List.of(new DamagedSerialView(1L,"A",2L,"SKU-ERR","iPhone 13","990000001010075")));
        mvc.perform(get("/inventory/stock").param("damagedOnly","true").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SKU-ERR")))
                .andExpect(content().string(not(containsString("SKU-OK"))))
                .andExpect(content().string(containsString("990000001010075")))
                .andExpect(content().string(containsString("1 cái · 1 dòng")));
    }
    @Test void stock_lowStockOnlyFilter_rendersOnlyLowAvailableRows() throws Exception {
        var plenty=new StockRowView(1L,"A",1L,"SKU-HIGH","Còn nhiều","Danh mục",false,50,0,Map.of());
        var low=new StockRowView(1L,"A",2L,"SKU-LOW","Sắp hết","Danh mục",false,3,0,Map.of());
        when(stock.search(any(),any(),any(),any())).thenReturn(List.of(plenty,low));
        mvc.perform(get("/inventory/stock").param("lowStockOnly","true").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SKU-LOW")))
                .andExpect(content().string(not(containsString("SKU-HIGH"))));
    }
    @Test void detail_existingReceipt_rendersSerials() throws Exception {
        var summary=new ReceiptSummary(7L,"PN-20261014-00007","ABC",1L,"A","Người nhập",LocalDateTime.now());
        when(receipts.getById(eq(7L),any())).thenReturn(new ReceiptDetail(summary,"Ghi chú",List.of(new ReceiptItemView(1L,"SKU","Điện thoại",1,BigDecimal.TEN,List.of(new ReceiptSerialView(1L,"ABC-123",SerialStatus.IN_STOCK)))),BigDecimal.TEN));
        mvc.perform(get("/inventory/receipts/7").with(user(InventoryTestUsers.user("ADMIN",1,1))))
                .andExpect(status().isOk()).andExpect(content().string(containsString("ABC-123")));
    }
    @Test void supplier_nonAdminCannotMutateSharedRecordsEvenWithCsrf_authorizationPolicy_verified() throws Exception {
        for(String role:List.of("STAFF","WAREHOUSE")){
            mvc.perform(get("/inventory/suppliers/1/edit").with(user(InventoryTestUsers.user(role,1,1)))).andExpect(status().isForbidden());
            mvc.perform(post("/inventory/suppliers/1").with(user(InventoryTestUsers.user(role,1,1))).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post("/inventory/suppliers/1/delete").with(user(InventoryTestUsers.user(role,1,1))).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(post("/inventory/suppliers").with(user(InventoryTestUsers.user("STAFF",1,1))).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(suppliers);
    }
    @Test void supplier_adminActions_remainAvailableWithCsrf() throws Exception {
        var form=new SupplierForm();form.setName("Nhà cung cấp kiểm thử");form.setActive(true);
        when(suppliers.getForm(eq(7L),any())).thenReturn(form);
        mvc.perform(get("/inventory/suppliers/7/edit").with(user(InventoryTestUsers.user("ADMIN",1,1))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("id=\"active\"")));
        mvc.perform(post("/inventory/suppliers/7").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())
            .param("name","Nhà cung cấp cập nhật").param("active","false"))
            .andExpect(redirectedUrl("/inventory/suppliers"));
        verify(suppliers).update(eq(7L),argThat(f->!f.isActive()&&f.getName().equals("Nhà cung cấp cập nhật")),any());
        when(suppliers.delete(eq(7L),any())).thenReturn("Đã ngừng hoạt động");
        mvc.perform(post("/inventory/suppliers/7/delete").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf()))
            .andExpect(redirectedUrl("/inventory/suppliers"));
        verify(suppliers).delete(eq(7L),any());
    }
    @Test void supplier_adminMutationWithoutCsrf_isBlockedBeforeService() throws Exception {
        mvc.perform(post("/inventory/suppliers/7/delete").with(user(InventoryTestUsers.user("ADMIN",1,1))))
            .andExpect(status().isForbidden());
        verifyNoInteractions(suppliers);
    }
    @Test void supplier_unrelatedRoles_cannotReadSharedContacts() throws Exception {
        for(String role:List.of("STAFF"))
            mvc.perform(get("/inventory/suppliers").with(user(InventoryTestUsers.user(role,1,1)))).andExpect(status().isForbidden());
        verifyNoInteractions(suppliers);
    }
}
