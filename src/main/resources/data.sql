INSERT INTO trips (source, destination, bus_name, bus_type, departure_time, arrival_time, fare, total_seats)
SELECT 'Indore', 'Bhopal', 'BusEase Express 1', 'AC', '2026-09-20 08:00:00', '2026-09-20 12:00:00', 450.00, 10
WHERE NOT EXISTS (SELECT 1 FROM trips);

INSERT INTO trips (source, destination, bus_name, bus_type, departure_time, arrival_time, fare, total_seats)
SELECT 'Bhopal', 'Indore', 'BusEase Express 2', 'NON_AC', '2026-09-20 14:00:00', '2026-09-20 18:00:00', 400.00, 10
WHERE NOT EXISTS (SELECT id FROM trips WHERE source = 'Bhopal');

INSERT INTO seats (trip_id, seat_number, status, version)
SELECT t.id, s.n, 'AVAILABLE', 0
FROM trips t
CROSS JOIN generate_series(1, 10) AS s(n)
WHERE NOT EXISTS (SELECT 1 FROM seats WHERE seats.trip_id = t.id);


