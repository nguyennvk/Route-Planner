-- Which Terms of Service / Privacy Policy version each user agreed to at sign-up, and when.
-- Proof of acceptance is what makes the terms enforceable. Null for accounts created before this existed.
ALTER TABLE users
    ADD COLUMN terms_version     text,
    ADD COLUMN terms_accepted_at timestamptz;
