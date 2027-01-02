package com.dienmay.demo;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.entity.*;
import com.dienmay.organization.repository.EmployeeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import java.time.*;
import java.util.*;
import java.util.function.LongSupplier;

/** CLI demo có journal: không chạy trên prod, không SQL backdate, không sửa dữ liệu đã nạp. */
@Component @Order(10) @Profile("demo & !prod & !dev & !test & !perf")
@ConditionalOnProperty(name="app.demo.seed",havingValue="true")
public class DemoDataLoader implements CommandLineRunner {
    private static final Logger log=LoggerFactory.getLogger(DemoDataLoader.class);
    private final DemoClock clock;private final DemoSeedJournal journal;private final DemoCatalog catalog;
    private final DemoFoundation foundation;private final DemoScenarios scenarios;private final DemoAccounts bootstrap;
    private final DemoPromotions demoPromotions;
    private final EmployeeRepository employees;
    private final OrderProperties orderProperties;private final DataSource dataSource;private final long seed;
    public DemoDataLoader(DemoClock clock,DemoSeedJournal journal,DemoCatalog catalog,DemoFoundation foundation,DemoScenarios scenarios,DemoAccounts bootstrap,EmployeeRepository employees,OrderProperties orderProperties,DataSource dataSource,long seed){
        this(clock,journal,catalog,foundation,scenarios,bootstrap,null,employees,orderProperties,dataSource,seed);
    }
    @org.springframework.beans.factory.annotation.Autowired
    public DemoDataLoader(DemoClock clock,DemoSeedJournal journal,DemoCatalog catalog,DemoFoundation foundation,DemoScenarios scenarios,DemoAccounts bootstrap,DemoPromotions demoPromotions,EmployeeRepository employees,OrderProperties orderProperties,DataSource dataSource,@Value("${app.demo.seed-value:20261023}")long seed){this.clock=clock;this.journal=journal;this.catalog=catalog;this.foundation=foundation;this.scenarios=scenarios;this.bootstrap=bootstrap;this.demoPromotions=demoPromotions;this.employees=employees;this.orderProperties=orderProperties;this.dataSource=dataSource;this.seed=seed;}
    @Override public void run(String... args)throws Exception{
        var previous=SecurityContextHolder.getContext();boolean expiry=orderProperties.isExpiryEnabled();
        // Một instance nạp một DB; giữ advisory lock trên connection riêng xuyên các giao dịch nhỏ.
        try(var connection=dataSource.getConnection()){
            String lock="demo-seed:"+connection.getCatalog();
            try(var statement=connection.prepareStatement("SELECT GET_LOCK(?,0)")){statement.setString(1,lock);try(var rs=statement.executeQuery()){if(!rs.next()||rs.getInt(1)!=1)throw new IllegalStateException("DB demo đang được instance khác nạp.");}}
            try{
                var context=SecurityContextHolder.createEmptyContext();context.setAuthentication(new UsernamePasswordAuthenticationToken("demo-cli",null,List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));SecurityContextHolder.setContext(context);
                // Job dùng giờ thật ở thread khác; tạm dừng lúc replay, luôn khôi phục kể cả khi lỗi.
                orderProperties.setExpiryEnabled(false);
                var run=journal.open(seed,catalog.hash(),LocalDateTime.now(clock).withNano(0));
                if (!run.isCompleted()) {
                    load(run.getAnchor());
                    journal.complete();
                    log.info("Đã nạp danh mục và tồn kho ban đầu.");
                }
                bootstrap.ensureDeliveryStaff(); // Chạy cả với DB demo đã nạp từ phiên bản trước; không reset tài khoản.
                if (demoPromotions != null) {
                    long promoCount = journal.once("demo-promotions-v1", demoPromotions::seedDefaults);
                    if (promoCount > 0) {
                        log.info("Đã nạp {} chương trình Flash Sale và Voucher khuyến mãi mẫu.", promoCount);
                    }
                    journal.once("rebrand-tgdm-v1", demoPromotions::rebrandToTheGioiDienMay);
                }
            }finally{
                orderProperties.setExpiryEnabled(expiry);SecurityContextHolder.setContext(previous);
                try(var statement=connection.prepareStatement("SELECT RELEASE_LOCK(?)")){statement.setString(1,lock);statement.execute();}
            }
        }
    }
    private long step(String key,LocalDateTime time,LongSupplier work){return clock.at(time,()->journal.once(key,work));}
    private void load(LocalDateTime anchor){
        LocalDate first = anchor.toLocalDate().minusDays(1);
        step("bootstrap",first.atTime(8,0),()->{bootstrap.ensureAdmin();return 0;});
        var adminUser=employees.findWithRoleAndBranchByUsername("admin").orElseThrow(()->new IllegalStateException("Thiếu tài khoản admin sau bootstrap."));
        var adminPrincipal=new AppUserDetails(adminUser);
        var adminContext=SecurityContextHolder.createEmptyContext();
        adminContext.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(adminPrincipal,null,adminPrincipal.getAuthorities()));
        SecurityContextHolder.setContext(adminContext);
        var state=foundation.create(first.atTime(9,0));
        for (int i = 0; i < state.branches().size(); i++) {
            final int branch = i;
            step("initial-receipt-" + branch, first.atTime(10, branch),
                    () -> scenarios.receive(state, catalog, branch));
        }
    }
}
