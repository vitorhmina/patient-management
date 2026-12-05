-- One row per patient, so an event that arrives twice is counted once
CREATE TABLE patient_registration
(
    patient_id    UUID PRIMARY KEY,
    registered_on DATE NOT NULL
);
