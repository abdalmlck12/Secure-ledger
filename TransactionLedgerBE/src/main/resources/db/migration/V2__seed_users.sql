CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO users (id, email, password) VALUES
                                                 (gen_random_uuid(), 'abd@example.com', crypt('Abd#2026pass', gen_salt('bf', 10))),
                                                 (gen_random_uuid(), 'bob@example.com',   crypt('Bob#2026pass',   gen_salt('bf', 10)));