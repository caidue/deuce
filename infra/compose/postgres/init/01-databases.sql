-- One database and one login per service (ADR 0003, ADR 0008), plus a login for Debezium.
-- Each login owns its database and can connect to nothing else, so a service cannot read
-- another service's tables even by mistake. Passwords equal the login names: local development only.
-- The script is idempotent, so it can also be applied to an existing instance:
--   docker compose -f infra/compose/compose.yaml exec -T postgres psql -U deuce -d postgres < infra/compose/postgres/init/01-databases.sql

DO $$
DECLARE
    service text;
BEGIN
    FOREACH service IN ARRAY ARRAY['booking', 'player', 'payment', 'notification', 'lab', 'weather', 'tournament', 'coaching'] LOOP
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = service || '_app') THEN
            EXECUTE format('CREATE ROLE %I LOGIN PASSWORD %L', service || '_app', service || '_app');
        END IF;
    END LOOP;
END
$$;

SELECT format('CREATE DATABASE %I OWNER %I', service, service || '_app')
FROM unnest(ARRAY['booking', 'player', 'payment', 'notification', 'lab', 'weather', 'tournament', 'coaching']) AS service
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = service)
\gexec

SELECT format('ALTER DATABASE %I OWNER TO %I', service, service || '_app'),
       format('REVOKE ALL ON DATABASE %I FROM PUBLIC', service)
FROM unnest(ARRAY['booking', 'player', 'payment', 'notification', 'lab', 'weather', 'tournament', 'coaching']) AS service
\gexec

-- No service needs the maintenance database either.
REVOKE CONNECT ON DATABASE postgres FROM PUBLIC;

-- Debezium (ADR 0009): may stream changes, connect to databases that have an outbox, and read
-- the outbox table itself (granted by each service's migration). It reads no other table.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium') THEN
        CREATE ROLE debezium LOGIN REPLICATION PASSWORD 'debezium';
    END IF;
END
$$;

GRANT CONNECT ON DATABASE booking, player, payment, weather, tournament, coaching TO debezium;

-- Schema registry (ADR 0016): Apicurio keeps every registered contract version here, so the history it checks
-- compatibility against survives restarts. Its own login and database, like a service.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'schema_registry') THEN
        CREATE ROLE schema_registry LOGIN PASSWORD 'schema_registry';
    END IF;
END
$$;

SELECT 'CREATE DATABASE schema_registry OWNER schema_registry'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'schema_registry')
\gexec

REVOKE ALL ON DATABASE schema_registry FROM PUBLIC;
