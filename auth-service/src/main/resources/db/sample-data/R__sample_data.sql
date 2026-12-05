-- Sample data for trying the system. Only loaded when db/sample-data is in spring.flyway.locations.
-- Flyway runs it again whenever this file changes, so every insert skips rows that already exist.

-- Insert the user if no existing user with the same id or email exists
INSERT INTO users (id, email, password, role)
SELECT '223e4567-e89b-12d3-a456-426614174006', 'testuser@test.com',
       '$2b$12$7hoRZfJrRKD2nIm2vHLs7OBETy.LWenXXMLKf99W8M4PUwO6KB7fu', 'ADMIN'
    WHERE NOT EXISTS (
    SELECT 1
    FROM users
    WHERE id = '223e4567-e89b-12d3-a456-426614174006'
       OR email = 'testuser@test.com'
);

-- A user without admin rights, with the same password
INSERT INTO users (id, email, password, role)
SELECT '223e4567-e89b-12d3-a456-426614174007', 'receptionist@test.com',
       '$2b$12$7hoRZfJrRKD2nIm2vHLs7OBETy.LWenXXMLKf99W8M4PUwO6KB7fu', 'USER'
WHERE NOT EXISTS (
    SELECT 1 FROM users WHERE email = 'receptionist@test.com'
);
