package com.urlshortener.backend.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataClickEventRepository extends JpaRepository<ClickEventEntity, Long> {}
