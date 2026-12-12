-- =====================================================================
-- HealthRam database: identity and personas (Unit 1 scope)
-- 00  Extensions, schemas and shared helper functions
-- Target: PostgreSQL 16+ (tested on 16; recommended 18)
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- gen_random_uuid(), hmac(), gen_random_bytes()
CREATE EXTENSION IF NOT EXISTS citext;     -- case-insensitive email

CREATE SCHEMA IF NOT EXISTS common;     -- shared helper functions
CREATE SCHEMA IF NOT EXISTS ref;        -- lookups and enums
CREATE SCHEMA IF NOT EXISTS identity;   -- who logs in, roles, sessions
CREATE SCHEMA IF NOT EXISTS consent;    -- legal texts and the consent ledger
CREATE SCHEMA IF NOT EXISTS pharmacy;   -- partner pharmacies, their staff, pharmacists
CREATE SCHEMA IF NOT EXISTS patient;    -- who receives care
CREATE SCHEMA IF NOT EXISTS audit;      -- audit helpers (full audit tables come later)

-- Keeps updated_at honest: set by the database, never trusted from the app.
CREATE OR REPLACE FUNCTION common.set_updated_at()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END $$;

-- Makes a table append-only (ledgers, histories). UPDATE, DELETE and
-- TRUNCATE are refused. A sanctioned anonymisation function can bypass it
-- later by setting app.allow_ledger_change = 'on' for its own transaction.
CREATE OR REPLACE FUNCTION audit.block_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF coalesce(current_setting('app.allow_ledger_change', true), '') = 'on' THEN
        RETURN coalesce(NEW, OLD);
    END IF;
    RAISE EXCEPTION '%.% is append-only: % is not allowed',
        TG_TABLE_SCHEMA, TG_TABLE_NAME, TG_OP
        USING ERRCODE = 'P0001';
END $$;

-- Business "today" in India. Never use current_date: the server runs in UTC,
-- and between 00:00 and 05:30 IST current_date is still yesterday.
CREATE OR REPLACE FUNCTION common.today_ist()
RETURNS date LANGUAGE sql STABLE AS $$
    SELECT (now() AT TIME ZONE 'Asia/Kolkata')::date
$$;

-- Audit actor from the application's transaction context (Unit 0 sets it).
-- nullif() matters: system work sends '' and ''::uuid would fail.
CREATE OR REPLACE FUNCTION common.current_actor_id()
RETURNS uuid LANGUAGE sql STABLE AS $$
    SELECT nullif(current_setting('app.actor_id', true), '')::uuid
$$;
