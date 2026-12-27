-- Owner: Bahadır Kurt
-- Existing installations only. Fresh databases already have the nullable column.
SET @migration = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'password_hash'),
    'SELECT 1', 'ALTER TABLE users ADD COLUMN password_hash VARCHAR(255) NULL AFTER username'
);
PREPARE add_password FROM @migration;
EXECUTE add_password;
DEALLOCATE PREPARE add_password;
