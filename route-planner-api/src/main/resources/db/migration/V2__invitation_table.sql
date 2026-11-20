CREATE TYPE invitation_status AS ENUM ('pending', 'accepted', 'declined', 'revoked');

CREATE TABLE company_invitations (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company_id  bigint      NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    email       citext      NOT NULL,                 -- citext: Bob@X.com = bob@x.com
    role        member_role NOT NULL,                 -- what they become on accepting
    token_hash  text        NOT NULL UNIQUE,          -- for the email link; hashed like refresh tokens
    status      invitation_status NOT NULL DEFAULT 'pending',
    invited_by  bigint      NOT NULL REFERENCES users (id),
    expires_at  timestamptz NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    answered_at timestamptz
);
-- At most one open invitation per email per company; old answered ones stay as history
CREATE UNIQUE INDEX company_invitations_one_pending
    ON company_invitations (company_id, email) WHERE status = 'pending';
CREATE INDEX company_invitations_email_idx ON company_invitations (email) WHERE status = 'pending';
