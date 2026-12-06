-- Test data for trying the whole app by hand: one owner with two companies (Toronto and Vancouver),
-- 3 depots, 10 vehicles, drivers, 37 customers, and orders for TOMORROW and the day after.
-- Every user's password is Password123 (same hash as seed-data.sql). Log in as test1@example.com.
--
-- Unlike seed-data.sql this file doesn't empty the database: it uses ids from 1001 up, and first deletes
-- whatever an earlier run left (including plans, routes and GPS made while testing), so you can re-run it
-- any time to start the test over:
--     sh scripts/db/seed-test1.sh
--
-- Dates are relative ("tomorrow" in each company's own timezone), so the data never goes stale: re-run it
-- the next day and the orders and shifts move with it.
--
-- Addresses are the 40 public places you listed, geocoded once with Geocodio (country=CA). 3 are depots,
-- the other 37 are customers named after the place. Phone numbers are 555-0xxx (reserved for fiction).
-- Customers have no email on purpose, so nothing real is sent while testing; add your own to try that.
--
-- Things to try, built into the data:
--   * Toronto has two depots far apart: each van should take the stops nearest its own depot.
--   * Toronto Zoo (2 pallets, 500 kg) is too heavy for Car T3 and the cargo bike can't carry pallets either.
--   * Some windows are strict (hard rule), some soft (late costs money), some orders have none.
--   * Car T3 and Car V3 have short shifts; Van S2 (spare) has no shifts at all.
--   * Cargo bike V4's shift tomorrow has no driver: publishing that route shows what happens without one.
--   * One cancelled order per company: it must never show up in planning.

BEGIN;

-- local_ts(1, '09:00', 'America/Toronto') = tomorrow 9:00 in Toronto, as a timestamptz (stored in UTC).
-- pg_temp: a throwaway function that disappears when this session ends.
CREATE FUNCTION pg_temp.local_ts(day_offset int, at_time text, tz text) RETURNS timestamptz
    LANGUAGE sql STABLE AS $$
    SELECT (((now() AT TIME ZONE tz)::date + day_offset) + at_time::time) AT TIME ZONE tz
$$;

-- ---- Remove an earlier run (children first, because of the foreign keys) ----
DELETE FROM notifications WHERE order_id IN (SELECT id FROM orders WHERE company_id IN (1001, 1002));
DELETE FROM gps_points WHERE vehicle_id IN (SELECT id FROM vehicles WHERE company_id IN (1001, 1002));
DELETE FROM vehicle_last_positions WHERE vehicle_id IN (SELECT id FROM vehicles WHERE company_id IN (1001, 1002));
DELETE FROM route_stops WHERE route_id IN (SELECT r.id FROM routes r JOIN plans p ON p.id = r.plan_id WHERE p.company_id IN (1001, 1002));
DELETE FROM routes WHERE plan_id IN (SELECT id FROM plans WHERE company_id IN (1001, 1002));
DELETE FROM plans WHERE company_id IN (1001, 1002);
DELETE FROM orders WHERE company_id IN (1001, 1002);              -- order_items go with them (ON DELETE CASCADE)
DELETE FROM items WHERE company_id IN (1001, 1002);
DELETE FROM customers WHERE company_id IN (1001, 1002);
DELETE FROM vehicle_shifts WHERE vehicle_id IN (SELECT id FROM vehicles WHERE company_id IN (1001, 1002));
DELETE FROM vehicles WHERE company_id IN (1001, 1002);
DELETE FROM depots WHERE company_id IN (1001, 1002);
DELETE FROM addresses WHERE company_id IN (1001, 1002);           -- travel_time_cache rows go with them
DELETE FROM companies WHERE id IN (1001, 1002);                   -- members and invitations go with them

DELETE FROM users WHERE email IN ('test1@example.com', 'tor.driver1@example.com', 'tor.driver2@example.com', 'tor.driver3@example.com', 'tor.driver4@example.com', 'tor.driver5@example.com', 'van.driver1@example.com', 'van.driver2@example.com', 'van.driver3@example.com');   -- refresh tokens go with them


-- ---- Users: the owner (1001), 5 Toronto drivers (1002-1006), 3 Vancouver drivers (1007-1009) ----
-- All have accepted the current terms, as if they'd signed up through the app.
INSERT INTO users (id, email, password_hash, full_name, phone, terms_version, terms_accepted_at) OVERRIDING SYSTEM VALUE VALUES
    (1001, 'test1@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Test One', '+14165550300', '2026-12-01', now()),
    (1002, 'tor.driver1@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Toronto Driver 1', '+14165550301', '2026-12-01', now()),
    (1003, 'tor.driver2@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Toronto Driver 2', '+14165550302', '2026-12-01', now()),
    (1004, 'tor.driver3@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Toronto Driver 3', '+14165550303', '2026-12-01', now()),
    (1005, 'tor.driver4@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Toronto Driver 4', '+14165550304', '2026-12-01', now()),
    (1006, 'tor.driver5@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Toronto Driver 5', '+14165550305', '2026-12-01', now()),
    (1007, 'van.driver1@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Vancouver Driver 1', '+16045550306', '2026-12-01', now()),
    (1008, 'van.driver2@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Vancouver Driver 2', '+16045550307', '2026-12-01', now()),
    (1009, 'van.driver3@example.com', '{bcrypt}$2a$10$Ff9y2EA9D.Mif641Magj5.7Ktd.Cl3uDwAXVt00CkudGZUR0wirvC', 'Vancouver Driver 3', '+16045550308', '2026-12-01', now());

INSERT INTO companies (id, name, timezone) OVERRIDING SYSTEM VALUE VALUES
    (1001, 'Test1 Toronto Deliveries', 'America/Toronto'),
    (1002, 'Test1 Vancouver Deliveries', 'America/Vancouver');

INSERT INTO company_members (company_id, user_id, role) VALUES
    (1001, 1001, 'owner'),
    (1002, 1001, 'owner'),
    (1001, 1002, 'driver'),
    (1001, 1003, 'driver'),
    (1001, 1004, 'driver'),
    (1001, 1005, 'driver'),
    (1001, 1006, 'driver'),
    (1002, 1007, 'driver'),
    (1002, 1008, 'driver'),
    (1002, 1009, 'driver');

-- ---- The 40 places, in the order you listed them ----
INSERT INTO addresses (id, company_id, raw_address, normalized_address, location, geocode_confidence, geocode_source) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, '290 Bremner Blvd, Toronto, ON M5V 3L9', '290 Bremner Blvd, Toronto, ON M5V 3L9', ST_SetSRID(ST_MakePoint(-79.386707, 43.641904), 4326)::geography, 1.00, 'geocodio'),   -- CN Tower
    (1002, 1001, '100 Queens Park, Toronto, ON M5S 2C6', '100 Queen''s Park, Toronto, ON M5S 2C6', ST_SetSRID(ST_MakePoint(-79.394212, 43.667795), 4326)::geography, 1.00, 'geocodio'),   -- Royal Ontario Museum
    (1003, 1001, '100 Queen St W, Toronto, ON M5H 2N2', '100 Queen St W, Toronto, ON M5H 2N2', ST_SetSRID(ST_MakePoint(-79.382497, 43.651504), 4326)::geography, 1.00, 'geocodio'),   -- Toronto City Hall
    (1004, 1001, '93 Front St E, Toronto, ON M5E 1C3', '93 Front St E, Toronto, ON M5E 1C3', ST_SetSRID(ST_MakePoint(-79.371698, 43.649225), 4326)::geography, 1.00, 'geocodio'),   -- St. Lawrence Market
    (1005, 1001, '317 Dundas St W, Toronto, ON M5T 1G4', '317 Dundas St W, Toronto, ON M5T 1G4', ST_SetSRID(ST_MakePoint(-79.391454, 43.654328), 4326)::geography, 1.00, 'geocodio'),   -- Art Gallery of Ontario
    (1006, 1001, '1 Austin Terrace, Toronto, ON M5R 1X8', '1 Austin Ter, Toronto, ON M5R 1X8', ST_SetSRID(ST_MakePoint(-79.409524, 43.678113), 4326)::geography, 1.00, 'geocodio'),   -- Casa Loma
    (1007, 1001, '1 Blue Jays Way, Toronto, ON M5V 1J1', '1 Blue Jays Way, Toronto, ON M5V 1J1', ST_SetSRID(ST_MakePoint(-79.391553, 43.641609), 4326)::geography, 1.00, 'geocodio'),   -- Rogers Centre
    (1008, 1001, '40 Bay St, Toronto, ON M5J 2X2', '40 Bay St, Toronto, ON M5J 2X2', ST_SetSRID(ST_MakePoint(-79.377975, 43.643878), 4326)::geography, 1.00, 'geocodio'),   -- Scotiabank Arena
    (1009, 1001, '65 Front St W, Toronto, ON M5J 1E6', '65 Front St W, Toronto, ON M5J 1E6', ST_SetSRID(ST_MakePoint(-79.380544, 43.645464), 4326)::geography, 1.00, 'geocodio'),   -- Union Station
    (1010, 1001, '789 Yonge St, Toronto, ON M4W 2G8', '789 Yonge St, Toronto, ON M4W 2G8', ST_SetSRID(ST_MakePoint(-79.38667, 43.671879), 4326)::geography, 1.00, 'geocodio'),   -- Toronto Reference Library
    (1011, 1001, '220 Yonge St, Toronto, ON M5B 2H1', '220 Yonge St, Toronto, ON M5B 2H1', ST_SetSRID(ST_MakePoint(-79.379922, 43.653734), 4326)::geography, 1.00, 'geocodio'),   -- CF Toronto Eaton Centre
    (1012, 1001, '55 Mill St, Toronto, ON M5A 3C4', '55 Mill St, Toronto, ON M5A 3C4', ST_SetSRID(ST_MakePoint(-79.359662, 43.650639), 4326)::geography, 1.00, 'geocodio'),   -- Distillery District
    (1013, 1001, '30 Yonge St, Toronto, ON M5E 1X8', '30 Yonge St, Toronto, ON M5E 1X8', ST_SetSRID(ST_MakePoint(-79.377583, 43.647058), 4326)::geography, 1.00, 'geocodio'),   -- Hockey Hall of Fame
    (1014, 1001, '327 Bloor St W, Toronto, ON M5S 1W7', '327 Bloor St W, Toronto, ON M5S 1W7', ST_SetSRID(ST_MakePoint(-79.400348, 43.667176), 4326)::geography, 1.00, 'geocodio'),   -- Bata Shoe Museum
    (1015, 1001, '550 Bayview Ave, Toronto, ON M4W 3X8', '550 Bayview Ave, Toronto, ON M4W 3X8', ST_SetSRID(ST_MakePoint(-79.365628, 43.683783), 4326)::geography, 1.00, 'geocodio'),   -- Evergreen Brick Works
    (1016, 1001, '3401 Dufferin St, Toronto, ON M6A 2T9', '3401 Dufferin St, North York, ON M6A 2T9', ST_SetSRID(ST_MakePoint(-79.451664, 43.726016), 4326)::geography, 1.00, 'geocodio'),   -- Yorkdale Shopping Centre
    (1017, 1001, '1800 Sheppard Ave E, North York, ON M2J 5A7', '1800 Sheppard Ave E, North York, ON M2J 5A7', ST_SetSRID(ST_MakePoint(-79.346705, 43.77525), 4326)::geography, 1.00, 'geocodio'),   -- CF Fairview Mall
    (1018, 1001, '300 Borough Dr, Scarborough, ON M1P 4P5', '300 Borough Dr, Scarborough, ON M1P 4P5', ST_SetSRID(ST_MakePoint(-79.258221, 43.776228), 4326)::geography, 1.00, 'geocodio'),   -- Scarborough Town Centre
    (1019, 1001, '25 The West Mall, Etobicoke, ON M9C 1B8', '25 The West Mall, Etobicoke, ON M9C 1B8', ST_SetSRID(ST_MakePoint(-79.557402, 43.611891), 4326)::geography, 1.00, 'geocodio'),   -- CF Sherway Gardens
    (1020, 1001, '2000 Meadowvale Rd, Toronto, ON M1B 5K7', '2000 Meadowvale Rd, Scarborough, ON M1B 5K7', ST_SetSRID(ST_MakePoint(-79.178342, 43.823871), 4326)::geography, 1.00, 'geocodio'),   -- Toronto Zoo
    (1021, 1002, '750 Hornby St, Vancouver, BC V6Z 2H7', '750 Hornby St, Vancouver, BC V6Z 2H7', ST_SetSRID(ST_MakePoint(-123.120085, 49.2836), 4326)::geography, 1.00, 'geocodio'),   -- Vancouver Art Gallery
    (1022, 1002, '999 Canada Pl, Vancouver, BC V6C 3T4', '999 Canada Pl, Vancouver, BC V6C 3T4', ST_SetSRID(ST_MakePoint(-123.112446, 49.287828), 4326)::geography, 1.00, 'geocodio'),   -- Canada Place
    (1023, 1002, '350 W Georgia St, Vancouver, BC V6B 6B1', '350 W Georgia St, Vancouver, BC V6B 6B1', ST_SetSRID(ST_MakePoint(-123.115556, 49.279698), 4326)::geography, 1.00, 'geocodio'),   -- Vancouver Public Library Central
    (1024, 1002, '800 Griffiths Way, Vancouver, BC V6B 6G1', '800 Griffiths Way, Vancouver, BC V6B 6G1', ST_SetSRID(ST_MakePoint(-123.109074, 49.277643), 4326)::geography, 1.00, 'geocodio'),   -- Rogers Arena
    (1025, 1002, '777 Pacific Blvd, Vancouver, BC V6B 4Y8', '750 Pacific Blvd, Vancouver, BC V6B 4Y8', ST_SetSRID(ST_MakePoint(-123.109269, 49.274339), 4326)::geography, 0.87, 'geocodio'),   -- BC Place
    (1026, 1002, '1455 Quebec St, Vancouver, BC V6A 3Z7', '1455 Quebec St, Vancouver, BC V6A 3Z7', ST_SetSRID(ST_MakePoint(-123.103667, 49.273743), 4326)::geography, 1.00, 'geocodio'),   -- Science World
    (1027, 1002, '1669 Johnston St, Vancouver, BC V6H 3R9', '1669 Johnston St, Vancouver, BC V6H 3R9', ST_SetSRID(ST_MakePoint(-123.135882, 49.27242), 4326)::geography, 1.00, 'geocodio'),   -- Granville Island Public Market
    (1028, 1002, '453 W 12th Ave, Vancouver, BC V5Y 1V4', '453 12th Ave W, Vancouver, BC V5Y 1V4', ST_SetSRID(ST_MakePoint(-123.113949, 49.261315), 4326)::geography, 0.92, 'geocodio'),   -- Vancouver City Hall
    (1029, 1002, '601 W Cordova St, Vancouver, BC V6B 1G1', '601 Cordova St W, Vancouver, BC V6B 1G1', ST_SetSRID(ST_MakePoint(-123.111943, 49.285207), 4326)::geography, 0.91, 'geocodio'),   -- Waterfront Station
    (1030, 1002, '701 W Georgia St, Vancouver, BC V7Y 1G5', '701 Georgia St W, Vancouver, BC V7Y 1G5', ST_SetSRID(ST_MakePoint(-123.118227, 49.282358), 4326)::geography, 0.91, 'geocodio'),   -- CF Pacific Centre
    (1031, 1002, '6393 NW Marine Dr, Vancouver, BC V6T 1Z2', 'Marine Dr NW, Vancouver, BC V6T 1Z2', ST_SetSRID(ST_MakePoint(-123.252305, 49.274345), 4326)::geography, 0.61, 'geocodio'),   -- Museum of Anthropology at UBC
    (1032, 1002, '578 Carrall St, Vancouver, BC V6B 5K2', '578 Carrall St, Vancouver, BC V6B 5K2', ST_SetSRID(ST_MakePoint(-123.103465, 49.279781), 4326)::geography, 1.00, 'geocodio'),   -- Dr. Sun Yat-Sen Classical Chinese Garden
    (1033, 1002, '5251 Oak St, Vancouver, BC V6M 4H1', '5316 Oak St, Vancouver, BC V6M 4H1', ST_SetSRID(ST_MakePoint(-123.127601, 49.237203), 4326)::geography, 0.83, 'geocodio'),   -- VanDusen Botanical Garden
    (1034, 1002, '4600 Cambie St, Vancouver, BC V5Z 2Z1', '4621 Cambie St, Vancouver, BC V5Z 2Z1', ST_SetSRID(ST_MakePoint(-123.117921, 49.243844), 4326)::geography, 0.87, 'geocodio'),   -- Bloedel Conservatory
    (1035, 1002, '845 Avison Way, Vancouver, BC V6G 3E2', '845 Avison Way, Vancouver, BC V6G 3E2', ST_SetSRID(ST_MakePoint(-123.140759, 49.295637), 4326)::geography, 1.00, 'geocodio'),   -- Vancouver Aquarium
    (1036, 1002, '899 W 12th Ave, Vancouver, BC V5Z 1M9', '899 12th Ave W, Vancouver, BC V5Z 1M9', ST_SetSRID(ST_MakePoint(-123.123612, 49.261471), 4326)::geography, 0.92, 'geocodio'),   -- Vancouver General Hospital
    (1037, 1002, '2901 E Hastings St, Vancouver, BC V5K 5J1', '2901 E Hastings St, Vancouver, BC V5K 5J1', ST_SetSRID(ST_MakePoint(-123.041339, 49.280662), 4326)::geography, 1.00, 'geocodio'),   -- PNE / Hastings Park
    (1038, 1002, '1905 Ogden Ave, Vancouver, BC V6J 1A3', '1905 Ogden Ave, Vancouver, BC V6J 1A3', ST_SetSRID(ST_MakePoint(-123.147021, 49.27885), 4326)::geography, 1.00, 'geocodio'),   -- Vancouver Maritime Museum
    (1039, 1002, '2305 Cornwall Ave, Vancouver, BC V6K 1B6', '2305 Cornwall Ave, Vancouver, BC V6K 1B6', ST_SetSRID(ST_MakePoint(-123.157541, 49.272779), 4326)::geography, 1.00, 'geocodio'),   -- Kitsilano Pool
    (1040, 1002, '1150 Station St, Vancouver, BC V6A 4C7', '1150 Station St, Vancouver, BC V6A 4C7', ST_SetSRID(ST_MakePoint(-123.098344, 49.274884), 4326)::geography, 1.00, 'geocodio');   -- Pacific Central Station

