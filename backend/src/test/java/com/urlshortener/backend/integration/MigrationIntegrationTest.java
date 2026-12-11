package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

public class MigrationIntegrationTest extends IntegrationTestBase {

    @Autowired
    JdbcTemplate jdbcTemplate;

    // 守兩件事：7 天統計查詢（url_id = ? AND clicked_at >= ?），以及 FK ON DELETE CASCADE 要用的 url_id 前綴
    // （PostgreSQL 不會替 FK 自動建索引）。比對定義而非名稱：改名不該紅，欄位順序寫反要紅。
    @Test
    public void clickEvents_shouldHaveIndexOnUrlIdThenClickedAt() {
        String sql = "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'click_events'";
        List<String> result = jdbcTemplate.queryForList(sql, String.class);

        // anySatisfy 而非 allSatisfy：表名打錯得到空 list 時要紅，allSatisfy 會空真通過。
        assertThat(result).anySatisfy(def -> assertThat(def).endsWith("USING btree (url_id, clicked_at)"));
    }

    @Test
    public void refreshTokens_shouldHaveSeparateIndexesOnFamilyIdAndUserId() {
        String sql = "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'refresh_tokens'";
        List<String> result = jdbcTemplate.queryForList(sql, String.class);

        assertThat(result).anySatisfy(def -> assertThat(def).endsWith("USING btree (family_id)"));
        assertThat(result).anySatisfy(def -> assertThat(def).endsWith("USING btree (user_id)"));
    }

    // 守 GET /api/urls 的 WHERE user_id = ? ORDER BY id 與 count(*)，也給外鍵 ON DELETE SET NULL 用
    // （PostgreSQL 不會替外鍵自動建 index）。比對定義：欄位順序寫反要紅。
    @Test
    public void urls_shouldHaveIndexOnUserIdThenId() {
        String sql = "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'urls'";
        List<String> result = jdbcTemplate.queryForList(sql, String.class);

        assertThat(result).anySatisfy(def -> assertThat(def).endsWith("USING btree (user_id, id)"));
    }
}
