UPDATE users SET email = lower(email) WHERE email <> lower(email);

CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));