-- ---- 3 depots: Toronto gets two far apart (downtown and Scarborough), Vancouver one ----
INSERT INTO depots (id, company_id, name, address_id) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 'Downtown depot (Rogers Centre)', 1007),
    (1002, 1001, 'Scarborough depot (Town Centre)', 1018),
    (1003, 1002, 'Vancouver depot (Pacific Central Station)', 1040);

-- ---- 10 vehicles: 6 in Toronto (4 downtown, 2 Scarborough), 4 in Vancouver ----
INSERT INTO vehicles (id, company_id, name, type, capacity_kg, capacity_m3, home_depot_id, active) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 'Van T1', 'van', 800.00, 6.000, 1001, true),
    (1002, 1001, 'Van T2', 'van', 800.00, 6.000, 1001, true),
    (1003, 1001, 'Car T3', 'car', 150.00, 0.600, 1001, true),
    (1004, 1001, 'Truck T4', 'truck', 2000.00, 15.000, 1001, true),
    (1005, 1001, 'Van S1', 'van', 800.00, 6.000, 1002, true),
    (1006, 1001, 'Van S2 (spare)', 'van', 800.00, 6.000, 1002, true),
    (1007, 1002, 'Van V1', 'van', 700.00, 5.500, 1003, true),
    (1008, 1002, 'Van V2', 'van', 700.00, 5.500, 1003, true),
    (1009, 1002, 'Car V3', 'car', 150.00, 0.600, 1003, true),
    (1010, 1002, 'Cargo bike V4', 'motorbike', 40.00, 0.150, 1003, true);

