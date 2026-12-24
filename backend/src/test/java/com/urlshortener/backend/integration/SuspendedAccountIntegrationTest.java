package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import com.urlshortener.backend.infrastructure.security.RefreshTokenCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
public class SuspendedAccountIntegrationTest extends IntegrationTestBase {

    private static final String REFRESH_COOKIE = RefreshTokenCookie.NAME;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Autowired
    UserService userService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void create_shouldReturn401_whenAccountIsSuspended() throws Exception {
        String email = "suspended-create@example.com";
        User user = userService.register(new RegisterRequest(email, "not-real-password"));
        String token = jwtTokenProvider.generateToken(user.getEmail(), user.getId());

        // 同一顆 token 在停權前可用，之後的 401 才能確定是停權造成的
        createUrl(token).andExpect(status().isCreated());

        suspend(email);

        createUrl(token)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.detail").value("Missing, invalid, or expired access token."));
    }

    @Test
    void login_shouldReturn403_whenAccountIsSuspended() throws Exception {
        User user = userService.register(new RegisterRequest("suspended-login@example.com", "not-real-password"));

        suspend(user.getEmail());

        login(user.getEmail(), "not-real-password")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/problems/account-suspended"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void refresh_shouldReturn401_whenAccountIsSuspended() throws Exception {
        String email = "suspended-refresh@example.com";
        userService.register(new RegisterRequest(email, "not-real-password"));
        String first = refreshCookieOf(login(email, "not-real-password").andReturn());

        // 停權前換得到新的：沒帶到 cookie 也是同一種 401，先證明 cookie 有送出去
        String second =
                refreshCookieOf(refresh(first).andExpect(status().isOk()).andReturn());

        suspend(email);

        // 要用 second：first 已經用過，沒停權也會是 401
        refresh(second)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/invalid-refresh-token"));
    }

    private ResultActions createUrl(String token) throws Exception {
        return mockMvc.perform(post("/api/urls")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"originalUrl":"https://example.com"}
                        """));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .header("X-CSRF-Protection", 1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                .header("X-CSRF-Protection", 1)
                .cookie(new Cookie(REFRESH_COOKIE, refreshToken)));
    }

    private static String refreshCookieOf(MvcResult result) {
        return result.getResponse().getCookie(REFRESH_COOKIE).getValue();
    }

    private void suspend(String email) {
        int updated = jdbcTemplate.update("UPDATE users SET suspended_at = now() WHERE email = ?", email);
        // email 打錯時，UPDATE 改到 0 列也不會報錯
        assertThat(updated).isEqualTo(1);
    }
}
