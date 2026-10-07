package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.ClickEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

public interface ClickEventRepository {

    void save(ClickEvent event);

    long countByUrlId(Long urlId);

    Map<LocalDate, Long> countByUrlIdGroupByDate(Long urlId, Instant from);
}
