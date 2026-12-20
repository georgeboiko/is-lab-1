BEGIN;

DROP TRIGGER IF EXISTS lr3_demo_pause ON tickets;
DROP FUNCTION IF EXISTS lr3_demo_pause();

COMMIT;
