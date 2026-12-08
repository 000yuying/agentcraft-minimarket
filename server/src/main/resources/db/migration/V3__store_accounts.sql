CREATE TABLE store_accounts (
 username VARCHAR(160) PRIMARY KEY,
 password_hash VARCHAR(100) NOT NULL,
 role VARCHAR(16) NOT NULL CHECK (role IN ('MANAGER', 'STAFF'))
);
