-- GET /api/urls：WHERE user_id = ? ORDER BY id DESC|ASC LIMIT ?，以及 Page 的 count(*)。
-- 等值欄位在前、排序欄位在後；B-tree 兩個方向都能走，ASC 不用另建。
-- 也給外鍵 ON DELETE SET NULL 用（PostgreSQL 不會替外鍵自動建 index）。
CREATE INDEX idx_urls_user_id_id ON urls (user_id, id);
