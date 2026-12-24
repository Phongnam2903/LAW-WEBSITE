-- Database of the backend's `test` profile. The user name matches DB_USERNAME's default.
CREATE DATABASE IF NOT EXISTS lawfirm_test;
GRANT ALL PRIVILEGES ON lawfirm_test.* TO 'lawfirm'@'%';
