-- ============================================================================
-- AccessAble Mumbai - Least-Privilege Runtime User & Grants (MySQL 8.0)
-- Target schema: accessable_mumbai
-- IMPORTANT: Replace '<SET_STRONG_PASSWORD_LOCALLY>' before executing locally.
--            NEVER commit real passwords or .env to Git.
-- ============================================================================

CREATE USER IF NOT EXISTS 'accessable_app'@'localhost'
    IDENTIFIED WITH mysql_native_password BY '<SET_STRONG_PASSWORD_LOCALLY>';

REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'accessable_app'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE
    ON accessable_mumbai.*
    TO 'accessable_app'@'localhost';

FLUSH PRIVILEGES;

-- Verification queries (run as root or accessable_app):
-- SHOW GRANTS FOR 'accessable_app'@'localhost';
-- Expected:
--   GRANT USAGE ON *.* TO `accessable_app`@`localhost`
--   GRANT SELECT, INSERT, UPDATE, DELETE ON `accessable_mumbai`.* TO `accessable_app`@`localhost`
