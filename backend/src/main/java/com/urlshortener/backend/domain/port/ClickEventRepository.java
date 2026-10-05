package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.ClickEvent;

public interface ClickEventRepository {

    void save(ClickEvent event);
}
