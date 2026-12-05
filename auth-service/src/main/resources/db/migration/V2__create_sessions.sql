-- One row per login. Access tokens carry the session's id, so logging out stops them working straight away.
CREATE TABLE user_session
(
    id         UUID PRIMARY KEY,
    user_id    UUID                        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP(6) WITH TIME ZONE
);

-- Only a SHA-256 hash of each refresh token is stored, so a copy of the database can't be used to log in.
-- Each token works once. Using one twice means it was copied, and ends its session.
CREATE TABLE refresh_token
(
    token_hash VARCHAR(64) PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES user_session (id) ON DELETE CASCADE,
    used_at    TIMESTAMP(6) WITH TIME ZONE
);

CREATE INDEX refresh_token_session_id ON refresh_token (session_id);
