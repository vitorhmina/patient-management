-- A copy of each patient's name and email, kept up to date from Kafka events
CREATE TABLE cached_patient
(
    id         UUID PRIMARY KEY,
    full_name  VARCHAR(255),
    email      VARCHAR(255),
    updated_at TIMESTAMP(6) WITH TIME ZONE,
    deleted_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE TABLE appointment
(
    id         UUID PRIMARY KEY,
    patient_id UUID         NOT NULL,
    start_time TIMESTAMP(6) NOT NULL,
    end_time   TIMESTAMP(6) NOT NULL,
    reason     VARCHAR(255) NOT NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT appointment_unique_patient_start UNIQUE (patient_id, start_time)
);
