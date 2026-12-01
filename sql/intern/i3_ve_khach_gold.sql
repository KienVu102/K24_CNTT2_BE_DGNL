-- I3. Vé đã xác nhận của khách GOLD (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT b.id as booking_id, c.full_name, m.title, b.total_amount
FROM bookings b
JOIN customers c on c.id = b.customer_id
JOIN showtimes s on s.id = b.showtime_id
JOIN movies m on m.id = s.movie_id
WHERE b.status = 'Confirmed'
AND c.member_level = 'Gold'
ORDER BY b.total_amount DESC, b.id ASC