USE rasoi_track;

-- Allow multiple OWNER accounts
ALTER TABLE users
    DROP INDEX unique_owner,
    DROP COLUMN owner_slot;