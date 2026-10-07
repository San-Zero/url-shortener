package com.urlshortener.backend.infrastructure.persistence;

import java.time.LocalDate;

public interface DailyClickCountRow {

    LocalDate getClickDate();

    long getClickCount();
}
