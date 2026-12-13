-- Every event and every reservation must belong to a user.
ALTER TABLE event ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE event ADD CONSTRAINT fk_event_owner FOREIGN KEY (owner_id) REFERENCES users (id);

ALTER TABLE reservation ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE reservation ADD CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES users (id);

-- Demo users. All passwords are Password123
INSERT INTO users (email, password_hash, created_at) VALUES
    ('admin@ticketing.com', '$2a$10$A5xKEcAXhNe6tM7ZtXPgWuZ8UtA6PDvAVap8tKtexkbHbFkUe3c7a', CURRENT_TIMESTAMP),
    ('organizer@ticketing.com', '$2a$10$VER9thnYrRFKjTYbafwYk.C9ApsPgFEohC6QwgdSNLUnI4HiP2G2O', CURRENT_TIMESTAMP),
    ('customer@ticketing.com', '$2a$10$kbNwZHDvjbilGatZdZSZYO3qtoT3Rp5KrDe1g4QRbVssU5Vli9s1K', CURRENT_TIMESTAMP);

INSERT INTO user_role (user_id, role) SELECT id, 'ADMIN' FROM users WHERE email = 'admin@ticketing.com';
INSERT INTO user_role (user_id, role) SELECT id, 'ORGANIZER' FROM users WHERE email = 'organizer@ticketing.com';
INSERT INTO user_role (user_id, role) SELECT id, 'CUSTOMER' FROM users WHERE email = 'customer@ticketing.com';