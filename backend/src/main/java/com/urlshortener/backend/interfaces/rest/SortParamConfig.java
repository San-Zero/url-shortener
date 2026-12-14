package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import java.util.Locale;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class SortParamConfig implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        // URL 用小寫（asc、created），enum 常數是大寫；Locale.ROOT：不依 JVM 語系轉大寫
        registry.addConverter(
                String.class, SortDirection.class, s -> SortDirection.valueOf(s.toUpperCase(Locale.ROOT)));
        registry.addConverter(String.class, SortField.class, s -> SortField.valueOf(s.toUpperCase(Locale.ROOT)));
    }
}
