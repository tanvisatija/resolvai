-- ResolveAI demo seed data
-- Demo password for all users: Demo1234!
-- BCrypt strength 12 hash

INSERT INTO organizations (id, name, tier) VALUES
  ('a0000000-0000-4000-8000-000000000001', 'ResolveAI Demo Corp', 'ENTERPRISE'),
  ('a0000000-0000-4000-8000-000000000002', 'Acme Industries', 'STANDARD');

INSERT INTO users (id, email, password_hash, first_name, last_name, role, organization_id, availability_status, max_concurrent_tickets) VALUES
  ('a0000000-0000-4000-8000-000000000010', 'customer@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Demo', 'Customer', 'CUSTOMER', 'a0000000-0000-4000-8000-000000000001', 'AVAILABLE', 10),
  ('a0000000-0000-4000-8000-000000000011', 'engineer@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Demo', 'Engineer', 'SUPPORT_ENGINEER', 'a0000000-0000-4000-8000-000000000001', 'AVAILABLE', 5),
  ('a0000000-0000-4000-8000-000000000012', 'manager@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Demo', 'Manager', 'SUPPORT_MANAGER', 'a0000000-0000-4000-8000-000000000001', 'AVAILABLE', 10),
  ('a0000000-0000-4000-8000-000000000013', 'admin@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Demo', 'Admin', 'ADMINISTRATOR', 'a0000000-0000-4000-8000-000000000001', 'AVAILABLE', 10),
  ('a0000000-0000-4000-8000-000000000014', 'customer2@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Jane', 'Acme', 'CUSTOMER', 'a0000000-0000-4000-8000-000000000002', 'AVAILABLE', 10),
  ('a0000000-0000-4000-8000-000000000015', 'engineer2@resolveai.dev', '$2b$12$YPeuGgDZj1XLSREofIEYnuJ8PxzxoEBNDm8UFkiztUcixslP1EFzq', 'Alex', 'Support', 'SUPPORT_ENGINEER', 'a0000000-0000-4000-8000-000000000001', 'AVAILABLE', 8);

INSERT INTO teams (id, name, description) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'Platform Support', 'Core platform and authentication issues'),
  ('b0000000-0000-4000-8000-000000000002', 'Billing Support', 'Billing, invoices, and subscription issues'),
  ('b0000000-0000-4000-8000-000000000003', 'Integration Team', 'API and third-party integrations');

INSERT INTO team_members (team_id, user_id, is_lead) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000011', false),
  ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000012', true),
  ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000015', false),
  ('b0000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000012', true),
  ('b0000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000015', true);

INSERT INTO skills (id, name, category) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'Authentication', 'Platform'),
  ('c0000000-0000-4000-8000-000000000002', 'PostgreSQL', 'Database'),
  ('c0000000-0000-4000-8000-000000000003', 'Java/Spring', 'Backend'),
  ('c0000000-0000-4000-8000-000000000004', 'React/Next.js', 'Frontend'),
  ('c0000000-0000-4000-8000-000000000005', 'API Integration', 'Integration'),
  ('c0000000-0000-4000-8000-000000000006', 'Billing Systems', 'Billing'),
  ('c0000000-0000-4000-8000-000000000007', 'SLA Management', 'Operations'),
  ('c0000000-0000-4000-8000-000000000008', 'Security', 'Security'),
  ('c0000000-0000-4000-8000-000000000009', 'DevOps/Kubernetes', 'Infrastructure'),
  ('c0000000-0000-4000-8000-000000000010', 'Customer Communication', 'Soft Skills');

INSERT INTO engineer_skills (user_id, skill_id, proficiency) VALUES
  ('a0000000-0000-4000-8000-000000000011', 'c0000000-0000-4000-8000-000000000001', 5),
  ('a0000000-0000-4000-8000-000000000011', 'c0000000-0000-4000-8000-000000000003', 4),
  ('a0000000-0000-4000-8000-000000000011', 'c0000000-0000-4000-8000-000000000002', 3),
  ('a0000000-0000-4000-8000-000000000015', 'c0000000-0000-4000-8000-000000000005', 5),
  ('a0000000-0000-4000-8000-000000000015', 'c0000000-0000-4000-8000-000000000004', 3);

INSERT INTO sla_policies (id, name, priority, customer_tier, category, first_response_minutes, resolution_minutes, warning_threshold_percent, escalation_minutes) VALUES
  ('d0000000-0000-4000-8000-000000000001', 'Urgent Enterprise', 'URGENT', 'ENTERPRISE', NULL, 15, 120, 80, 30),
  ('d0000000-0000-4000-8000-000000000002', 'High Priority', 'HIGH', NULL, NULL, 30, 240, 80, 60),
  ('d0000000-0000-4000-8000-000000000003', 'Standard', NULL, NULL, NULL, 60, 480, 80, 120);

