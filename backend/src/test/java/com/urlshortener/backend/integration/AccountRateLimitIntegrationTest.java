package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// 守住 SecurityConfig 的接線：AccountRateLimitFilter 沒接上，或排在 JwtAuthenticationFilter 前面（讀不到帳號、一律放行）時，
//   不會有任何錯誤，只是沒有上限。AccountRateLimitFilterTest 直接呼叫 filter，看不到這件事
@AutoConfigureMockMvc
@TestPropertySource(properties = "rate-limit.stats.capacity=" + AccountRateLimitIntegrationTest.STATS_CAPACITY)
public class AccountRateLimitIntegrationTest extends IntegrationTestBase {

    static final int STATS_CAPACITY = 2;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Test
    void stats_shouldBeLimitedPerAccount() throws Exception {
        String aliceToken = registerAndIssueToken("account-limit-alice@example.com");
        String bobToken = registerAndIssueToken("account-limit-bob@example.com");

        // 404 也算一次：額度在 controller 之前就扣了，所以不用先建立連結
        for (int i = 0; i < STATS_CAPACITY; i++) {
            getStats(aliceToken).andExpect(status().isNotFound());
        }

        getStats(aliceToken).andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        getStats(bobToken).andExpect(status().isNotFound());
    }

    private ResultActions getStats(String token) throws Exception {
        return mockMvc.perform(get("/api/urls/no-such-code/stats").header("Authorization", "Bearer " + token));
    }

    private String registerAndIssueToken(String email) {
        User user = userService.register(new RegisterRequest(email, "password"));
        return jwtTokenProvider.generateToken(email, user.getId());
    }
}
