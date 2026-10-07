package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.dto.UrlStatsResponse;
import com.urlshortener.backend.application.dto.UrlStatsResponse.DailyClicks;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private static final int WINDOW_DAYS = 7;

    private final ClickEventRepository clickEventRepository;
    private final Clock clock;
    private final UrlService urlService;
    private final UserRepository userRepository;

    public AnalyticsService(
            ClickEventRepository clickEventRepository,
            Clock clock,
            UrlService urlService,
            UserRepository userRepository) {
        this.clickEventRepository = clickEventRepository;
        this.clock = clock;
        this.urlService = urlService;
        this.userRepository = userRepository;
    }

    // 交易的用意：讓下面兩條查詢（總數、每日）看到「同一張快照」，回應裡的數字才不會自相矛盾。
    //   PostgreSQL 預設 READ COMMITTED：每條 SQL 各自看「執行當下」已 commit 的資料。
    //   背景執行緒（@Async ClickService.record）隨時在寫入點擊 → 兩條查詢之間剛好多寫進一筆，
    //   就會出現「總數 10、近 7 天加總 11」—— 全部歷史比其中 7 天還少，邏輯上不可能。
    //   REPEATABLE READ：交易內第一條 SQL 執行時拍快照，之後的 SQL 都看同一張 → 兩個數字一起「慢一點點」，但一定一致。
    // 只寫 readOnly = true 不夠：隔離等級仍是 READ COMMITTED。readOnly 只讓 Hibernate 不 flush、不留 dirty-check 快照。
    // 代價：唯讀交易在 REPEATABLE READ 下不會遇到序列化失敗（那只發生在並行更新同一筆資料時），只是多持有快照幾毫秒。
    // 取捨：延遲（剛點的那一下還沒出現）是 best-effort 統計可以接受的；自相矛盾不行 —— 使用者會因此不再信任整個統計功能。
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public UrlStatsResponse getUrlStats(String code, String requesterEmail) {
        Url url = urlService
                .findByCodeIncludingExpired(code)
                .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + code));

        User requester = userRepository
                .findByEmail(requesterEmail)
                .orElseThrow(
                        () -> new UrlAccessDeniedException("You do not have permission to view stats for this URL"));

        if (!url.isOwnedBy(requester.getId())) {
            throw new UrlAccessDeniedException("You do not have permission to view stats for this URL");
        }

        // 今天（UTC）：只取 clock 的時間點，時區由 service 明寫
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);

        // 範圍起點：含今天共 7 天
        LocalDate firstDay = today.minusDays(WINDOW_DAYS - 1);

        // 轉成時間點交給 port（主題 3、Instant 那個 bug）
        Instant from = firstDay.atStartOfDay(ZoneOffset.UTC).toInstant();

        long total = clickEventRepository.countByUrlId(url.getId());
        Map<LocalDate, Long> counts = clickEventRepository.countByUrlIdGroupByDate(url.getId(), from);

        // 補零：datesUntil 的終點不包含，所以要 +1
        List<DailyClicks> daily = firstDay.datesUntil(today.plusDays(1))
                .map(date -> new DailyClicks(date, counts.getOrDefault(date, 0L)))
                .toList();

        return new UrlStatsResponse(total, daily);
    }
}
