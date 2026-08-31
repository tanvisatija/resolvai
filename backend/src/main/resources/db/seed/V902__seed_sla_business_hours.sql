-- Puts the seeded low/medium policies onto the business-hours clock.
--
-- This lives with the seed data rather than in V5 because it targets rows that only exist when the
-- demo seed has been applied; on a seedless deployment V5 creates the calendars and nothing more.

UPDATE sla_policies
SET business_hours_only = TRUE,
    business_calendar_id = 'c0000000-0000-4000-8000-000000000001'
WHERE priority IN ('LOW', 'MEDIUM');
