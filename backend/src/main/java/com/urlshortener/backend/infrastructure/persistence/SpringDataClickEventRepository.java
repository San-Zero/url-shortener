package com.urlshortener.backend.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataClickEventRepository extends JpaRepository<ClickEventEntity, Long> {

    // 不用衍生查詢：它產生 count(id)，索引 (url_id, clicked_at) 沒有 id，點擊多時會讀整張表
    @Query(value = "SELECT count(*) FROM click_events WHERE url_id = :urlId", nativeQuery = true)
    long countByUrlId(Long urlId);

    // ⚠️ 'UTC' 必須與 AnalyticsService.TIMEZONE 一致：service 用那個常數算視窗起點、填回應的 timezone 標籤，
    //    這裡用 'UTC' 切天 —— 只改一邊，回應就會「用 A 切天、標示成 B」。
    //    ClickEventRepositoryIntegrationTest 強制非 UTC 的 session 時區，釘住這裡確實以 UTC 切天。
    @Query(value = """
                    SELECT (ce.clicked_at AT TIME ZONE 'UTC')::date AS "clickDate", COUNT(*) AS "clickCount"
                    FROM click_events AS ce
                    WHERE ce.url_id = :urlId AND ce.clicked_at >= :from
                    GROUP BY "clickDate"
                    ORDER BY "clickDate"
            """, nativeQuery = true)
    List<DailyClickCountRow> countByUrlIdGroupByDate(Long urlId, Instant from);
}
