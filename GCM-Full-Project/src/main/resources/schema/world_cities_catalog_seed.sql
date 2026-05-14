-- Optional world demo cities with lat/lon for in-app OpenStreetMap (catalog / buy views).
-- Run after: create_gcm_proto, full_schema, sample_data, add_city_coordinates.sql
USE gcm_proto;

INSERT IGNORE INTO cities (city_id, name) VALUES
 (9, 'Paris'),
 (10, 'London'),
 (11, 'Tokyo'),
 (12, 'New York'),
 (13, 'Sydney'),
 (14, 'Dubai'),
 (15, 'Berlin'),
 (16, 'Rome'),
 (17, 'Madrid'),
 (18, 'Amsterdam');

INSERT IGNORE INTO city_price (city_id, one_time_price, subscription_price, subscription_max_months) VALUES
 (9, 34.99, 17.99, 6),
 (10, 32.99, 16.99, 6),
 (11, 36.99, 18.99, 6),
 (12, 35.99, 17.99, 6),
 (13, 33.99, 16.49, 6),
 (14, 31.99, 15.99, 6),
 (15, 29.99, 14.99, 6),
 (16, 30.99, 15.49, 6),
 (17, 28.99, 14.49, 6),
 (18, 29.49, 14.99, 6);

INSERT IGNORE INTO maps (map_id, city_id, title, short_description) VALUES
 (101, 9, 'Paris center', 'Historic core, Seine, major monuments'),
 (102, 10, 'London center', 'Westminster, Thames, central sights'),
 (103, 11, 'Tokyo center', 'Imperial district and central wards'),
 (104, 12, 'Manhattan core', 'Midtown and key landmarks'),
 (105, 13, 'Sydney harbor', 'CBD, Opera House, harbor surrounds'),
 (106, 14, 'Dubai downtown', 'Burj area and business bay'),
 (107, 15, 'Berlin center', 'Mitte and historic core'),
 (108, 16, 'Rome historic', 'Ancient center and Vatican approach'),
 (109, 17, 'Madrid center', 'Gran Vía and old town'),
 (110, 18, 'Amsterdam canals', 'Ring of canals and museum quarter');

UPDATE cities SET latitude = 48.856613, longitude = 2.352222 WHERE city_id = 9;
UPDATE cities SET latitude = 51.507351, longitude = -0.127758 WHERE city_id = 10;
UPDATE cities SET latitude = 35.676192, longitude = 139.650311 WHERE city_id = 11;
UPDATE cities SET latitude = 40.712776, longitude = -74.005974 WHERE city_id = 12;
UPDATE cities SET latitude = -33.868820, longitude = 151.209296 WHERE city_id = 13;
UPDATE cities SET latitude = 25.204849, longitude = 55.270782 WHERE city_id = 14;
UPDATE cities SET latitude = 52.520008, longitude = 13.404954 WHERE city_id = 15;
UPDATE cities SET latitude = 41.902782, longitude = 12.496366 WHERE city_id = 16;
UPDATE cities SET latitude = 40.416775, longitude = -3.703790 WHERE city_id = 17;
UPDATE cities SET latitude = 52.367573, longitude = 4.904139 WHERE city_id = 18;
