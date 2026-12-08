-- PostgreSQL init script – runs once on first container start
-- Creates the healthram schema so Hibernate/Flyway can use it

CREATE SCHEMA IF NOT EXISTS healthram;

GRANT ALL PRIVILEGES ON SCHEMA healthram TO healthram_app;
