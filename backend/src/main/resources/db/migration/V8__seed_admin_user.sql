-- Default admin account for local/demo use.
-- Email: admin@finledger.com  Password: Admin@123
-- Hash below was generated and verified against this exact password - CHANGE before any real deployment.
INSERT INTO users (name, email, password_hash, role)
VALUES ('System Admin', 'admin@finledger.com', '$2b$10$bWH966fJSi9qZZxL//G0Aur.tEvh1lGxCX9H7FwdweQToFSEn7Hs.', 'ROLE_ADMIN');