-- ---- Shifts: tomorrow (day 1) and the day after (day 2), in each company's local time ----
INSERT INTO vehicle_shifts (id, vehicle_id, driver_user_id, start_at, end_at) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 1002, pg_temp.local_ts(1, '08:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto')),   -- day 1, Van T1, Toronto Driver 1, 08:00-16:00
    (1002, 1002, 1003, pg_temp.local_ts(1, '08:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto')),   -- day 1, Van T2, Toronto Driver 2, 08:00-16:00
    (1003, 1003, 1004, pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '14:00', 'America/Toronto')),   -- day 1, Car T3, Toronto Driver 3, 10:00-14:00
    (1004, 1004, 1005, pg_temp.local_ts(1, '07:00', 'America/Toronto'), pg_temp.local_ts(1, '15:00', 'America/Toronto')),   -- day 1, Truck T4, Toronto Driver 4, 07:00-15:00
    (1005, 1005, 1006, pg_temp.local_ts(1, '08:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto')),   -- day 1, Van S1, Toronto Driver 5, 08:00-16:00
    (1006, 1007, 1007, pg_temp.local_ts(1, '08:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver')),   -- day 1, Van V1, Vancouver Driver 1, 08:00-16:00
    (1007, 1008, 1008, pg_temp.local_ts(1, '08:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver')),   -- day 1, Van V2, Vancouver Driver 2, 08:00-16:00
    (1008, 1009, 1009, pg_temp.local_ts(1, '09:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver')),   -- day 1, Car V3, Vancouver Driver 3, 09:00-13:00
    (1009, 1010, NULL, pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '14:00', 'America/Vancouver')),   -- day 1, Cargo bike V4, no driver yet, 10:00-14:00
    (1010, 1001, 1002, pg_temp.local_ts(2, '08:00', 'America/Toronto'), pg_temp.local_ts(2, '16:00', 'America/Toronto')),   -- day 2, Van T1, Toronto Driver 1, 08:00-16:00
    (1011, 1004, 1005, pg_temp.local_ts(2, '07:00', 'America/Toronto'), pg_temp.local_ts(2, '15:00', 'America/Toronto')),   -- day 2, Truck T4, Toronto Driver 4, 07:00-15:00
    (1012, 1005, 1006, pg_temp.local_ts(2, '09:00', 'America/Toronto'), pg_temp.local_ts(2, '17:00', 'America/Toronto')),   -- day 2, Van S1, Toronto Driver 5, 09:00-17:00
    (1013, 1007, 1007, pg_temp.local_ts(2, '08:00', 'America/Vancouver'), pg_temp.local_ts(2, '16:00', 'America/Vancouver')),   -- day 2, Van V1, Vancouver Driver 1, 08:00-16:00
    (1014, 1009, 1008, pg_temp.local_ts(2, '08:00', 'America/Vancouver'), pg_temp.local_ts(2, '16:00', 'America/Vancouver'));   -- day 2, Car V3, Vancouver Driver 2, 08:00-16:00

