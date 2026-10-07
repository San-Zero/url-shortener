package com.urlshortener.backend.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataClickEventRepository extends JpaRepository<ClickEventEntity, Long> {

    long countByUrlId(Long urlId);

    @Query(value = """
                    SELECT (ce.clicked_at AT TIME ZONE 'UTC')::date AS "clickDate", COUNT(*) AS "clickCount"
                    FROM click_events AS ce
                    WHERE ce.url_id = :urlId AND ce.clicked_at >= :from
                    GROUP BY "clickDate"
                    ORDER BY "clickDate"
            """, nativeQuery = true)
    List<DailyClickCountRow> countByUrlIdGroupByDate(Long urlId, Instant from);
}
