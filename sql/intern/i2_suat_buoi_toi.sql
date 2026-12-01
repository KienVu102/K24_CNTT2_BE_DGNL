-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT m.title, r.name as room_name, s.start_time, s.available_seats
FROM showtimes s
JOIN movies m on m.id = s.movie_id
JOIN rooms r on r.id = s.room_id
WHERE s.start_time >= '2026-11-01 18:00:00'
AND s.start_time <= '2026-11-01 23:59:59'
AND s.available_seats >= 1
ORDER BY s.start_time ASC, r.name ASC