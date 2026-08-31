-- Bootstrap a local ResolveAI database on an existing PostgreSQL 16 server.
--
-- Run once, as a superuser (the `postgres` role):
--   psql -U postgres -f scripts/setup-local-db.sql
--
-- Flyway creates the schema itself on first backend start. It also needs the pgcrypto and pg_trgm
-- extensions, which PostgreSQL 13+ marks "trusted" — a database owner can install them without
-- being a superuser, which is why the database below is owned by the resolveai role.
--
-- These credentials match the application defaults in backend/src/main/resources/application.yml.
-- They are development-only; do not use them for anything reachable from outside your machine.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'resolveai') THEN
        CREATE ROLE resolveai LOGIN PASSWORD 'resolveai';
    END IF;
END
$$;

-- CREATE DATABASE cannot run inside a transaction block, so it is guarded with \gexec instead.
SELECT 'CREATE DATABASE resolveai OWNER resolveai'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'resolveai')
\gexec

\echo ''
\echo 'Database "resolveai" and role "resolveai" are ready.'
\echo 'Start the backend next; Flyway will create the schema and seed the demo accounts.'
