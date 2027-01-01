package com.dienmay.security;

import com.dienmay.config.SecurityConfig;
import com.dienmay.support.ActiveEmployeeWebFixture;
import com.dienmay.support.InventoryTestUsers;
import com.dienmay.web.HomeController;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={DefaultDenyWebTest.UnclassifiedController.class,HomeController.class})
@Import({SecurityConfig.class,DefaultDenyWebTest.UnclassifiedController.class})
class DefaultDenyWebTest extends ActiveEmployeeWebFixture {
    @org.springframework.boot.test.context.TestComponent
    @RestController static class UnclassifiedController {
        static final AtomicInteger calls=new AtomicInteger();
        @GetMapping("/unclassified-probe") String read(){calls.incrementAndGet();return "must not execute";}
        @PostMapping("/unclassified-probe") String write(){calls.incrementAndGet();return "must not execute";}
    }
    @Autowired MockMvc mvc;
    @BeforeEach void reset(){UnclassifiedController.calls.set(0);}
    @ParameterizedTest @ValueSource(strings={"ADMIN","STAFF","WAREHOUSE"})
    void unclassified_registeredHandler_isDeniedForEveryEmployeeEvenWithCsrf(String role)throws Exception{
        mvc.perform(get("/unclassified-probe").with(user(InventoryTestUsers.user(role,1,1)))).andExpect(status().isForbidden());
        mvc.perform(post("/unclassified-probe").with(user(InventoryTestUsers.user(role,1,1))).with(csrf())).andExpect(status().isForbidden());
        assertThat(UnclassifiedController.calls.get()).isZero();
    }
    @Test
    void staff_existingHome_worksForAdminOnly()throws Exception{
        mvc.perform(get("/staff").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk());
        mvc.perform(head("/staff").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk());
        mvc.perform(get("/staff").with(user(InventoryTestUsers.user("STAFF",1,1)))).andExpect(status().isForbidden());
        mvc.perform(get("/staff").with(user(InventoryTestUsers.user("WAREHOUSE",1,1)))).andExpect(status().isForbidden());
    }
    @Test void fonts_existingPublicAsset_doesNotRequireEmployeeSession()throws Exception{
        mvc.perform(get("/fonts/be-vietnam-pro-latin-400-normal.woff2")).andExpect(status().isOk());
    }
}
