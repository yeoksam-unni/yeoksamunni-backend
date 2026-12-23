package com.yeoksamunni;

import com.yeoksamunni.gmskey.GmsKeyStore;
import com.yeoksamunni.guest.GuestDao;
import com.yeoksamunni.health.HealthController;
import com.yeoksamunni.member.dao.MemberDao;
import com.yeoksamunni.usage.DailyUsageDao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// DB 없이 웹 계층만 테스트
@WebMvcTest(HealthController.class)
class HealthApiTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    MemberDao memberDao; // 인터셉터가 씀
    @MockitoBean
    GuestDao guestDao;

    @MockitoBean
    DailyUsageDao dailyUsageDao;
    @MockitoBean
    GmsKeyStore gmsKeyStore;

    @Test
    void health() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }
}
