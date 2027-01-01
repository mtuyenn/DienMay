package com.dienmay.demo;

import com.dienmay.catalog.dto.ProductView;
import com.dienmay.catalog.service.*;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.serial.SerialNumberRules;
import com.dienmay.inventory.service.SupplierService;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.organization.dto.*;
import com.dienmay.organization.entity.*;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.organization.service.BranchService;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DemoCatalogTest {
    @Test void catalog_assetsAndIdentifiers_areCompleteAndValid()throws Exception{
        var catalog=new DemoCatalog();var rules=new SerialNumberRules();
        var scenarios = new DemoScenarios(null, rules);
        assertThat(catalog.items()).hasSize(80);assertThat(catalog.items()).extracting(DemoCatalog.Item::sku).doesNotHaveDuplicates();
        assertThat(catalog.items().stream().map(DemoCatalog.Item::category).distinct()).hasSize(10);
        assertThat(catalog.items().stream().map(DemoCatalog.Item::brand).distinct()).hasSize(8);
        assertThat(catalog.items()).anyMatch(i->i.months()==0);
        var serials=new HashSet<String>();
        for(var item:catalog.items()){
            assertThat(item.price().stripTrailingZeros().scale()).isLessThanOrEqualTo(0);
            assertThat(catalog.image(item).getBytes()).startsWith((byte)137,(byte)80,(byte)78,(byte)71);
            if(item.serial())for(int b=0;b<3;b++)for(int n=1;n<=20;n++){
                String serial=scenarios.serial(item,b,n);assertThat(serials.add(serial)).isTrue();
                if(item.type().equals("IMEI")){assertThat(serial).matches("[0-9]{15}");assertThat(rules.isValidLuhn(serial)).isTrue();}
                else assertThat(serial).matches("[A-Z0-9-]+");
            }
        }
    }

    @Test void catalog_tvAndWasherDemoSpecifications_areReproducibleAndParseable() throws Exception {
        var catalog = new DemoCatalog();
        long tvCount = 0;
        long washerCount = 0;
        for (var item : catalog.items()) {
            String specs = catalog.specifications(item);
            if ("Tivi".equals(item.category())) {
                tvCount++;
                assertThat(specs).isNotBlank().contains("demo");
                assertThat(specs).containsPattern("Kích cỡ màn hình: [0-9]+ inch");
            } else if ("Máy giặt".equals(item.category())) {
                washerCount++;
                assertThat(specs).isNotBlank().contains("demo");
                assertThat(specs).containsPattern("Khối lượng giặt: [0-9]+ kg");
            }
        }
        assertThat(tvCount).isEqualTo(8);
        assertThat(washerCount).isEqualTo(8);
    }

    @Test void foundation_whenCustomSpecificationsExist_usesNullGuardAndDoesNotOverwrite() throws Exception {
        var catalog = new DemoCatalog();
        var clock = new DemoClock();
        var journal = mock(DemoSeedJournal.class);
        var accounts = mock(DemoAccounts.class);
        var branches = mock(BranchService.class);
        var categories = mock(CategoryService.class);
        var brands = mock(BrandService.class);
        var productAdmin = mock(ProductAdminService.class);
        var products = mock(ProductService.class);
        var suppliers = mock(SupplierService.class);
        var customers = mock(CustomerService.class);
        var jdbc = mock(JdbcTemplate.class);

        when(journal.once(anyString(), any())).thenReturn(42L);
        when(products.getById(42L)).thenReturn(mock(ProductView.class));

        // Mô phỏng bảng product có sẵn thông số tùy chỉnh cho 1 sản phẩm (id=42)
        Map<Long, String> existingSpecs = new HashMap<>();
        existingSpecs.put(42L, "Kích cỡ màn hình: 55 inch\nGhi chú: Thông số tùy chỉnh của cửa hàng");
        when(jdbc.update(eq("UPDATE product SET specifications=? WHERE id=? AND specifications IS NULL"), any(), eq(42L)))
                .thenAnswer(inv -> {
                    Long id = inv.getArgument(2);
                    String val = inv.getArgument(1);
                    if (existingSpecs.get(id) == null) {
                        existingSpecs.put(id, val);
                        return 1;
                    }
                    return 0;
                });

        var foundation = new DemoFoundation(clock, journal, catalog, accounts, branches, categories, brands,
                productAdmin, products, suppliers, customers, jdbc);
        foundation.create(LocalDateTime.of(2026, 6, 1, 9, 0));

        // Chỉ cập nhật có điều kiện specifications IS NULL cho 16 sản phẩm Tivi/Máy giặt; thông số tùy chỉnh được giữ nguyên
        verify(jdbc, times(16)).update(eq("UPDATE product SET specifications=? WHERE id=? AND specifications IS NULL"), anyString(), eq(42L));
        assertThat(existingSpecs.get(42L)).isEqualTo("Kích cỡ màn hình: 55 inch\nGhi chú: Thông số tùy chỉnh của cửa hàng");
    }

    @Test void dataLoader_whenDemoSeedAlreadyCompleted_skipsFoundationAndMakesNoWrites() throws Exception {
        var clock = new DemoClock();
        var journal = mock(DemoSeedJournal.class);
        var catalog = new DemoCatalog();
        var foundation = mock(DemoFoundation.class);
        var scenarios = mock(DemoScenarios.class);
        var employees = mock(EmployeeRepository.class);
        var orderProps = new OrderProperties();
        var dataSource = mock(DataSource.class);
        var conn = mock(Connection.class);
        var lockStmt = mock(PreparedStatement.class);
        var unlockStmt = mock(PreparedStatement.class);
        var rs = mock(ResultSet.class);
        var jdbc = mock(JdbcTemplate.class);

        when(dataSource.getConnection()).thenReturn(conn);
        when(conn.getCatalog()).thenReturn("dienmay_sandbox_demo");
        when(conn.prepareStatement("SELECT GET_LOCK(?,0)")).thenReturn(lockStmt);
        when(conn.prepareStatement("SELECT RELEASE_LOCK(?)")).thenReturn(unlockStmt);
        when(lockStmt.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true);
        when(rs.getInt(1)).thenReturn(1);

        var completedRun = new DemoSeedRun();
        completedRun.setId(DemoSeedJournal.RUN);
        completedRun.setCompleted(true);
        completedRun.setAnchor(LocalDateTime.of(2026, 10, 23, 8, 0));
        when(journal.open(eq(20261023L), eq(catalog.hash()), any())).thenReturn(completedRun);

        var loader = new DemoDataLoader(clock, journal, catalog, foundation, scenarios, null,
                employees, orderProps, dataSource, 20261023L);
        loader.run();

        verifyNoInteractions(foundation);
        verifyNoInteractions(scenarios);
        verify(jdbc, never()).update(anyString(), (Object[]) any());
    }
}
