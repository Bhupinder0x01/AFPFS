-- AFPFS demo data: fills ALL four tables (logs, versions, trash, settings) with 8+ rows each.
--
-- Run it with ONE command from the project folder:
--     mysql -u root < database/seed.sql
-- (installer version of MySQL on macOS:  /usr/local/mysql/bin/mysql -u root < database/seed.sql)
-- or in MySQL Workbench: File > Open SQL Script... > seed.sql > click the lightning bolt.
--
-- WARNING: it first EMPTIES the four AFPFS tables, so run it only when you want a clean demo.
-- The data is consistent with the app's virtual file system (mode 'vfs'), so afterwards these work:
--     versions /home/user/documents/notes.txt      restore /home/user/documents/notes.txt 3
--     trash                                         trash restore <id>
--     log     log --errors     log --imports --exports      config

CREATE DATABASE IF NOT EXISTS afpfs CHARACTER SET utf8mb4;
USE afpfs;
SET SQL_SAFE_UPDATES = 0;   -- Workbench blocks UPDATE without a key column otherwise

CREATE TABLE IF NOT EXISTS logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, ts BIGINT NOT NULL, mode VARCHAR(10), source VARCHAR(8),
    action VARCHAR(32) NOT NULL, path VARCHAR(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin,
    status VARCHAR(6) NOT NULL, message VARCHAR(2000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, mode VARCHAR(10) NOT NULL,
    path VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, version_no INT NOT NULL,
    content LONGBLOB, size BIGINT NOT NULL, saved_at BIGINT NOT NULL,
    INDEX idx_versions_lookup (mode, path, version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS settings (
    setting_key VARCHAR(100) PRIMARY KEY, setting_value VARCHAR(1000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS trash (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, batch_id VARCHAR(36) NOT NULL, mode VARCHAR(10) NOT NULL,
    original_path VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, name VARCHAR(255),
    is_dir BOOLEAN NOT NULL, is_root BOOLEAN NOT NULL, content LONGBLOB, size BIGINT NOT NULL,
    deleted_at BIGINT NOT NULL, INDEX idx_trash_batch (batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- start clean (also restarts the ids at 1)
TRUNCATE TABLE logs;
TRUNCATE TABLE versions;
TRUNCATE TABLE trash;
TRUNCATE TABLE settings;

SET @now = UNIX_TIMESTAMP() * 1000;   -- "now" in epoch milliseconds

-- ------------------------------------------------------------------ logs (14 rows)
INSERT INTO logs (ts, mode, source, action, path, status, message) VALUES
 (@now - 3600000, 'vfs',   'CLI', 'PWD',           NULL,                                    'OK',   NULL),
 (@now - 3540000, 'vfs',   'CLI', 'LS',            '/home/user',                            'OK',   NULL),
 (@now - 3480000, 'vfs',   'CLI', 'MKDIR',         '/home/user/projects/demo',              'OK',   NULL),
 (@now - 3420000, 'vfs',   'CLI', 'WRITE',         '/home/user/documents/notes.txt',        'OK',   NULL),
 (@now - 3360000, 'vfs',   'CLI', 'CAT',           '/home/user/documents/notes.txt',        'OK',   NULL),
 (@now - 3300000, 'vfs',   'CLI', 'CP',            '/home/user/documents/notes.txt',        'OK',   '-> /home/user/projects/notes-copy.txt'),
 (@now - 3240000, 'vfs',   'CLI', 'MV',            '/home/user/projects/notes-copy.txt',    'OK',   '-> /home/user/projects/notes-old.txt'),
 (@now - 3180000, 'vfs',   'CLI', 'RM',            '/home/user/documents/old-report.txt',   'OK',   NULL),
 (@now - 3120000, 'vfs',   'CLI', 'CAT',           '/home/user/documents/missing.txt',      'FAIL', 'File not found: missing.txt'),
 (@now - 3060000, 'vfs',   'CLI', 'IMPORT',        '/home/user/documents/report.pdf',       'OK',   'from /Users/demo/Desktop/report.pdf (48213 bytes)'),
 (@now - 3000000, 'vfs',   'CLI', 'EXPORT',        '/home/user/documents/notes.txt',        'OK',   'to /Users/demo/Desktop/notes.txt (96 bytes)'),
 (@now - 2940000, 'vfs',   'CLI', 'RESTORE',       '/home/user/documents/notes.txt',        'OK',   'version 3'),
 (@now - 2880000, 'local', 'CLI', 'MKDIR',         '/Users/demo/afpfs-demo',                'OK',   NULL),
 (@now - 2820000, 'local', 'CLI', 'RM',            '/Users/demo/afpfs-demo/temp.txt',       'FAIL', 'Path not found: temp.txt');

-- ------------------------------------------------------------------ versions (10 rows)
-- notes.txt: 8 saved versions; HelloWorld.java: 2 saved versions
INSERT INTO versions (mode, path, version_no, content, size, saved_at) VALUES
 ('vfs', '/home/user/documents/notes.txt', 1, 'notes v1: study OS file systems', 0, @now - 7200000),
 ('vfs', '/home/user/documents/notes.txt', 2, 'notes v2: study OS file systems, add FAT32 and NTFS', 0, @now - 6600000),
 ('vfs', '/home/user/documents/notes.txt', 3, 'notes v3: file systems + ext4 and APFS', 0, @now - 6000000),
 ('vfs', '/home/user/documents/notes.txt', 4, 'notes v4: practice Java NIO', 0, @now - 5400000),
 ('vfs', '/home/user/documents/notes.txt', 5, 'notes v5: practice Java NIO and OOP abstractions', 0, @now - 4800000),
 ('vfs', '/home/user/documents/notes.txt', 6, 'notes v6: write the CLI shell', 0, @now - 4200000),
 ('vfs', '/home/user/documents/notes.txt', 7, 'notes v7: add JDBC logging to MySQL', 0, @now - 3600000),
 ('vfs', '/home/user/documents/notes.txt', 8, 'notes v8: prepare the presentation', 0, @now - 3000000),
 ('vfs', '/home/user/projects/HelloWorld.java', 1, 'public class HelloWorld { }', 0, @now - 2400000),
 ('vfs', '/home/user/projects/HelloWorld.java', 2, 'public class HelloWorld { public static void main(String[] a) { } }', 0, @now - 1800000);
UPDATE versions SET size = LENGTH(content);

-- ------------------------------------------------------------------ trash (8 deleted items = 10 rows)
-- 7 deleted files + 1 deleted folder (archive/) that holds 2 files; folder rows share one batch_id
INSERT INTO trash (batch_id, mode, original_path, name, is_dir, is_root, content, size, deleted_at) VALUES
 ('demo-batch-01', 'vfs', '/home/user/documents/old-report.txt', 'old-report.txt', FALSE, TRUE,  'Old report: Q1 numbers', 0, @now - 3180000),
 ('demo-batch-02', 'vfs', '/home/user/documents/budget.csv',     'budget.csv',     FALSE, TRUE,  'item,cost\nbooks,40\ncoffee,12', 0, @now - 3000000),
 ('demo-batch-03', 'vfs', '/home/user/documents/todo.txt',       'todo.txt',       FALSE, TRUE,  '- finish JDBC demo\n- test trash restore', 0, @now - 2700000),
 ('demo-batch-04', 'vfs', '/home/user/documents/draft.md',       'draft.md',       FALSE, TRUE,  '# Draft\nWork in progress.', 0, @now - 2400000),
 ('demo-batch-05', 'vfs', '/home/user/documents/ideas.txt',      'ideas.txt',      FALSE, TRUE,  'ideas: versions, trash, logs, settings', 0, @now - 2100000),
 ('demo-batch-06', 'vfs', '/home/user/projects/Test.java',       'Test.java',      FALSE, TRUE,  'class Test { }', 0, @now - 1800000),
 ('demo-batch-07', 'vfs', '/home/user/projects/config.json',     'config.json',    FALSE, TRUE,  '{"theme":"dark","autosave":true}', 0, @now - 1500000),
 ('demo-batch-08', 'vfs', '/home/user/projects/archive',         'archive',        TRUE,  TRUE,  NULL, 0, @now - 1200000),
 ('demo-batch-08', 'vfs', '/home/user/projects/archive/a.txt',   'a.txt',          FALSE, FALSE, 'archived file A', 0, @now - 1200000),
 ('demo-batch-08', 'vfs', '/home/user/projects/archive/b.txt',   'b.txt',          FALSE, FALSE, 'archived file B', 0, @now - 1200000);
UPDATE trash SET size = LENGTH(content) WHERE is_dir = FALSE;
UPDATE trash r
  JOIN (SELECT batch_id, SUM(size) AS total FROM trash WHERE is_dir = FALSE GROUP BY batch_id) s
    ON s.batch_id = r.batch_id
   SET r.size = s.total
 WHERE r.is_dir = TRUE AND r.is_root = TRUE;

-- ------------------------------------------------------------------ settings (8 rows)
-- the first four are the keys the 'config' command knows; the other four are extra demo rows
INSERT INTO settings (setting_key, setting_value) VALUES
 ('mode',            'vfs'),
 ('last_dir.vfs',    '/home/user/documents'),
 ('last_dir.local',  '/tmp'),
 ('show_hidden',     'false'),
 ('demo.presenter',  'Your Name'),
 ('demo.course',     'Java and JDBC'),
 ('demo.database',   'MySQL 8'),
 ('demo.seeded_at',  NOW());

-- ------------------------------------------------------------------ summary
SELECT 'logs'     AS table_name, COUNT(*) AS `rows` FROM logs
UNION ALL SELECT 'versions', COUNT(*) FROM versions
UNION ALL SELECT 'trash',    COUNT(*) FROM trash
UNION ALL SELECT 'settings', COUNT(*) FROM settings;
