CREATE TABLE billing_account
(
    id         UUID PRIMARY KEY,
    patient_id UUID                        NOT NULL UNIQUE,
    opened_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    closed_at  TIMESTAMP(6) WITH TIME ZONE
);
