CREATE EXTENSION IF NOT EXISTS pgcrypto;


INSERT INTO transactions
    (id, user_id, idempotency_key, amount, currency, description, counterparty_iban, created_at)
SELECT gen_random_uuid(), u.id,
       '10000000-0000-0000-0000-000000000001'::uuid,
       125.50, 'EUR', 'Grocery shopping', 'DE89370400440532013000',
       TIMESTAMPTZ '2026-11-20 10:30:00+00'
FROM users u
WHERE u.email = 'abd@example.com'
ON CONFLICT (user_id, idempotency_key) DO NOTHING;

INSERT INTO transactions
    (id, user_id, idempotency_key, amount, currency, description, counterparty_iban, created_at)
SELECT gen_random_uuid(), u.id,
       '10000000-0000-0000-0000-000000000002'::uuid,
       89.99, 'EUR', 'Monthly internet bill', 'NL91ABNA0417164300',
       TIMESTAMPTZ '2026-11-21 14:15:00+00'
FROM users u
WHERE u.email = 'abd@example.com'
ON CONFLICT (user_id, idempotency_key) DO NOTHING;

INSERT INTO transactions
    (id, user_id, idempotency_key, amount, currency, description, counterparty_iban, created_at)
SELECT gen_random_uuid(), u.id,
       '10000000-0000-0000-0000-000000000003'::uuid,
       240.00, 'USD', 'Freelance payment', 'GB29NWBK60161331926819',
       TIMESTAMPTZ '2026-11-22 09:00:00+00'
FROM users u
WHERE u.email = 'abd@example.com'
ON CONFLICT (user_id, idempotency_key) DO NOTHING;

INSERT INTO transactions
    (id, user_id, idempotency_key, amount, currency, description, counterparty_iban, created_at)
SELECT gen_random_uuid(), u.id,
       '20000000-0000-0000-0000-000000000001'::uuid,
       49.95, 'EUR', 'Office supplies', 'FR1420041010050500013M02606',
       TIMESTAMPTZ '2026-11-23 16:45:00+00'
FROM users u
WHERE u.email = 'bob@example.com'
ON CONFLICT (user_id, idempotency_key) DO NOTHING;

INSERT INTO transactions
    (id, user_id, idempotency_key, amount, currency, description, counterparty_iban, created_at)
SELECT gen_random_uuid(), u.id,
       '20000000-0000-0000-0000-000000000002'::uuid,
       72.40, 'EUR', 'Restaurant dinner', 'ES9121000418450200051332',
       TIMESTAMPTZ '2026-11-24 20:10:00+00'
FROM users u
WHERE u.email = 'bob@example.com'
ON CONFLICT (user_id, idempotency_key) DO NOTHING;

