package com.urlshortener.backend.infrastructure.security;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.google.common.net.InetAddresses;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.caffeine.Bucket4jCaffeine;
import io.github.bucket4j.caffeine.CaffeineProxyManager;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

// 刻意不加 @Component：Filter 型別的 bean 會被 Spring Boot 自動註冊到 servlet container（url pattern /*），
// 形成第二個進入點。本 filter 只由 SecurityConfig 以 new 建立，僅存在於 security filter chain 中。
public class RateLimitFilter extends OncePerRequestFilter {

    // 約 274 B／筆 → 10 萬筆 ≈ 27 MB。滿了 Caffeine 會踢掉較少用的 bucket（等於給它新額度），要 /49 等級的攻擊者才撐得滿
    private static final long MAX_BUCKETS = 100_000;
    // 補滿後再留幾秒，避免剛補滿就被刪、下一個請求又要重建（Bucket4j 文件建議至少幾秒）
    private static final Duration KEEP_AFTER_REFILL = Duration.ofSeconds(10);

    private record Policy(String name, RequestMatcher matcher, BucketConfiguration configuration) {}

    private final List<Policy> policies;

    // B-02 會換成 Redis 版 ProxyManager；Redis 故障時退回這個 Caffeine 版（已決定），所以到時別把 Caffeine 刪掉
    private final ProxyManager<String> buckets;

    private final ProblemDetailResponseWriter problemWriter;

    public RateLimitFilter(RateLimitProperties rateLimitProperties, ProblemDetailResponseWriter problemWriter) {
        PathPatternRequestMatcher createUrl =
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/urls");

        PathPatternRequestMatcher refresh =
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/refresh");

        this.policies = List.of(
                new Policy(
                        "login",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login"),
                        toConfiguration(rateLimitProperties.login())),
                new Policy(
                        "register",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/register"),
                        toConfiguration(rateLimitProperties.register())),
                // 沒帶 refresh cookie 時 AuthController 在呼叫 service 前就回 401、不碰資料庫，所以不扣令牌。
                //   只有「完全沒有這個 cookie」才不扣（空白值照扣），而且要和 @CookieValue 一樣用 WebUtils.getCookie：
                //   這裡判定沒有、controller 卻讀得到時，帶假 cookie 的 refresh 每次查資料庫都不受限流，沒有測試會紅。
                new Policy(
                        "refresh",
                        request -> refresh.matches(request)
                                && WebUtils.getCookie(request, RefreshTokenCookie.NAME) != null,
                        toConfiguration(rateLimitProperties.refresh())),
                new Policy(
                        "logout",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/logout"),
                        toConfiguration(rateLimitProperties.logout())),
                // 匿名＝沒帶 Authorization header，和 SecurityConfig 的授權規則是同一個定義，兩邊要一起改。
                //   只改一邊（例如授權改成「沒有有效 token 就算匿名」），帶垃圾 header 的請求會用 generate-short-code
                //   的寬額度，又被當成匿名放行。由 AnonymousRateLimitIntegrationTest 釘住。
                // 必須排在 generate-short-code 前面：下面用 findFirst 選 policy，排在後面永遠選不到，而且不會報錯。
                new Policy(
                        "anonymous-create",
                        request -> createUrl.matches(request) && request.getHeader(HttpHeaders.AUTHORIZATION) == null,
                        toConfiguration(rateLimitProperties.anonymousCreate())),
                new Policy("generate-short-code", createUrl, toConfiguration(rateLimitProperties.generateShortCode())),
                new Policy(
                        "redirect",
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/{shortCode}"),
                        toConfiguration(rateLimitProperties.redirect())));

        this.buckets = inMemoryBuckets(Ticker.systemTicker(), TimeMeter.SYSTEM_MILLISECONDS);
        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 在 nginx 後面時，Tomcat（forward-headers-strategy: native）已把 getRemoteAddr() 換成真實 client IP，
        //   只信任私有網段傳來的 X-Forwarded-For。不要在這裡自己讀 XFF：任何人都能偽造它來繞過限流，並讓 bucket 數量暴增（撐滿上限後限流就變鬆）
        String clientKey = clientKey(request.getRemoteAddr());

        Policy policy = policies.stream()
                .filter(p -> p.matcher().matches(request))
                .findFirst()
                .orElseThrow(
                        () -> new IllegalStateException("No matching policy for request: " + request.getRequestURI()));

        ConsumptionProbe cp = buckets.builder()
                .build(policy.name() + ":" + clientKey, policy::configuration)
                .tryConsumeAndReturnRemaining(1);

        if (cp.isConsumed()) {
            filterChain.doFilter(request, response);
        } else {
            problemWriter.tooManyRequests(request, response, toRetryAfterSeconds(cp.getNanosToWaitForRefill()));
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return policies.stream().noneMatch(p -> p.matcher().matches(request));
    }

    private static BucketConfiguration toConfiguration(RateLimitProperties.Limit limit) {
        return BucketConfiguration.builder()
                .addLimit(l -> l.capacity(limit.capacity()).refillGreedy(limit.refillToken(), limit.refillPeriod()))
                .build();
    }

    static CaffeineProxyManager<String> inMemoryBuckets(Ticker ticker, TimeMeter clock) {
        return Bucket4jCaffeine.<String>builderFor(
                        Caffeine.newBuilder().maximumSize(MAX_BUCKETS).ticker(ticker))
                .expirationAfterWrite(
                        ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(KEEP_AFTER_REFILL))
                .clientClock(clock)
                .build();
    }

    // Retry-After 是「至少等多久」→ 往上取整（與 RedisCacheService 的 TTL 相反）；
    // Bucket4j 被拒絕時也可能回 0 ns，所以下限 1，避免送出 Retry-After: 0
    static long toRetryAfterSeconds(long nanos) {
        return Math.max(1, Math.ceilDiv(nanos, 1_000_000_000));
    }

    // 限流 key 要近似「一個人」：IPv4 用完整位址（/32）；IPv6 用 /64——一台 VPS 常拿到整個 /64，用完整位址的話換一個位址就是新額度。
    // 解析失敗代表 proxy 設定壞了 → 丟例外（fail closed）。別退回拿原字串當 key：任意字串都會長出新的 bucket
    static String clientKey(String remoteAddr) {
        try {
            // 只解析、不查名稱；換成 InetAddress.getByName 的話，非字面值會在請求執行緒上觸發 DNS 查詢
            InetAddress address = InetAddresses.forString(remoteAddr);
            // IPv4-mapped（::ffff:a.b.c.d）也會解析成 Inet4Address；改用「字串含 ':'」判斷會把它們全部併成 ::/64
            if (address instanceof Inet4Address) {
                // 不是 getHostName：它會做反向 DNS 查詢，而查多久由 IP 的擁有者決定（ArchitectureTest 有規則擋這類呼叫）
                return address.getHostAddress();
            }

            byte[] bytes = address.getAddress();
            Arrays.fill(bytes, 8, bytes.length, (byte) 0); // 只留前 8 個位元組 = 64 位元

            return InetAddresses.toAddrString(InetAddress.getByAddress(bytes)) + "/64";
        } catch (IllegalArgumentException | UnknownHostException e) {
            throw new IllegalStateException("Remote address is not an IP literal: " + remoteAddr, e);
        }
    }
}
