ALTER TABLE users
    ADD COLUMN name VARCHAR(120);

UPDATE users
SET name = split_part(email, '@', 1)
WHERE name IS NULL;

ALTER TABLE users
    ALTER COLUMN name SET NOT NULL;
