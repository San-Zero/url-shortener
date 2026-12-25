package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.config.AccountLimitProperties;
import com.urlshortener.backend.application.config.AnonymousLinkProperties;
import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.UrlListResponse;
import com.urlshortener.backend.application.dto.UrlSummary;
import com.urlshortener.backend.domain.exception.AnonymousQuotaExhaustedException;
import com.urlshortener.backend.domain.exception.DailyLinkLimitReachedException;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.exception.LoginRequiredException;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlDeactivatedException;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.PageResult;
import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.AnonymousLinkQuota;
import com.urlshortener.backend.domain.port.UrlCache;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.util.Base62Encoder;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class UrlService {

    private static final Duration LINK_LIMIT_WINDOW = Duration.ofHours(24);

    private final UrlRepository urlRepository;
    private final UserService userService;
    private final UrlCache urlCache;
    private final Clock clock;
    private final AnonymousLinkProperties anonymousLinkProperties;
    private final AnonymousLinkQuota anonymousLinkQuota;
    private final AtomicLong anonymousQuotaRefusedCount = new AtomicLong();
    private final AccountLimitProperties accountLimitProperties;

    private static final Set<String> RESERVED = Set.of(
            "error",
            "actuator",
            "swagger-ui",
            "v3",
            "api",
            "admin",
            "login",
            "logout",
            "register",
            "health",
            "livez",
            "readyz",
            "metrics",
            "static",
            "assets",
            "docs");

    public UrlService(
            UrlRepository urlRepository,
            UserService userService,
            UrlCache urlCache,
            Clock clock,
            AnonymousLinkProperties anonymousLinkProperties,
            AnonymousLinkQuota anonymousLinkQuota,
            AccountLimitProperties accountLimitProperties) {
        this.urlRepository = urlRepository;
        this.userService = userService;
        this.urlCache = urlCache;
        this.clock = clock;
        this.anonymousLinkProperties = anonymousLinkProperties;
        this.anonymousLinkQuota = anonymousLinkQuota;
        this.accountLimitProperties = accountLimitProperties;
    }

    @Transactional
    public CreateUrlResponse generateShortUrl(CreateUrlRequest request, String email) {
        boolean isAnonymous = email == null;
        Long userId =
                isAnonymous ? null : userService.getAuthenticatedUser(email).getId();

        String alias =
                (request.getCustomAlias() == null || request.getCustomAlias().isBlank())
                        ? null
                        : request.getCustomAlias();

        if (isAnonymous && alias != null) {
            throw new LoginRequiredException("Custom alias requires login. Please log in to create a custom alias.");
        }

        if (alias != null && RESERVED.contains(alias)) {
            throw new InvalidAliasException("Alias " + alias + " is reserved and cannot be used");
        }

        if (alias != null && (urlRepository.existsByCustomAlias(alias) || urlRepository.existsByShortCode(alias))) {
            throw new DuplicateAliasException("Alias " + alias + " is already taken");
        }

        // 排在 alias 檢查之後：注定被拒絕的請求不扣額度；排在 nextId 之前：額度用完時被拒絕的請求不碰 DB
        // 只在第 1 次和每 1000 次 log，否則 log 的量由攻擊者決定
        if (isAnonymous && !anonymousLinkQuota.tryAcquire()) {
            long n = anonymousQuotaRefusedCount.incrementAndGet();
            if (n == 1 || n % 1000 == 0) {
                log.warn("Anonymous link quota exhausted, refused since startup: {}", n);
            }
            throw new AnonymousQuotaExhaustedException(
                    "Anonymous link creation has reached its limit for now. Please try again later.");
        }

        if (!isAnonymous) {
            userService.lockById(userId);
            requireDailyLinkQuota(userId);
        }

        long id = urlRepository.nextId();
        String shortCode = Base62Encoder.encode(id);

        // 跳過不能用的 code：保留字，以及「已經是某人 alias」的字串。
        // 不變式：同一個字串不可以指向兩個不同的 URL。short_code 與 custom_alias 各自 UNIQUE，跨欄沒有 DB constraint，
        //   所以兩條寫入路徑都要查「另一欄」：建 alias 時查 short_code（上方的 alias 檢查），產碼時查 custom_alias（這裡）。
        //   只守一側時，序列走到 Base62(386) = "go" 就會搶走既有的 alias "go"——redirect 先查 short_code，
        //   alias 會靜默地轉去陌生人的網址。由 GeneratedCodeAliasCollisionIntegrationTest 釘住。
        // ⚠️ 剩下的 race 是刻意接受的：「建立 alias V」與「序列剛好產生 V」同時進行時，READ COMMITTED 下
        //   雙方都看不到對方還沒 commit 的 INSERT → 兩筆都成功。這需要時間與值同時巧合、無法被刻意觸發，
        //   而且受害的 alias 擁有者第一次點就會發現。升級成 DB 登記表的時機：出現第三條寫入路徑，
        //   或偵測查詢（urls self-join）找到碰撞。決策見 docs/code-review-2026-10-16.md §F1 與 PROJECT-NOTES。
        // 同一列自己撞自己（alias = 自己的 short_code）擋不到——這列還沒 INSERT。無害：兩個字串指向同一列。
        while (isTaken(shortCode)) {
            id = urlRepository.nextId();
            shortCode = Base62Encoder.encode(id);
        }

        ZonedDateTime now = ZonedDateTime.now(clock);
        Url url = Url.builder()
                .id(id)
                .originalUrl(request.getOriginalUrl())
                .customAlias(alias)
                .userId(userId)
                .createdAt(now)
                .expiresAt(isAnonymous ? anonymousExpiresAt(now, request.getExpiresAt()) : request.getExpiresAt())
                .shortCode(shortCode)
                .build();

        Url result;
        try {
            result = urlRepository.save(url);
        } catch (DataIntegrityViolationException e) {
            if (alias != null) {
                throw new DuplicateAliasException("Alias " + alias + " is already taken", e);
            }
            throw e;
        }

        // 只記匿名：登入者的連結有 user_id。被檢舉時用 shortCode 找到這行的 requestId，再對到 nginx log 的 rid= 取得 IP
        // 每次都記：走到這裡的匿名請求都已通過 anonymousLinkQuota，總數有上限
        if (isAnonymous) {
            log.atInfo()
                    .setMessage("Anonymous link created")
                    .addKeyValue("shortCode", result.getShortCode())
                    .log();
        }

        return CreateUrlResponse.builder()
                .shortCode(result.getShortCode())
                .originalUrl(result.getOriginalUrl())
                .customAlias(result.getCustomAlias())
                .expiresAt(result.getExpiresAt())
                .build();
    }

    public Optional<Url> findByCodeIncludingExpired(String code) {
        return urlRepository.findByShortCode(code).or(() -> urlRepository.findByCustomAlias(code));
    }

    public Optional<RedirectTarget> resolveForRedirect(String code) {
        return urlCache.get(code).or(() -> findAndCache(code));
    }

    private Optional<RedirectTarget> findAndCache(String code) {
        return findByCodeIncludingExpired(code).map(url -> {
            if (!url.isActive()) {
                throw new UrlDeactivatedException("This url has been deactivated.");
            }
            if (url.isExpired()) {
                throw new UrlExpiredException("This url has expired.");
            }
            urlCache.set(code, url);
            return new RedirectTarget(url.getId(), url.getOriginalUrl());
        });
    }

    @Transactional(readOnly = true)
    public UrlListResponse listUrls(String email, PageQuery query) {
        Long userId = userService.getAuthenticatedUser(email).getId();
        PageResult<Url> result = urlRepository.findByUserId(userId, query);

        return new UrlListResponse(
                result.items().stream().map(UrlSummary::from).toList(),
                query.page(),
                query.size(),
                result.total(),
                (int) Math.ceilDiv(result.total(), query.size()));
    }

    // 不可加 @Transactional：evict 必須在 commit 之後。commit 之前 evict 的話，同時進來的 redirect
    // 會讀到還沒 commit 的舊值（is_active = true）再寫回 cache。save 自己帶交易，return 時已經 commit
    public void deactivate(String code, String requesterEmail) {
        Long requesterId = userService.getAuthenticatedUser(requesterEmail).getId();

        Url url = findByCodeIncludingExpired(code)
                .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + code));

        if (!url.isOwnedBy(requesterId)) {
            throw new UrlAccessDeniedException("You do not have permission to deactivate this URL.");
        }

        if (url.isActive()) {
            url.deactivate();
            urlRepository.save(url);
        }

        // 已經停用也照樣清：redirect 的 set 晚於上一次 evict 時，再停用一次就能修好
        urlCache.evict(url);
    }

    private boolean isTaken(String code) {
        return RESERVED.contains(code) || urlRepository.existsByCustomAlias(code);
    }

    private ZonedDateTime anonymousExpiresAt(ZonedDateTime now, ZonedDateTime requested) {
        ZonedDateTime latestAllowed = now.plus(anonymousLinkProperties.ttl());
        if (requested == null || requested.isAfter(latestAllowed)) {
            return latestAllowed;
        } else {
            return requested;
        }
    }

    private void requireDailyLinkQuota(Long userId) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        Optional<ZonedDateTime> nthNewest =
                urlRepository.findCreatedAtOfNthNewest(userId, accountLimitProperties.linksPerDay());

        if (nthNewest.isEmpty()) {
            return;
        }

        ZonedDateTime quotaResetAt = nthNewest.get().plus(LINK_LIMIT_WINDOW);

        if (quotaResetAt.isAfter(now)) {
            throw new DailyLinkLimitReachedException(
                    "You have reached the daily limit for creating links.", Duration.between(now, quotaResetAt));
        }
    }
}
