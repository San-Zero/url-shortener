package com.urlshortener.backend.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.domain.exception.RegistrationClosedException;
import com.urlshortener.backend.domain.exception.RegistrationQuotaExhaustedException;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Import(ProblemDetailResponseWriter.class)
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
public class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UserService userService;

    @MockitoBean
    AuthService authService;

    @Test
    void register_shouldReturn403RegistrationClosed_whenRegistrationIsClosed() throws Exception {
        when(userService.register(any()))
                .thenThrow(new RegistrationClosedException("Registration is closed on this server."));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"email\":\"new@example.com\",\"password\":\"correct-horse-battery\"}")) // 要通過 @Valid
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/problems/registration-closed"))
                .andExpect(jsonPath("$.title").value("Registration Closed"));
    }

    @Test
    void register_shouldReturn429WithoutRetryAfter_whenRegistrationQuotaIsExhausted() throws Exception {
        when(userService.register(any()))
                .thenThrow(new RegistrationQuotaExhaustedException("Registration quota exhausted."));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.com\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/problems/registration-quota-exhausted"))
                .andExpect(jsonPath("$.title").value("Registration Quota Exhausted"))
                .andExpect(header().doesNotExist(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void login_shouldReturnAccessTokenInBody_andRefreshTokenOnlyInSecureCookie() throws Exception {
        when(authService.login(any())).thenReturn(new TokenPair("access-jwt", "refresh-raw", Duration.ofMinutes(1)));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-jwt"))
                // 留在 body 的話，XSS 從回應就讀得到，HttpOnly 白做
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("__Host-refresh_token", "refresh-raw"))
                .andExpect(cookie().httpOnly("__Host-refresh_token", true))
                .andExpect(cookie().secure("__Host-refresh_token", true))
                .andExpect(cookie().sameSite("__Host-refresh_token", "Strict"))
                // __Host- 前綴：瀏覽器只收 Path=/ 且沒有 Domain 的，少一個就整個丟掉
                .andExpect(cookie().path("__Host-refresh_token", "/"))
                .andExpect(cookie().domain("__Host-refresh_token", (String) null))
                .andExpect(cookie().maxAge("__Host-refresh_token", 60)); // = stub 的 Duration.ofMinutes(1)
    }

    @Test
    void logout_shouldRevokeTheCookiesToken_andClearTheCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("__Host-refresh_token", "current-refresh")))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(cookie().value("__Host-refresh_token", ""))
                .andExpect(cookie().maxAge("__Host-refresh_token", 0))
                // 清除用的 Set-Cookie 也要合乎 __Host- 規則，否則瀏覽器不理它，cookie 會留著
                .andExpect(cookie().path("__Host-refresh_token", "/"))
                .andExpect(cookie().secure("__Host-refresh_token", true));

        verify(authService).logout("current-refresh");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void logout_shouldReturn204AndClearTheCookie_withoutCallingTheService_whenCookieIsBlank(String value)
            throws Exception {
        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("__Host-refresh_token", value)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("__Host-refresh_token", 0));

        verifyNoInteractions(authService);
    }

    @Test
    void logout_shouldReturn204AndClearTheCookie_withoutCallingTheService_whenCookieIsMissing() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("__Host-refresh_token", 0));

        verifyNoInteractions(authService);
    }

    @Test
    void refresh_shouldReturnNewAccessTokenInBody_andNewRefreshTokenOnlyInSecureCookie() throws Exception {
        when(authService.refresh("old-refresh"))
                .thenReturn(new TokenPair("new-access", "new-refresh", Duration.ofMinutes(1)));

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("__Host-refresh_token", "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("__Host-refresh_token", "new-refresh"))
                .andExpect(cookie().httpOnly("__Host-refresh_token", true))
                .andExpect(cookie().secure("__Host-refresh_token", true))
                .andExpect(cookie().sameSite("__Host-refresh_token", "Strict"))
                .andExpect(cookie().path("__Host-refresh_token", "/"))
                .andExpect(cookie().domain("__Host-refresh_token", (String) null))
                .andExpect(cookie().maxAge("__Host-refresh_token", 60));
    }

    @Test
    void refresh_shouldReturn401InvalidRefreshToken_whenTokenIsRejected() throws Exception {
        when(authService.refresh(any())).thenThrow(new InvalidRefreshTokenException());

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("__Host-refresh_token", "bad-refresh")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/problems/invalid-refresh-token"))
                .andExpect(jsonPath("$.title").value("Invalid Refresh Token"))
                .andExpect(jsonPath("$.detail").value("Refresh token is invalid, expired, or revoked."));
    }

    @Test
    void refresh_shouldReturn401InvalidRefreshToken_withoutCallingTheService_whenCookieIsMissing() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/invalid-refresh-token"));

        verifyNoInteractions(authService);
    }
}
