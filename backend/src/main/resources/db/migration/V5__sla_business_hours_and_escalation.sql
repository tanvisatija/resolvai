-- Business-hours SLA calendars, accurate pause accounting, and escalation tracking.

CREATE TABLE business_calendars (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL UNIQUE,
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    -- Minutes from local midnight. 540 = 09:00, 1020 = 17:00.
    work_start_minute INT NOT NULL DEFAULT 540 CHECK (work_start_minute BETWEEN 0 AND 1440),
    work_end_minute INT NOT NULL DEFAULT 1020 CHECK (work_end_minute BETWEEN 0 AND 1440),
    -- ISO-8601 day numbers (1 = Monday ... 7 = Sunday), comma separated.
    work_days VARCHAR(32) NOT NULL DEFAULT '1,2,3,4,5',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_calendar_window CHECK (work_end_minute > work_start_minute)
);

CREATE TABLE business_calendar_holidays (
    calendar_id UUID NOT NULL REFERENCES business_calendars(id) ON DELETE CASCADE,
    holiday_date DATE NOT NULL,
    description VARCHAR(255),
    PRIMARY KEY (calendar_id, holiday_date)
);

ALTER TABLE sla_policies
    ADD COLUMN business_calendar_id UUID REFERENCES business_calendars(id);

-- Accurate SLA clock accounting: how long the clock has been stopped, and since when.
ALTER TABLE tickets
    ADD COLUMN sla_paused_at TIMESTAMPTZ,
    ADD COLUMN sla_paused_millis BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN escalated_at TIMESTAMPTZ,
    ADD COLUMN escalation_level INT NOT NULL DEFAULT 0;

CREATE INDEX idx_tickets_sla_open ON tickets (status, resolution_deadline)
    WHERE status NOT IN ('CLOSED', 'DUPLICATE');

INSERT INTO business_calendars (id, name, timezone, work_start_minute, work_end_minute, work_days)
VALUES
    ('c0000000-0000-4000-8000-000000000001', 'Standard Business Hours (Mon-Fri 09:00-17:00 UTC)',
     'UTC', 540, 1020, '1,2,3,4,5'),
    ('c0000000-0000-4000-8000-000000000002', 'Extended Coverage (Mon-Sat 08:00-20:00 UTC)',
     'UTC', 480, 1200, '1,2,3,4,5,6');

INSERT INTO business_calendar_holidays (calendar_id, holiday_date, description) VALUES
    ('c0000000-0000-4000-8000-000000000001', DATE '2026-01-01', 'New Year''s Day'),
    ('c0000000-0000-4000-8000-000000000001', DATE '2026-12-25', 'Christmas Day'),
    ('c0000000-0000-4000-8000-000000000002', DATE '2026-01-01', 'New Year''s Day'),
    ('c0000000-0000-4000-8000-000000000002', DATE '2026-12-25', 'Christmas Day');
