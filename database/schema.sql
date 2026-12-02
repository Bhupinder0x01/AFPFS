-- AFPFS database schema (MySQL 8+).
-- AFPFS creates all of this automatically the first time it connects, so running this file is OPTIONAL.
-- Use it from MySQL Workbench if you want to create / show the tables by hand before the demo:
--   File > Open SQL Script... > pick this file > click the lightning bolt.

CREATE DATABASE IF NOT EXISTS afpfs CHARACTER SET utf8mb4;
USE afpfs;

-- 1. Activity log: every command, import, export and error
CREATE TABLE IF NOT EXISTS logs (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    ts      BIGINT NOT NULL,                                          -- time in epoch milliseconds
    mode    VARCHAR(10),                                              -- vfs | local
    source  VARCHAR(8),                                               -- CLI
    action  VARCHAR(32) NOT NULL,                                     -- MKDIR, WRITE, DELETE, IMPORT, EXPORT ...
    path    VARCHAR(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin,
    status  VARCHAR(6) NOT NULL,                                      -- OK | FAIL
    message VARCHAR(2000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. File versions: old content of a file each time it is overwritten (newest 10 kept)
CREATE TABLE IF NOT EXISTS versions (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    mode       VARCHAR(10) NOT NULL,
    path       VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    version_no INT NOT NULL,
    content    LONGBLOB,
    size       BIGINT NOT NULL,
    saved_at   BIGINT NOT NULL,
    INDEX idx_versions_lookup (mode, path, version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. Settings: small key/value store (last mode, last folder, show_hidden)
CREATE TABLE IF NOT EXISTS settings (
    setting_key   VARCHAR(100) PRIMARY KEY,
    setting_value VARCHAR(1000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. Trash (recycle bin): one row per deleted file; a deleted folder becomes several rows sharing a batch_id
CREATE TABLE IF NOT EXISTS trash (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id      VARCHAR(36) NOT NULL,
    mode          VARCHAR(10) NOT NULL,
    original_path VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    name          VARCHAR(255),
    is_dir        BOOLEAN NOT NULL,
    is_root       BOOLEAN NOT NULL,
    content       LONGBLOB,
    size          BIGINT NOT NULL,
    deleted_at    BIGINT NOT NULL,
    INDEX idx_trash_batch (batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
