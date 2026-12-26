-- Run once as the MySQL root user. Use the same password in .env.
CREATE DATABASE IF NOT EXISTS krikbuzz CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'krikbuzz'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON krikbuzz.* TO 'krikbuzz'@'localhost';
FLUSH PRIVILEGES;
-- Tables, keys and indexes are created by Hibernate on first start.
