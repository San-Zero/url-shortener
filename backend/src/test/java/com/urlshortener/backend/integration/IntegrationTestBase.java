package com.urlshortener.backend.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Testcontainers
@Import(IntegrationTestBase.FastPasswordEncoderConfig.class)
// rate-limit：整合測試刻意把八組 capacity 調大（refill 維持正式值）。
//   所有子類別共用一個 Spring context → 共用「一個」RateLimitFilter（bucket 存在它的 in-memory map），
//   而 MockMvc 的 IP 固定是 127.0.0.1 → 整個測試套件的請求都落在同一組 bucket。
//   SecurityRoutingIntegrationTest 的 @BeforeEach 每次執行都登入一次 → 用正式額度時，
//   幾次之後 setUp 就拿到 429（P3.5-03 實測：9 次執行紅 4 個，紅的是最後執行的那幾個）。
//   限流邏輯由 RateLimitFilterTest 負責（它自己 new properties，不讀這裡）；這裡只需要「整個套件用不完」。
@TestPropertySource(
        properties = {
            // 每個 context 各有一個連線池，共用同一個 PostgreSQL（上限 100）：不要一開始就把 10 條開滿
            "spring.datasource.hikari.minimum-idle=1",
            "jwt.secret=test-only-secret-not-for-production-0123456789",
            "rate-limit.login.capacity=50",
            "rate-limit.register.capacity=50",
            "rate-limit.refresh.capacity=50",
            "rate-limit.logout.capacity=50",
            "rate-limit.generate-short-code.capacity=50",
            "rate-limit.redirect.capacity=50",
            "rate-limit.anonymous-create.capacity=50",
            "rate-limit.anonymous-quota.capacity=50",
            "app.account-limits.links-per-day=50",
            "app.account-limits.new-accounts-per-day=1000",
            // 正式預設是關（B-17），但 6 個子類別透過 API 註冊帳號 → 共用 context 必須打開。
            // 代價：這個 context 看不到預設值 → 預設值由讀 yaml 的單元測試釘住，別在這裡測。
            "app.registration.enabled=true",
            // 正式預設是空清單；CorsIntegrationTest 需要一個允許的來源，其他測試不帶 Origin，不受影響
            "app.cors.allowed-origins=https://url-app.sanzero.me"
        })
abstract class IntegrationTestBase {

    @ServiceConnection
    static PostgreSQLContainer postgreSQLContainer = new PostgreSQLContainer("postgres:16");

    @ServiceConnection
    static GenericContainer<?> redisContainer = new GenericContainer<>("redis:7").withExposedPorts(6379);

    // Keep these containers alive until all tests are finished.
    // This is necessary because the containers are shared between all tests.
    static {
        postgreSQLContainer.start();
        redisContainer.start();
    }

    // 整合測試大量註冊、登入，正式強度 12 會讓整套測試多花約 25 秒 → 測試改用 BCrypt 的最低強度 4。
    // 正式的 bean 還在（名稱 passwordEncoder），強度由 PasswordEncoderStrengthIntegrationTest 檢查。
    @TestConfiguration(proxyBeanMethods = false)
    static class FastPasswordEncoderConfig {
        @Bean
        @Primary
        PasswordEncoder fastPasswordEncoder() {
            return new BCryptPasswordEncoder(4);
        }
    }
}
