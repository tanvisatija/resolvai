# Database Schema

PostgreSQL 16 with extensions: `pg_trgm`, `uuid-ossp`.

## Entity Relationship Overview

```mermaid
erDiagram
    organizations ||--o{ users : has
    users ||--o{ tickets : creates
    users ||--o{ refresh_tokens : has
    teams ||--o{ team_members : has
    users ||--o{ team_members : belongs
    teams ||--o{ tickets : assigned
    users ||--o{ tickets : assigned_engineer
    tickets ||--o{ ticket_messages : has
    tickets ||--o{ ticket_attachments : has
    tickets ||--o{ ticket_sla_events : has
    tickets ||--o| tickets : duplicate_of
    sla_policies ||--o{ tickets : applies
    knowledge_articles ||--o{ article_versions : has
    outbox_events ||--o{ processed_events : consumed
    users ||--o{ notifications : receives
    users ||--o{ audit_logs : actor
```

## Tables

### organizations
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| name | VARCHAR(255) NOT NULL | |
| tier | VARCHAR(50) | STANDARD, PREMIUM, ENTERPRISE |
| created_at | TIMESTAMPTZ | |

### users
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| email | VARCHAR(255) UNIQUE NOT NULL | |
| password_hash | VARCHAR(255) NOT NULL | BCrypt |
| first_name | VARCHAR(100) | |
| last_name | VARCHAR(100) | |
| role | VARCHAR(50) NOT NULL | CUSTOMER, SUPPORT_ENGINEER, SUPPORT_MANAGER, ADMINISTRATOR |
| organization_id | UUID FK | |
| active | BOOLEAN DEFAULT true | |
| availability_status | VARCHAR(50) | AVAILABLE, BUSY, AWAY |
| max_concurrent_tickets | INT DEFAULT 10 | Engineers only |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

Indexes: `email`, `role`, `organization_id`

### refresh_tokens
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| user_id | UUID FK NOT NULL | |
| token_hash | VARCHAR(255) NOT NULL | SHA-256 of token |
| expires_at | TIMESTAMPTZ NOT NULL | |
| revoked | BOOLEAN DEFAULT false | |
| created_at | TIMESTAMPTZ | |

Indexes: `token_hash`, `user_id`

### teams
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| name | VARCHAR(255) NOT NULL | |
| description | TEXT | |
| active | BOOLEAN DEFAULT true | |

### team_members
| Column | Type | Notes |
|--------|------|-------|
| team_id | UUID FK | |
| user_id | UUID FK | |
| is_lead | BOOLEAN DEFAULT false | |
| PRIMARY KEY (team_id, user_id) | | |

### skills
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| name | VARCHAR(100) UNIQUE | e.g. authentication, billing |
| category | VARCHAR(100) | |

### engineer_skills
| Column | Type | Notes |
|--------|------|-------|
| user_id | UUID FK | |
| skill_id | UUID FK | |
| proficiency | INT 1-5 | |
| PRIMARY KEY (user_id, skill_id) | | |

### tickets
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| ticket_key | VARCHAR(20) UNIQUE NOT NULL | RAI-1042 |
| title | VARCHAR(500) NOT NULL | |
| description | TEXT NOT NULL | Sanitized HTML |
| customer_id | UUID FK NOT NULL | |
| organization_id | UUID FK | |
| category | VARCHAR(100) | |
| subcategory | VARCHAR(100) | |
| product | VARCHAR(100) | |
| priority | VARCHAR(20) NOT NULL | LOW, MEDIUM, HIGH, URGENT |
| severity | VARCHAR(20) | |
| status | VARCHAR(50) NOT NULL | State machine |
| channel | VARCHAR(50) | WEB, API, EMAIL_STYLE_FORM |
| assigned_engineer_id | UUID FK nullable | |
| assigned_team_id | UUID FK nullable | |
| impact | VARCHAR(100) | |
| affected_users_count | INT | |
| sla_policy_id | UUID FK | |
| first_response_deadline | TIMESTAMPTZ | |
| resolution_deadline | TIMESTAMPTZ | |
| first_response_at | TIMESTAMPTZ | |
| resolved_at | TIMESTAMPTZ | |
| closed_at | TIMESTAMPTZ | |
| reopen_count | INT DEFAULT 0 | |
| duplicate_of_id | UUID FK self nullable | |
| classification_explanation | TEXT | |
| classification_confidence | DECIMAL(5,4) | |
| classification_provider | VARCHAR(50) | LOCAL, OPENAI |
| assignment_explanation | TEXT | |
| satisfaction_rating | INT 1-5 nullable | |
| satisfaction_comment | TEXT | |
| version | BIGINT NOT NULL DEFAULT 0 | Optimistic lock |
| search_vector | TSVECTOR | Generated |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

Indexes: `ticket_key`, `customer_id`, `assigned_engineer_id`, `(assigned_team_id, status)`, `first_response_deadline`, `resolution_deadline`, `created_at`, `priority`, `status`, GIN(`search_vector`), GIN trigram on title

### ticket_tags
| Column | Type | Notes |
|--------|------|-------|
| ticket_id | UUID FK | |
| tag | VARCHAR(50) | |
| PRIMARY KEY (ticket_id, tag) | | |

### ticket_required_skills
| Column | Type | Notes |
|--------|------|-------|
| ticket_id | UUID FK | |
| skill_id | UUID FK | |
| PRIMARY KEY (ticket_id, skill_id) | | |

### ticket_messages
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| ticket_id | UUID FK NOT NULL | |
| author_id | UUID FK | |
| message_type | VARCHAR(30) | PUBLIC_REPLY, INTERNAL_NOTE, SYSTEM_EVENT |
| content | TEXT NOT NULL | Sanitized |
| created_at | TIMESTAMPTZ | |

