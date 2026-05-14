-- Add precise latitude/longitude to cities for map display (OpenStreetMap).
-- Run once after full_schema.sql. If columns already exist, you may see an error; that is OK.
USE gcm_proto;

ALTER TABLE cities ADD COLUMN latitude DECIMAL(10,7) NULL;
ALTER TABLE cities ADD COLUMN longitude DECIMAL(10,7) NULL;

-- Precise coordinates for sample cities (Israel)
UPDATE cities SET latitude = 31.768319, longitude = 35.213710 WHERE name = 'Jerusalem';
UPDATE cities SET latitude = 32.085300, longitude = 34.781768 WHERE name = 'Tel Aviv';
UPDATE cities SET latitude = 32.794044, longitude = 34.989571 WHERE name = 'Haifa';
UPDATE cities SET latitude = 31.251800, longitude = 34.791300 WHERE name = 'Be''er Sheva';
UPDATE cities SET latitude = 32.175000, longitude = 34.906900 WHERE name = 'Kfar Saba';
UPDATE cities SET latitude = 32.699635, longitude = 35.303547 WHERE name = 'Nazareth';
UPDATE cities SET latitude = 32.166313, longitude = 34.843311 WHERE name = 'Herzliya';
UPDATE cities SET latitude = 31.971000, longitude = 34.789400 WHERE name = 'Rishon LeZion';
