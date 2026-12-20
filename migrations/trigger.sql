BEGIN;

CREATE OR REPLACE FUNCTION lr3_demo_pause() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    PERFORM pg_sleep(180);
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS lr3_demo_pause ON tickets;
CREATE TRIGGER lr3_demo_pause
BEFORE INSERT ON tickets
FOR EACH ROW WHEN (NEW.name = 'lr3-db-outage-1')
EXECUTE FUNCTION lr3_demo_pause();

COMMIT;