Indexes: `(ticket_id, created_at)`

### ticket_attachments
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| ticket_id | UUID FK | |
| message_id | UUID FK nullable | |
| file_name | VARCHAR(255) | |
| content_type | VARCHAR(100) | |
| file_size | BIGINT | |
| storage_path | VARCHAR(500) | |
| uploaded_by | UUID FK | |
| created_at | TIMESTAMPTZ | |

### ticket_sla_events
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| ticket_id | UUID FK | |
| event_type | VARCHAR(50) | AT_RISK, BREACHED, MET, PAUSED, RESUMED |
| sla_type | VARCHAR(30) | FIRST_RESPONSE, RESOLUTION |
| occurred_at | TIMESTAMPTZ | |
| idempotency_key | VARCHAR(255) UNIQUE | |

### sla_policies
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| name | VARCHAR(255) | |
| priority | VARCHAR(20) | |
| customer_tier | VARCHAR(50) nullable | |
| category | VARCHAR(100) nullable | |
| first_response_minutes | INT | |
| resolution_minutes | INT | |
| warning_threshold_percent | INT DEFAULT 80 | |
| escalation_minutes | INT | |
| business_hours_only | BOOLEAN DEFAULT false | |
| active | BOOLEAN DEFAULT true | |

### knowledge_articles
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| title | VARCHAR(500) | |
| summary | TEXT | |
| content | TEXT | Rich HTML sanitized |
| product | VARCHAR(100) | |
| category | VARCHAR(100) | |
| status | VARCHAR(30) | DRAFT, REVIEW, PUBLISHED, ARCHIVED |
| author_id | UUID FK | |
| reviewer_id | UUID FK nullable | |
| current_version | INT DEFAULT 1 | |
| view_count | INT DEFAULT 0 | |
| helpful_count | INT DEFAULT 0 | |
| not_helpful_count | INT DEFAULT 0 | |
| search_vector | TSVECTOR | |
| published_at | TIMESTAMPTZ | |
| created_at | TIMESTAMPTZ | |
| updated_at | TIMESTAMPTZ | |

### article_versions
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| article_id | UUID FK | |
| version_number | INT | |
| title | VARCHAR(500) | |
| content | TEXT | |
| changed_by | UUID FK | |
| created_at | TIMESTAMPTZ | |

### article_tags
| Column | Type | Notes |
|--------|------|-------|
| article_id | UUID FK | |
| tag | VARCHAR(50) | |
| PRIMARY KEY (article_id, tag) | | |

### article_feedback
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| article_id | UUID FK | |
| user_id | UUID FK nullable | |
| helpful | BOOLEAN | |
| created_at | TIMESTAMPTZ | |

### routing_rules
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| name | VARCHAR(255) | |
| category | VARCHAR(100) nullable | |
| product | VARCHAR(100) nullable | |
| priority | VARCHAR(20) nullable | |
| target_team_id | UUID FK | |
| active | BOOLEAN | |
| priority_order | INT | |

### audit_logs
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| actor_id | UUID FK nullable | |
| action | VARCHAR(100) | |
| entity_type | VARCHAR(100) | |
| entity_id | UUID | |
| correlation_id | VARCHAR(100) | |
| before_value | JSONB | |
| after_value | JSONB | |
| summary | TEXT | |
| created_at | TIMESTAMPTZ NOT NULL | Immutable |

Indexes: `(entity_type, entity_id)`, `actor_id`, `created_at`, `correlation_id`

### outbox_events
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| event_type | VARCHAR(50) | |
| aggregate_type | VARCHAR(50) | |
| aggregate_id | UUID | |
| payload | JSONB NOT NULL | |
| status | VARCHAR(20) | PENDING, CLAIMED, PROCESSED, FAILED |
| claimed_by | VARCHAR(100) nullable | |
| claimed_at | TIMESTAMPTZ | |
| processed_at | TIMESTAMPTZ | |
| retry_count | INT DEFAULT 0 | |
| last_error | TEXT | |
| created_at | TIMESTAMPTZ | |

Indexes: `(status, created_at)`, `aggregate_id`

### notifications
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| user_id | UUID FK | |
| title | VARCHAR(255) | |
| body | TEXT | |
| event_type | VARCHAR(50) | |
| entity_type | VARCHAR(50) | |
| entity_id | UUID | |
| read | BOOLEAN DEFAULT false | |
| created_at | TIMESTAMPTZ | |

Indexes: `(user_id, read, created_at)`

### processed_events (notification service)
| Column | Type | Notes |
|--------|------|-------|
| event_id | UUID PK | Outbox event ID |
| processed_at | TIMESTAMPTZ | |

### ai_provider_config
| Column | Type | Notes |
|--------|------|-------|
| id | UUID PK | |
| provider | VARCHAR(50) | LOCAL, OPENAI |
| enabled | BOOLEAN | |
| api_url | VARCHAR(500) nullable | |
| model | VARCHAR(100) nullable | |
| timeout_ms | INT DEFAULT 5000 | |
| updated_at | TIMESTAMPTZ | |

### ticket_key_sequence
| Column | Type | Notes |
|--------|------|-------|
| id | INT PK | Always 1 |
| next_value | BIGINT | Atomic increment |

## Constraints

- `tickets.duplicate_of_id` required when `status = 'DUPLICATE'`
- `tickets.status` CHECK against enum values
- `ticket_messages.message_type` CHECK against enum values
- Audit logs: no UPDATE/DELETE triggers blocking mutations from app role

## Seed Data Targets

- 4 demo users (one per role)
- 3 teams (Platform, Billing, Authentication)
- 10 skills
- 30 knowledge articles (20 published)
- 80-120 tickets across statuses
- Duplicate groups (3-5 clusters)
- SLA at-risk and breached examples
