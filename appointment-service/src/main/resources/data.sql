CREATE TABLE IF NOT EXISTS cached_patient(
    id UUID PRIMARY KEY,
    full_name TEXT,
    email TEXT,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS appointment(
    id UUID PRIMARY KEY,
    patient_id UUID,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    reason TEXT,
    version BIGINT DEFAULT 0 NOT NULL
);

INSERT INTO cached_patient(id, full_name, email, updated_at)
SELECT
    '123e4567-e89b-12d3-a456-426614174000',
    'John Doe',
    'john.doe@example.com',
    '2025-05-19 09:00:00'
WHERE NOT EXISTS (
    SELECT 1 FROM cached_patient WHERE id = '123e4567-e89b-12d3-a456-426614174000'
);

-- The other sample patients of the patient service
INSERT INTO cached_patient(id, full_name, email, updated_at)
VALUES
    ('123e4567-e89b-12d3-a456-426614174001', 'Jane Smith', 'jane.smith@example.com', '2025-05-19 09:00:00'),
    ('123e4567-e89b-12d3-a456-426614174002', 'Alice Johnson', 'alice.johnson@example.com', '2025-05-19 09:00:00'),
    ('123e4567-e89b-12d3-a456-426614174003', 'Bob Brown', 'bob.brown@example.com', '2025-05-19 09:00:00'),
    ('123e4567-e89b-12d3-a456-426614174004', 'Emily Davis', 'emily.davis@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174005', 'Michael Green', 'michael.green@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174006', 'Sarah Taylor', 'sarah.taylor@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174007', 'David Wilson', 'david.wilson@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174008', 'Laura White', 'laura.white@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174009', 'James Harris', 'james.harris@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174010', 'Emma Moore', 'emma.moore@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174011', 'Ethan Martinez', 'ethan.martinez@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174012', 'Sophia Clark', 'sophia.clark@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174013', 'Daniel Lewis', 'daniel.lewis@example.com', '2025-05-19 09:00:00'),
    ('223e4567-e89b-12d3-a456-426614174014', 'Isabella Walker', 'isabella.walker@example.com', '2025-05-19 09:00:00')
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointment(id, patient_id, start_time, end_time, reason, version)
SELECT
    '11111111-1111-1111-1111-111111111111',
    '123e4567-e89b-12d3-a456-426614174000',
    '2025-05-20 10:00:00',
    '2025-05-20 10:30:00',
    'Initial Consultation',
    0
WHERE NOT EXISTS (
    SELECT 1 FROM appointment WHERE id = '11111111-1111-1111-1111-111111111111'
);


INSERT INTO appointment(id, patient_id, start_time, end_time, reason, version)
SELECT
    '22222222-2222-2222-2222-222222222222',
    '123e4567-e89b-12d3-a456-426614174000',
    '2025-05-21 14:00:00',
    '2025-05-21 14:45:00',
    'Follow-up Consultation',
    0
WHERE NOT EXISTS (
    SELECT 1 FROM appointment WHERE id = '22222222-2222-2222-2222-222222222222'
);

ALTER TABLE appointment DROP CONSTRAINT IF EXISTS appointment_unique_patient_start;
ALTER TABLE appointment ADD CONSTRAINT appointment_unique_patient_start UNIQUE (patient_id, start_time);