package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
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
