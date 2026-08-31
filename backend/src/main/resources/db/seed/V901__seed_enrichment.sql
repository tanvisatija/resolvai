-- Enrich demo data: messages, notes, assignments, SLA events, notifications, audit
-- Depends on V2 ticket IDs: 10000000-0000-4000-8000-{padded i}

-- Public replies and internal notes on active tickets
INSERT INTO ticket_messages (id, ticket_id, author_id, message_type, content, created_at)
SELECT
  ('20000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  'a0000000-0000-4000-8000-000000000011',
  'PUBLIC_REPLY',
  'Thanks for reporting this. We are investigating and will update you shortly.',
  NOW() - ((i + 1) || ' hours')::interval
FROM generate_series(1, 40) AS i
WHERE i % 8 IN (2, 3, 4, 5);

INSERT INTO ticket_messages (id, ticket_id, author_id, message_type, content, created_at)
SELECT
  ('20000000-0000-4000-8001-' || lpad(i::text, 12, '0'))::uuid,
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  'a0000000-0000-4000-8000-000000000011',
  'INTERNAL_NOTE',
  'Internal: checked logs, possible auth service latency. Do not share with customer yet.',
  NOW() - (i || ' hours')::interval
FROM generate_series(1, 40) AS i
WHERE i % 8 IN (2, 3, 4);

INSERT INTO ticket_messages (id, ticket_id, author_id, message_type, content, created_at)
SELECT
  ('20000000-0000-4000-8002-' || lpad(i::text, 12, '0'))::uuid,
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  NULL,
  'SYSTEM_EVENT',
  'Ticket automatically classified and routed by ResolveAI.',
  NOW() - ((i + 2) || ' hours')::interval
FROM generate_series(1, 85) AS i;

-- Assignment history for assigned tickets
INSERT INTO ticket_assignments (id, ticket_id, engineer_id, assigned_by, assignment_type, explanation, created_at)
SELECT
  ('30000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  'a0000000-0000-4000-8000-000000000011',
  'a0000000-0000-4000-8000-000000000012',
  CASE WHEN i % 2 = 0 THEN 'AUTO' ELSE 'MANUAL' END,
  'Selected for Authentication skill match and lowest open workload.',
  NOW() - ((i + 3) || ' hours')::interval
FROM generate_series(1, 85) AS i
WHERE i % 4 IN (2, 3);

-- At-risk and breached SLA history
INSERT INTO ticket_sla_events (id, ticket_id, event_type, sla_type, occurred_at, idempotency_key)
SELECT
  ('40000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  CASE WHEN i % 10 = 0 THEN 'BREACHED' ELSE 'WARNING' END,
  'FIRST_RESPONSE',
  NOW() - (i || ' minutes')::interval,
  ('seed-fr-' || i)
FROM generate_series(1, 20) AS i;

UPDATE tickets
SET
  first_response_deadline = NOW() - interval '30 minutes',
  sla_first_response_status = 'BREACHED'
WHERE ticket_key IN ('RAI-1001', 'RAI-1011', 'RAI-1021');

UPDATE tickets
SET
  first_response_deadline = NOW() + interval '10 minutes',
  sla_first_response_status = 'AT_RISK'
WHERE ticket_key IN ('RAI-1002', 'RAI-1012', 'RAI-1022');

-- In-app notifications for demo roles
INSERT INTO notifications (id, user_id, title, body, event_type, entity_type, entity_id, read, created_at)
SELECT
  ('50000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  CASE (i % 3)
    WHEN 0 THEN 'a0000000-0000-4000-8000-000000000010'::uuid
    WHEN 1 THEN 'a0000000-0000-4000-8000-000000000011'::uuid
    ELSE 'a0000000-0000-4000-8000-000000000012'::uuid
  END,
  CASE (i % 4)
    WHEN 0 THEN 'New ticket assigned'
    WHEN 1 THEN 'Public reply added'
    WHEN 2 THEN 'SLA at risk'
    ELSE 'Ticket updated'
  END,
  'Demo notification ' || i || ' for ResolveAI walkthrough.',
  CASE (i % 4)
    WHEN 0 THEN 'TICKET_ASSIGNED'
    WHEN 1 THEN 'PUBLIC_REPLY_ADDED'
    WHEN 2 THEN 'SLA_AT_RISK'
    ELSE 'TICKET_UPDATED'
  END,
  'Ticket',
  ('10000000-0000-4000-8000-' || lpad(((i % 85) + 1)::text, 12, '0'))::uuid,
  i % 3 = 0,
  NOW() - (i || ' hours')::interval
FROM generate_series(1, 24) AS i;

-- Audit history samples
INSERT INTO audit_logs (id, actor_id, action, entity_type, entity_id, correlation_id, summary, created_at)
SELECT
  ('60000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  CASE (i % 4)
    WHEN 0 THEN 'a0000000-0000-4000-8000-000000000010'::uuid
    WHEN 1 THEN 'a0000000-0000-4000-8000-000000000011'::uuid
    WHEN 2 THEN 'a0000000-0000-4000-8000-000000000012'::uuid
    ELSE 'a0000000-0000-4000-8000-000000000013'::uuid
  END,
  CASE (i % 5)
    WHEN 0 THEN 'TICKET_CREATED'
    WHEN 1 THEN 'STATUS_CHANGED'
    WHEN 2 THEN 'ASSIGNMENT_CHANGED'
    WHEN 3 THEN 'LOGIN_SUCCESS'
    ELSE 'PRIORITY_OVERRIDE'
  END,
  'Ticket',
  ('10000000-0000-4000-8000-' || lpad(((i % 85) + 1)::text, 12, '0'))::uuid,
  'seed-corr-' || i,
  'Seeded audit event ' || i,
  NOW() - (i || ' hours')::interval
FROM generate_series(1, 40) AS i;

-- Duplicate groups (link a few tickets)
UPDATE tickets
SET status = 'DUPLICATE',
    duplicate_of_id = '10000000-0000-4000-8000-000000000001'
WHERE ticket_key IN ('RAI-1031', 'RAI-1041');
