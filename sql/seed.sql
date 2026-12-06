-- Reference match & stand seed for Sylhet International Cricket Stadium (BPL T20 + International Test)
-- Note: SchemaBootstrapper in sics-server also auto-seeds all 1,894 3D seat coordinates per match on first run.
USE sics_ticketing;

INSERT IGNORE INTO matches (id, title, format_type, match_date, venue) VALUES
(1, 'BPL T20 • Sylhet Strikers vs. Rangpur Riders', 'BPL_T20', '2026-12-18 18:30:00', 'Sylhet International Cricket Stadium'),
(2, 'International Test • Bangladesh vs. Sri Lanka', 'INTL_TEST', '2027-01-10 09:30:00', 'Sylhet International Cricket Stadium'),
(3, 'BPL T20 • Sylhet Strikers vs. Comilla Victorians', 'BPL_T20', '2026-12-21 13:30:00', 'Sylhet International Cricket Stadium');

INSERT IGNORE INTO stands (match_id, code, display_name, price_bdt, compass_side) VALUES
(1, 'GRAND_STAND_UPPER_EAST', 'Grand Stand (Upper East)', 2000, 'North'),
(1, 'GRAND_STAND_UPPER_WEST', 'Grand Stand (Upper West)', 2000, 'North'),
(1, 'GRAND_STAND_LOWER_EAST', 'Grand Stand (Lower East)', 2000, 'North'),
(1, 'GRAND_STAND_LOWER_WEST', 'Grand Stand (Lower West)', 2000, 'North'),
(1, 'CLUB_HOUSE_ZERO_WASTE', 'Club House (Zero Waste Zone)', 600, 'South-East'),
(1, 'CLUB_HOUSE_UPPER', 'Club House (Upper Zone)', 500, 'South-East'),
(1, 'SHAHEED_ABU_SAYED', 'Shaheed Abu Sayed Stand', 250, 'East'),
(1, 'SHAHEED_TURAB', 'Shaheed Turab Stand', 200, 'North-East'),
(1, 'WESTERN_GALLERY', 'Western Gallery', 200, 'South-West'),
(1, 'GREEN_GALLERY', 'Green Gallery (Green Hill Area)', 200, 'North-West'),
(2, 'GRAND_STAND_UPPER_EAST', 'Grand Stand (Upper East)', 1000, 'North'),
(2, 'GRAND_STAND_UPPER_WEST', 'Grand Stand (Upper West)', 1000, 'North'),
(2, 'GRAND_STAND_LOWER_EAST', 'Grand Stand (Lower East)', 1000, 'North'),
(2, 'GRAND_STAND_LOWER_WEST', 'Grand Stand (Lower West)', 1000, 'North'),
(2, 'CLUB_HOUSE_ZERO_WASTE', 'Club House (Zero Waste Zone)', 300, 'South-East'),
(2, 'CLUB_HOUSE_UPPER', 'Club House (Upper Zone)', 300, 'South-East'),
(2, 'SHAHEED_ABU_SAYED', 'Shaheed Abu Sayed Stand', 200, 'East'),
(2, 'SHAHEED_TURAB', 'Shaheed Turab Stand', 150, 'North-East'),
(2, 'WESTERN_GALLERY', 'Western Gallery', 100, 'South-West'),
(2, 'GREEN_GALLERY', 'Green Gallery (Green Hill Area)', 100, 'North-West');
