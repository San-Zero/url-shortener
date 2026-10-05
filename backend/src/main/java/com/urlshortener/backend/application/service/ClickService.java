package com.urlshortener.backend.application.service;

import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import java.time.ZonedDateTime;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class ClickService {

    private final ClickEventRepository clickEventRepository;

    public ClickService(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    @Async
    public void record(Long urlId, ZonedDateTime clickedAt, String ipAddress, String userAgent) {
        ClickEvent clickEvent = ClickEvent.builder()
                .id(null)
                .urlId(urlId)
                .clickedAt(clickedAt)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .country(null)
                .build();
        clickEventRepository.save(clickEvent);
    }
}
