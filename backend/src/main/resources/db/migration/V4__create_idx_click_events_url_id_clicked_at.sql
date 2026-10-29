-- 7 天統計查詢（url_id = ? AND clicked_at >= ?）：等值欄在前、範圍欄在後，掃描量 ∝ 該 URL 近 7 天點擊而非全歷史。
CREATE INDEX idx_click_events_url_id_clicked_at ON click_events (url_id, clicked_at);

-- 由上面索引的前綴 (url_id) 接手。⚠️ FK 的 ON DELETE CASCADE 與 countByUrlId 都靠這個前綴：
-- 日後要刪上面的索引，必須先補回 (url_id) 索引（PostgreSQL 不會自動替 FK 建索引）。
DROP INDEX idx_click_events_url_id;