INSERT INTO routing_rules (id, name, category, product, priority, target_team_id, priority_order) VALUES
  ('e0000000-0000-4000-8000-000000000001', 'Auth to Platform', 'Authentication', NULL, NULL, 'b0000000-0000-4000-8000-000000000001', 1),
  ('e0000000-0000-4000-8000-000000000002', 'Billing Issues', 'Billing', NULL, NULL, 'b0000000-0000-4000-8000-000000000002', 2),
  ('e0000000-0000-4000-8000-000000000003', 'Integration Default', 'Integration', NULL, NULL, 'b0000000-0000-4000-8000-000000000003', 3),
  ('e0000000-0000-4000-8000-000000000004', 'Default Platform', NULL, NULL, NULL, 'b0000000-0000-4000-8000-000000000001', 99);

INSERT INTO ai_provider_config (provider, enabled, model, timeout_ms) VALUES
  ('LOCAL_DETERMINISTIC', true, 'local', 0),
  ('OPENAI', false, 'gpt-4o-mini', 5000);

-- 30 knowledge articles
INSERT INTO knowledge_articles (id, title, summary, content, product, category, status, author_id, current_version, published_at)
SELECT
  ('f0000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  'Knowledge Article ' || i || ': ' || CASE (i % 5) WHEN 0 THEN 'Login Troubleshooting' WHEN 1 THEN 'API Integration Guide' WHEN 2 THEN 'Billing FAQ' WHEN 3 THEN 'Performance Tips' ELSE 'Getting Started' END,
  'Summary for article ' || i,
  'Detailed content for knowledge article ' || i || '. This article covers common issues and resolution steps for ResolveAI platform users.',
  'ResolveAI Platform',
  CASE (i % 4) WHEN 0 THEN 'Authentication' WHEN 1 THEN 'Integration' WHEN 2 THEN 'Billing' ELSE 'General' END,
  CASE WHEN i <= 25 THEN 'PUBLISHED' ELSE 'DRAFT' END,
  'a0000000-0000-4000-8000-000000000012',
  1,
  CASE WHEN i <= 25 THEN NOW() - (i || ' days')::interval ELSE NULL END
FROM generate_series(1, 30) AS i;

-- 85 demo tickets
INSERT INTO tickets (id, ticket_key, title, description, customer_id, organization_id, category, priority, status, channel, assigned_engineer_id, assigned_team_id, sla_policy_id, first_response_deadline, resolution_deadline, created_at)
SELECT
  ('10000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid,
  'RAI-' || (1000 + i),
  CASE (i % 10)
    WHEN 0 THEN 'Production outage - cannot login'
    WHEN 1 THEN 'API integration returning 500 errors'
    WHEN 2 THEN 'Invoice amount incorrect'
    WHEN 3 THEN 'Dashboard loading slowly'
    WHEN 4 THEN 'Password reset not working'
    WHEN 5 THEN 'Webhook delivery failures'
    WHEN 6 THEN 'SSO configuration issue'
    WHEN 7 THEN 'Mobile app crash on startup'
    WHEN 8 THEN 'Export report timeout'
    ELSE 'General support request ' || i
  END,
  'Demo ticket description for ticket ' || i || '. Users experiencing issues that require support attention.',
  CASE WHEN i % 3 = 0 THEN 'a0000000-0000-4000-8000-000000000014'::uuid ELSE 'a0000000-0000-4000-8000-000000000010'::uuid END,
  CASE WHEN i % 3 = 0 THEN 'a0000000-0000-4000-8000-000000000002'::uuid ELSE 'a0000000-0000-4000-8000-000000000001'::uuid END,
  CASE (i % 4) WHEN 0 THEN 'Authentication' WHEN 1 THEN 'Integration' WHEN 2 THEN 'Billing' ELSE 'General' END,
  CASE (i % 10) WHEN 0 THEN 'URGENT' WHEN 1 THEN 'HIGH' WHEN 2 THEN 'HIGH' ELSE 'MEDIUM' END,
  CASE (i % 8)
    WHEN 0 THEN 'NEW'
    WHEN 1 THEN 'TRIAGED'
    WHEN 2 THEN 'ASSIGNED'
    WHEN 3 THEN 'IN_PROGRESS'
    WHEN 4 THEN 'WAITING_FOR_CUSTOMER'
    WHEN 5 THEN 'RESOLVED'
    WHEN 6 THEN 'CLOSED'
    ELSE 'TRIAGED'
  END,
  CASE (i % 3) WHEN 0 THEN 'WEB' WHEN 1 THEN 'EMAIL_STYLE_FORM' ELSE 'API' END,
  CASE WHEN i % 4 IN (2, 3) THEN 'a0000000-0000-4000-8000-000000000011'::uuid ELSE NULL END,
  'b0000000-0000-4000-8000-000000000001',
  'd0000000-0000-4000-8000-000000000003',
  NOW() + interval '1 hour',
  NOW() + interval '8 hours',
  NOW() - (i || ' hours')::interval
FROM generate_series(1, 85) AS i;

UPDATE ticket_key_sequence SET next_value = 2000 WHERE id = 1;
