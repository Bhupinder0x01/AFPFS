-- Queries to run in MySQL Workbench during the presentation to SHOW what the CLI stored.
-- Run one at a time: put the cursor on the query and press Cmd+Enter (macOS) / Ctrl+Enter.
USE afpfs;

SHOW TABLES;

-- Activity log (newest first), time converted to a readable date
SELECT id, FROM_UNIXTIME(ts DIV 1000) AS time, mode, source, action, path, status, message
FROM logs ORDER BY id DESC LIMIT 30;

-- Only failures
SELECT id, FROM_UNIXTIME(ts DIV 1000) AS time, action, path, message FROM logs WHERE status = 'FAIL';

-- How many times each action was used
SELECT action, COUNT(*) AS times FROM logs GROUP BY action ORDER BY times DESC;

-- Imports and exports (upload / download)
SELECT FROM_UNIXTIME(ts DIV 1000) AS time, action, path, message FROM logs WHERE action IN ('IMPORT','EXPORT');

-- Saved versions of files (the content itself is a BLOB; CAST shows it as text)
SELECT id, mode, path, version_no, size, FROM_UNIXTIME(saved_at DIV 1000) AS saved_at,
       CAST(content AS CHAR) AS content_text
FROM versions ORDER BY path, version_no DESC;

-- Recycle bin (top-level items only)
SELECT id, mode, original_path, IF(is_dir,'dir','file') AS type, size, FROM_UNIXTIME(deleted_at DIV 1000) AS deleted_at
FROM trash WHERE is_root = TRUE ORDER BY id;

-- Everything inside the bin, folders expanded
SELECT id, batch_id, original_path, is_dir, is_root, size FROM trash ORDER BY id;

-- Remembered settings
SELECT * FROM settings;

-- Start from a clean slate before a demo (careful: deletes data)
-- TRUNCATE TABLE logs; TRUNCATE TABLE versions; TRUNCATE TABLE trash; TRUNCATE TABLE settings;
