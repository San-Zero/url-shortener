-- =============================================
-- V1: Initial Schema
-- Creates: users, urls, click_events
-- =============================================

-- 1. users (no dependencies)
CREATE TABLE users
(
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 2. urls (depends on users)
CREATE TABLE urls
(
    id           BIGSERIAL PRIMARY KEY,
    short_code   VARCHAR(10)  NOT NULL UNIQUE,
    original_url TEXT         NOT NULL,
    custom_alias VARCHAR(50) UNIQUE,
    user_id      BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ,
    is_active    BOOLEAN      NOT NULL DEFAULT true
);

CREATE INDEX idx_urls_short_code ON urls (short_code);

-- 3. click_events (depends on urls)
CREATE TABLE click_events
(
    id         BIGSERIAL PRIMARY KEY,
    url_id     BIGINT      NOT NULL REFERENCES urls (id) ON DELETE CASCADE,
    clicked_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ip_address VARCHAR(45),
    user_agent TEXT,
    country    VARCHAR(100)
);

CREATE INDEX idx_click_events_url_id ON click_events (url_id);-- B-33 red test