-- ---- 37 customers, named after their place; each one's default address is that place ----
INSERT INTO customers (id, company_id, name, phone, email, default_address_id) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 'CN Tower', '+14165550400', NULL, 1001),
    (1002, 1001, 'Royal Ontario Museum', '+14165550401', NULL, 1002),
    (1003, 1001, 'Toronto City Hall', '+14165550402', NULL, 1003),
    (1004, 1001, 'St. Lawrence Market', '+14165550403', NULL, 1004),
    (1005, 1001, 'Art Gallery of Ontario', '+14165550404', NULL, 1005),
    (1006, 1001, 'Casa Loma', '+14165550405', NULL, 1006),
    (1007, 1001, 'Scotiabank Arena', '+14165550406', NULL, 1008),
    (1008, 1001, 'Union Station', '+14165550407', NULL, 1009),
    (1009, 1001, 'Toronto Reference Library', '+14165550408', NULL, 1010),
    (1010, 1001, 'CF Toronto Eaton Centre', '+14165550409', NULL, 1011),
    (1011, 1001, 'Distillery District', '+14165550410', NULL, 1012),
    (1012, 1001, 'Hockey Hall of Fame', '+14165550411', NULL, 1013),
    (1013, 1001, 'Bata Shoe Museum', '+14165550412', NULL, 1014),
    (1014, 1001, 'Evergreen Brick Works', '+14165550413', NULL, 1015),
    (1015, 1001, 'Yorkdale Shopping Centre', '+14165550414', NULL, 1016),
    (1016, 1001, 'CF Fairview Mall', '+14165550415', NULL, 1017),
    (1017, 1001, 'CF Sherway Gardens', '+14165550416', NULL, 1019),
    (1018, 1001, 'Toronto Zoo', '+14165550417', NULL, 1020),
    (1019, 1002, 'Vancouver Art Gallery', '+16045550418', NULL, 1021),
    (1020, 1002, 'Canada Place', '+16045550419', NULL, 1022),
    (1021, 1002, 'Vancouver Public Library Central', '+16045550420', NULL, 1023),
    (1022, 1002, 'Rogers Arena', '+16045550421', NULL, 1024),
    (1023, 1002, 'BC Place', '+16045550422', NULL, 1025),
    (1024, 1002, 'Science World', '+16045550423', NULL, 1026),
    (1025, 1002, 'Granville Island Public Market', '+16045550424', NULL, 1027),
    (1026, 1002, 'Vancouver City Hall', '+16045550425', NULL, 1028),
    (1027, 1002, 'Waterfront Station', '+16045550426', NULL, 1029),
    (1028, 1002, 'CF Pacific Centre', '+16045550427', NULL, 1030),
    (1029, 1002, 'Museum of Anthropology at UBC', '+16045550428', NULL, 1031),
    (1030, 1002, 'Dr. Sun Yat-Sen Classical Chinese Garden', '+16045550429', NULL, 1032),
    (1031, 1002, 'VanDusen Botanical Garden', '+16045550430', NULL, 1033),
    (1032, 1002, 'Bloedel Conservatory', '+16045550431', NULL, 1034),
    (1033, 1002, 'Vancouver Aquarium', '+16045550432', NULL, 1035),
    (1034, 1002, 'Vancouver General Hospital', '+16045550433', NULL, 1036),
    (1035, 1002, 'PNE / Hastings Park', '+16045550434', NULL, 1037),
    (1036, 1002, 'Vancouver Maritime Museum', '+16045550435', NULL, 1038),
    (1037, 1002, 'Kitsilano Pool', '+16045550436', NULL, 1039);

