package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaClickEventRepositoryAdapter implements ClickEventRepository {

    private final SpringDataClickEventRepository springDataClickEventRepository;

    @Override
    public void save(ClickEvent event) {
        ClickEventEntity entity = toEntity(event);
        springDataClickEventRepository.save(entity);
    }

    @Override
    public long countByUrlId(Long urlId) {
        return springDataClickEventRepository.countByUrlId(urlId);
    }

    @Override
    public Map<LocalDate, Long> countByUrlIdGroupByDate(Long urlId, Instant from) {
        List<DailyClickCountRow> dailyClickCount = springDataClickEventRepository.countByUrlIdGroupByDate(urlId, from);
        return dailyClickCount.stream()
                .collect(Collectors.toMap(DailyClickCountRow::getClickDate, DailyClickCountRow::getClickCount));
    }

    private ClickEventEntity toEntity(ClickEvent event) {
        return ClickEventEntity.builder()
                .id(event.getId())
                .urlId(event.getUrlId())
                .clickedAt(event.getClickedAt())
                .ipAddress(event.getIpAddress())
                .userAgent(event.getUserAgent())
                .country(event.getCountry())
                .build();
    }
}
