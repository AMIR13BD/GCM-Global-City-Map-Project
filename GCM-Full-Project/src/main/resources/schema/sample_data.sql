-- Sample data for GCM (run after create_gcm_proto + full_schema)
USE gcm_proto;

-- Employee login (content manager): email manager@gcm.com, password manager1
INSERT INTO user (email, password) VALUES ('manager@gcm.com', 'manager1')
ON DUPLICATE KEY UPDATE password = 'manager1';

-- Cities and maps (main Israeli cities and key areas)
INSERT IGNORE INTO cities (city_id, name) VALUES
 (1, 'Jerusalem'),
 (2, 'Tel Aviv'),
 (3, 'Haifa'),
 (4, 'Be''er Sheva'),
 (5, 'Kfar Saba'),
 (6, 'Nazareth'),
 (7, 'Herzliya'),
 (8, 'Rishon LeZion');

INSERT IGNORE INTO city_price (city_id, one_time_price, subscription_price, subscription_max_months)
VALUES
 (1, 29.99, 14.99, 6),
 (2, 24.99, 12.99, 6),
 (3, 19.99,  9.99, 6),
 (4, 21.99, 10.99, 6),
 (5, 19.99,  9.99, 6),
 (6, 18.99,  8.99, 6),
 (7, 22.99, 11.49, 6),
 (8, 23.99, 11.99, 6);

-- Each map here is a \"site\" / area; you can attach a static image later
-- via the \"Add map\" dialog (choose map image...) in the employee UI.
INSERT IGNORE INTO maps (map_id, city_id, title, short_description) VALUES
 (1, 1, 'Jerusalem Old City', 'Western Wall, Church of the Holy Sepulchre, Dome of the Rock'),
 (2, 1, 'Jerusalem Modern City', 'Downtown Jerusalem, Mamilla, museums and neighborhoods'),
 (3, 2, 'Tel Aviv Center & Beaches', 'Rothschild Boulevard, Dizengoff, city beaches and Carmel Market'),
 (4, 2, 'Tel Aviv Jaffa', 'Old Jaffa port, flea market and promenade'),
 (5, 3, 'Haifa & Carmel Ridge', 'Bahai Gardens, Louis Promenade, Carmel mountain and German Colony'),
 (6, 4, 'Be''er Sheva Old City', 'Negev Museum, Old City streets and Turkish railway station'),
 (7, 4, 'Be''er Sheva University & High-Tech Park', 'Ben-Gurion University campus and Gav-Yam high-tech park'),
 (8, 5, 'Kfar Saba Center & Park', 'City center, Kfar Saba Park and main commercial streets'),
 (9, 5, 'Kfar Saba Neighborhoods', 'Residential neighborhoods and main schools'),
 (10, 6, 'Nazareth Old City & Basilica', 'Basilica of the Annunciation, market streets and old city'),
 (11, 6, 'Nazareth Ridge Viewpoints', 'Scenic viewpoints over Jezreel Valley and surrounding hills'),
 (12, 7, 'Herzliya Marina & Beach', 'Herzliya marina, beaches and hotel strip'),
 (13, 7, 'Herzliya Hi-Tech & IDC', 'Business district and Reichman University (IDC Herzliya) area'),
 (14, 8, 'Rishon LeZion West & Beach', 'Western neighborhoods, mall area and coastline'),
 (15, 8, 'Rishon LeZion Old City', 'Historic center, Rothschild Street and wine cellars');

-- Curated spots per site (map): restaurants, viewpoints, markets (coords placeholder for catalog)
INSERT IGNORE INTO poi (poi_id, map_id, name, location_x, location_y, category, description, accessible) VALUES
 (200, 12, 'Herzliya Marina boardwalk', 0, 0, 'Promenade', 'Evening strolls along the yachts; casual cafés and sea breeze.', 1),
 (201, 12, 'Arena mall dining row', 0, 0, 'Restaurants', 'Sit-down and quick options clustered near the marina area.', 1),
 (202, 12, 'Acadia Beach', 0, 0, 'Beach', 'Popular city beach for a swim; busy on summer weekends.', 1),
 (203, 13, 'IDC Herzliya lawns', 0, 0, 'Campus', 'Green spaces around Reichman University for a relaxed break.', 1),
 (204, 13, 'Hi-tech cafés strip', 0, 0, 'Café', 'Morning coffee and light lunches between offices.', 1),
 (205, 1, 'Mahane Yehuda Market', 0, 0, 'Market & food', 'Produce by day; lively bars and street food after dark.', 0),
 (206, 1, 'Western Wall Plaza', 0, 0, 'Landmark', 'Historic plaza; plan extra time for entry and crowds.', 1),
 (207, 3, 'Carmel Market', 0, 0, 'Market', 'Spices and street-food energy.', 0),
 (208, 3, 'Rothschild strip', 0, 0, 'Walk', 'Shaded Bauhaus cafés.', 1),
 (210, 14, 'Rishon boardwalk', 0, 0, 'Waterfront', 'Sunset seaside walk.', 1),
 (211, 15, 'Rothbard heritage row', 0, 0, 'Historic', 'Wine heritage quarter.', 1),
 (220, 5, 'Bahai upper outlook', 0, 0, 'Viewpoint', 'Terraced gardens vantage.', 1),
 (221, 5, 'German Colony walk', 0, 0, 'Neighbourhood', 'Restaurants under the ridge.', 1),
 (222, 6, 'Old City lanes', 0, 0, 'Heritage', 'Ottoman quarter stroll.', 1),
 (223, 7, 'BGU main gate plaza', 0, 0, 'Campus', 'Student life and murals.', 1),
 (224, 8, 'Kfar Saba Park lawns', 0, 0, 'Park', 'Picnic lawns and playgrounds.', 1),
 (225, 8, 'Weizmann centre cafés', 0, 0, 'Café', 'Central meeting spots.', 1),
 (226, 10, 'Basilica square', 0, 0, 'Landmark', 'Pilgrim heart of Nazareth.', 1),
 (227, 10, 'Souk lanes', 0, 0, 'Market', 'Spice and sweets alleys.', 0);

-- One recommended tour per city (lowest tour_id used by the app)
INSERT IGNORE INTO tour (tour_id, city_id, description) VALUES
 (1, 1, 'Old Jerusalem in one flowing day: flavours, faith, and the ancient walls.'),
 (2, 2, 'Tel Aviv center pulse: iconic market walk, then leafy boulevard.'),
 (3, 3, 'Haifa in layers: Carmel views to warm neighbourhood dining.'),
 (4, 4, 'Beer Sheva contrast: revived old core to buzzing campus edge.'),
 (5, 5, 'Kfar Saba greenery then urban café rhythm.'),
 (6, 6, 'Sacred Basilica down into living market alleys.'),
 (7, 7, 'Herzliya sea-to-tech: marina air, a beach pause, then hi-tech cafés.'),
 (8, 8, 'Rishon modern shore, then storied inland streets.');

INSERT IGNORE INTO tour_stop (tour_id, poi_id, order_idx, recommended_minutes) VALUES
 (1, 205, 1, 90),
 (1, 206, 2, 75),
 (2, 207, 1, 60),
 (2, 208, 2, 45),
 (3, 220, 1, 50),
 (3, 221, 2, 55),
 (4, 222, 1, 40),
 (4, 223, 2, 50),
 (5, 224, 1, 55),
 (5, 225, 2, 40),
 (6, 226, 1, 65),
 (6, 227, 2, 50),
 (7, 200, 1, 45),
 (7, 202, 2, 60),
 (7, 204, 3, 40),
 (8, 210, 1, 50),
 (8, 211, 2, 45);