-- ---- The same 4 items in both companies ----
INSERT INTO items (id, company_id, sku, name, weight_kg, volume_m3) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 'BOX-S', 'Small parcel', 2.000, 0.0100),
    (1002, 1001, 'BOX-M', 'Medium box', 8.000, 0.0400),
    (1003, 1001, 'BOX-L', 'Large box', 20.000, 0.1200),
    (1004, 1001, 'PALLET', 'Pallet of stock', 250.000, 1.2000),
    (1005, 1002, 'BOX-S', 'Small parcel', 2.000, 0.0100),
    (1006, 1002, 'BOX-M', 'Medium box', 8.000, 0.0400),
    (1007, 1002, 'BOX-L', 'Large box', 20.000, 0.1200),
    (1008, 1002, 'PALLET', 'Pallet of stock', 250.000, 1.2000);

-- ---- Orders: every customer tomorrow, 8 per company the day after, 1 cancelled per company ----
-- total_weight_kg is filled in from the lines below.
INSERT INTO orders (id, company_id, customer_id, address_id, status, window_start, window_end, window_strict, service_minutes, total_weight_kg, notes) OVERRIDING SYSTEM VALUE VALUES
    (1001, 1001, 1001, 1001, 'pending', pg_temp.local_ts(1, '09:00', 'America/Toronto'), pg_temp.local_ts(1, '11:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 1, CN Tower, 09:00-11:00 strict
    (1002, 1001, 1002, 1002, 'pending', pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '13:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 1, Royal Ontario Museum, 10:00-13:00 soft
    (1003, 1001, 1003, 1003, 'pending', pg_temp.local_ts(1, '13:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto'), false, 10, 0, NULL),   -- day 1, Toronto City Hall, 13:00-16:00 soft
    (1004, 1001, 1004, 1004, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, St. Lawrence Market, any time
    (1005, 1001, 1005, 1005, 'pending', pg_temp.local_ts(1, '14:00', 'America/Toronto'), pg_temp.local_ts(1, '15:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 1, Art Gallery of Ontario, 14:00-15:00 strict
    (1006, 1001, 1006, 1006, 'pending', pg_temp.local_ts(1, '09:00', 'America/Toronto'), pg_temp.local_ts(1, '11:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 1, Casa Loma, 09:00-11:00 strict
    (1007, 1001, 1007, 1008, 'pending', pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '13:00', 'America/Toronto'), false, 10, 0, NULL),   -- day 1, Scotiabank Arena, 10:00-13:00 soft
    (1008, 1001, 1008, 1009, 'pending', pg_temp.local_ts(1, '13:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto'), false, 5, 0, 'Call before arriving'),   -- day 1, Union Station, 13:00-16:00 soft
    (1009, 1001, 1009, 1010, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, Toronto Reference Library, any time
    (1010, 1001, 1010, 1011, 'pending', pg_temp.local_ts(1, '14:00', 'America/Toronto'), pg_temp.local_ts(1, '15:00', 'America/Toronto'), true, 5, 0, 'Loading dock off Dundas St'),   -- day 1, CF Toronto Eaton Centre, 14:00-15:00 strict
    (1011, 1001, 1011, 1012, 'pending', pg_temp.local_ts(1, '09:00', 'America/Toronto'), pg_temp.local_ts(1, '11:00', 'America/Toronto'), true, 10, 0, NULL),   -- day 1, Distillery District, 09:00-11:00 strict
    (1012, 1001, 1012, 1013, 'pending', pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '13:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 1, Hockey Hall of Fame, 10:00-13:00 soft
    (1013, 1001, 1013, 1014, 'pending', pg_temp.local_ts(1, '13:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 1, Bata Shoe Museum, 13:00-16:00 soft
    (1014, 1001, 1014, 1015, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, Evergreen Brick Works, any time
    (1015, 1001, 1015, 1016, 'pending', pg_temp.local_ts(1, '14:00', 'America/Toronto'), pg_temp.local_ts(1, '15:00', 'America/Toronto'), true, 10, 0, NULL),   -- day 1, Yorkdale Shopping Centre, 14:00-15:00 strict
    (1016, 1001, 1016, 1017, 'pending', pg_temp.local_ts(1, '09:00', 'America/Toronto'), pg_temp.local_ts(1, '11:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 1, CF Fairview Mall, 09:00-11:00 strict
    (1017, 1001, 1017, 1019, 'pending', pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '13:00', 'America/Toronto'), false, 15, 0, NULL),   -- day 1, CF Sherway Gardens, 10:00-13:00 soft
    (1018, 1001, 1018, 1020, 'pending', pg_temp.local_ts(1, '13:00', 'America/Toronto'), pg_temp.local_ts(1, '16:00', 'America/Toronto'), false, 15, 0, 'Deliver to the service gate, not the main entrance'),   -- day 1, Toronto Zoo, 13:00-16:00 soft
    (1019, 1001, 1001, 1001, 'pending', pg_temp.local_ts(2, '13:00', 'America/Toronto'), pg_temp.local_ts(2, '16:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 2, CN Tower, 13:00-16:00 soft
    (1020, 1001, 1003, 1003, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 2, Toronto City Hall, any time
    (1021, 1001, 1005, 1005, 'pending', pg_temp.local_ts(2, '14:00', 'America/Toronto'), pg_temp.local_ts(2, '15:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 2, Art Gallery of Ontario, 14:00-15:00 strict
    (1022, 1001, 1007, 1008, 'pending', pg_temp.local_ts(2, '09:00', 'America/Toronto'), pg_temp.local_ts(2, '11:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 2, Scotiabank Arena, 09:00-11:00 strict
    (1023, 1001, 1009, 1010, 'pending', pg_temp.local_ts(2, '10:00', 'America/Toronto'), pg_temp.local_ts(2, '13:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 2, Toronto Reference Library, 10:00-13:00 soft
    (1024, 1001, 1011, 1012, 'pending', pg_temp.local_ts(2, '13:00', 'America/Toronto'), pg_temp.local_ts(2, '16:00', 'America/Toronto'), false, 5, 0, NULL),   -- day 2, Distillery District, 13:00-16:00 soft
    (1025, 1001, 1013, 1014, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 2, Bata Shoe Museum, any time
    (1026, 1001, 1015, 1016, 'pending', pg_temp.local_ts(2, '14:00', 'America/Toronto'), pg_temp.local_ts(2, '15:00', 'America/Toronto'), true, 5, 0, NULL),   -- day 2, Yorkdale Shopping Centre, 14:00-15:00 strict
    (1027, 1001, 1002, 1002, 'cancelled', pg_temp.local_ts(1, '10:00', 'America/Toronto'), pg_temp.local_ts(1, '13:00', 'America/Toronto'), false, 5, 0, 'Customer cancelled by phone'),   -- day 1, Royal Ontario Museum, 10:00-13:00 soft, cancelled
    (1028, 1002, 1019, 1021, 'pending', pg_temp.local_ts(1, '09:00', 'America/Vancouver'), pg_temp.local_ts(1, '11:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 1, Vancouver Art Gallery, 09:00-11:00 strict
    (1029, 1002, 1020, 1022, 'pending', pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver'), false, 5, 0, 'Loading bay on the east side'),   -- day 1, Canada Place, 10:00-13:00 soft
    (1030, 1002, 1021, 1023, 'pending', pg_temp.local_ts(1, '13:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver'), false, 10, 0, NULL),   -- day 1, Vancouver Public Library Central, 13:00-16:00 soft
    (1031, 1002, 1022, 1024, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, Rogers Arena, any time
    (1032, 1002, 1023, 1025, 'pending', pg_temp.local_ts(1, '14:00', 'America/Vancouver'), pg_temp.local_ts(1, '15:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 1, BC Place, 14:00-15:00 strict
    (1033, 1002, 1024, 1026, 'pending', pg_temp.local_ts(1, '09:00', 'America/Vancouver'), pg_temp.local_ts(1, '11:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 1, Science World, 09:00-11:00 strict
    (1034, 1002, 1025, 1027, 'pending', pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver'), false, 10, 0, 'Before the market opens'),   -- day 1, Granville Island Public Market, 10:00-13:00 soft
    (1035, 1002, 1026, 1028, 'pending', pg_temp.local_ts(1, '13:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 1, Vancouver City Hall, 13:00-16:00 soft
    (1036, 1002, 1027, 1029, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, Waterfront Station, any time
    (1037, 1002, 1028, 1030, 'pending', pg_temp.local_ts(1, '14:00', 'America/Vancouver'), pg_temp.local_ts(1, '15:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 1, CF Pacific Centre, 14:00-15:00 strict
    (1038, 1002, 1029, 1031, 'pending', pg_temp.local_ts(1, '09:00', 'America/Vancouver'), pg_temp.local_ts(1, '11:00', 'America/Vancouver'), true, 15, 0, NULL),   -- day 1, Museum of Anthropology at UBC, 09:00-11:00 strict
    (1039, 1002, 1030, 1032, 'pending', pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 1, Dr. Sun Yat-Sen Classical Chinese Garden, 10:00-13:00 soft
    (1040, 1002, 1031, 1033, 'pending', pg_temp.local_ts(1, '13:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 1, VanDusen Botanical Garden, 13:00-16:00 soft
    (1041, 1002, 1032, 1034, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 1, Bloedel Conservatory, any time
    (1042, 1002, 1033, 1035, 'pending', pg_temp.local_ts(1, '14:00', 'America/Vancouver'), pg_temp.local_ts(1, '15:00', 'America/Vancouver'), true, 10, 0, NULL),   -- day 1, Vancouver Aquarium, 14:00-15:00 strict
    (1043, 1002, 1034, 1036, 'pending', pg_temp.local_ts(1, '09:00', 'America/Vancouver'), pg_temp.local_ts(1, '11:00', 'America/Vancouver'), true, 5, 0, 'Receiving dock, ask for stores'),   -- day 1, Vancouver General Hospital, 09:00-11:00 strict
    (1044, 1002, 1035, 1037, 'pending', pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver'), false, 15, 0, NULL),   -- day 1, PNE / Hastings Park, 10:00-13:00 soft
    (1045, 1002, 1036, 1038, 'pending', pg_temp.local_ts(1, '13:00', 'America/Vancouver'), pg_temp.local_ts(1, '16:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 1, Vancouver Maritime Museum, 13:00-16:00 soft
    (1046, 1002, 1037, 1039, 'pending', NULL, NULL, false, 10, 0, NULL),   -- day 1, Kitsilano Pool, any time
    (1047, 1002, 1019, 1021, 'pending', pg_temp.local_ts(2, '13:00', 'America/Vancouver'), pg_temp.local_ts(2, '16:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 2, Vancouver Art Gallery, 13:00-16:00 soft
    (1048, 1002, 1021, 1023, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 2, Vancouver Public Library Central, any time
    (1049, 1002, 1023, 1025, 'pending', pg_temp.local_ts(2, '14:00', 'America/Vancouver'), pg_temp.local_ts(2, '15:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 2, BC Place, 14:00-15:00 strict
    (1050, 1002, 1025, 1027, 'pending', pg_temp.local_ts(2, '09:00', 'America/Vancouver'), pg_temp.local_ts(2, '11:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 2, Granville Island Public Market, 09:00-11:00 strict
    (1051, 1002, 1027, 1029, 'pending', pg_temp.local_ts(2, '10:00', 'America/Vancouver'), pg_temp.local_ts(2, '13:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 2, Waterfront Station, 10:00-13:00 soft
    (1052, 1002, 1029, 1031, 'pending', pg_temp.local_ts(2, '13:00', 'America/Vancouver'), pg_temp.local_ts(2, '16:00', 'America/Vancouver'), false, 5, 0, NULL),   -- day 2, Museum of Anthropology at UBC, 13:00-16:00 soft
    (1053, 1002, 1031, 1033, 'pending', NULL, NULL, false, 5, 0, NULL),   -- day 2, VanDusen Botanical Garden, any time
    (1054, 1002, 1033, 1035, 'pending', pg_temp.local_ts(2, '14:00', 'America/Vancouver'), pg_temp.local_ts(2, '15:00', 'America/Vancouver'), true, 5, 0, NULL),   -- day 2, Vancouver Aquarium, 14:00-15:00 strict
    (1055, 1002, 1020, 1022, 'cancelled', pg_temp.local_ts(1, '10:00', 'America/Vancouver'), pg_temp.local_ts(1, '13:00', 'America/Vancouver'), false, 5, 0, 'Customer cancelled by phone');   -- day 1, Canada Place, 10:00-13:00 soft, cancelled

INSERT INTO order_items (order_id, item_id, quantity) VALUES
    (1001, 1002, 3),
    (1002, 1001, 5),
    (1002, 1002, 1),
    (1003, 1003, 2),
    (1004, 1001, 2),
    (1005, 1002, 2),
    (1005, 1003, 1),
    (1006, 1003, 4),
    (1007, 1002, 3),
    (1008, 1001, 5),
    (1008, 1002, 1),
    (1009, 1003, 2),
    (1010, 1001, 2),
    (1011, 1002, 2),
    (1011, 1003, 1),
    (1012, 1003, 4),
    (1013, 1002, 3),
    (1014, 1001, 5),
    (1014, 1002, 1),
    (1015, 1003, 2),
    (1016, 1001, 2),
    (1017, 1004, 1),
    (1018, 1004, 2),
    (1019, 1001, 2),
    (1020, 1002, 2),
    (1020, 1003, 1),
    (1021, 1003, 4),
    (1022, 1002, 3),
    (1023, 1001, 5),
    (1023, 1002, 1),
    (1024, 1003, 2),
    (1025, 1001, 2),
    (1026, 1002, 2),
    (1026, 1003, 1),
    (1027, 1001, 1),
    (1028, 1006, 3),
    (1029, 1005, 5),
    (1029, 1006, 1),
    (1030, 1007, 2),
    (1031, 1005, 2),
    (1032, 1006, 2),
    (1032, 1007, 1),
    (1033, 1007, 4),
    (1034, 1006, 3),
    (1035, 1005, 5),
    (1035, 1006, 1),
    (1036, 1007, 2),
    (1037, 1005, 2),
    (1038, 1008, 1),
    (1039, 1007, 4),
    (1040, 1006, 3),
    (1041, 1005, 5),
    (1041, 1006, 1),
    (1042, 1007, 2),
    (1043, 1005, 2),
    (1044, 1008, 1),
    (1044, 1007, 3),
    (1045, 1007, 4),
    (1046, 1006, 3),
    (1047, 1005, 2),
    (1048, 1006, 2),
    (1048, 1007, 1),
    (1049, 1007, 4),
    (1050, 1006, 3),
    (1051, 1005, 5),
    (1051, 1006, 1),
    (1052, 1007, 2),
    (1053, 1005, 2),
    (1054, 1006, 2),
    (1054, 1007, 1),
    (1055, 1005, 1);

-- Same calculation as Order.recalculateTotalWeight(): sum of unit weight * quantity, 2 decimals
UPDATE orders o SET total_weight_kg = (
    SELECT round(sum(i.weight_kg * oi.quantity), 2)
    FROM order_items oi JOIN items i ON i.id = oi.item_id
    WHERE oi.order_id = o.id
)
WHERE o.company_id IN (1001, 1002);

-- Move each id sequence past the ids written above (GREATEST: never move one backwards)

SELECT setval(pg_get_serial_sequence('users', 'id'), GREATEST((SELECT max(id) FROM users), nextval(pg_get_serial_sequence('users', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('companies', 'id'), GREATEST((SELECT max(id) FROM companies), nextval(pg_get_serial_sequence('companies', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('addresses', 'id'), GREATEST((SELECT max(id) FROM addresses), nextval(pg_get_serial_sequence('addresses', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('depots', 'id'), GREATEST((SELECT max(id) FROM depots), nextval(pg_get_serial_sequence('depots', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('vehicles', 'id'), GREATEST((SELECT max(id) FROM vehicles), nextval(pg_get_serial_sequence('vehicles', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('vehicle_shifts', 'id'), GREATEST((SELECT max(id) FROM vehicle_shifts), nextval(pg_get_serial_sequence('vehicle_shifts', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('customers', 'id'), GREATEST((SELECT max(id) FROM customers), nextval(pg_get_serial_sequence('customers', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('items', 'id'), GREATEST((SELECT max(id) FROM items), nextval(pg_get_serial_sequence('items', 'id')) - 1));
SELECT setval(pg_get_serial_sequence('orders', 'id'), GREATEST((SELECT max(id) FROM orders), nextval(pg_get_serial_sequence('orders', 'id')) - 1));

COMMIT;
