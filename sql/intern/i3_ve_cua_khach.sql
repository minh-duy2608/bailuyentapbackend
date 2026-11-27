SELECT b.id AS booking_id, m.title AS title, s.start_time AS start_time, b.quantity AS quantity, b.total_amount AS total_amount
FROM bookings b
JOIN customers c ON b.customer_id = c.id
JOIN showtimes s ON b.showtime_id = s.id
JOIN movies m ON s.movie_id = m.id
WHERE c.email = 'an.nguyen@example.com'
  AND b.status = 'CONFIRMED'
ORDER BY s.start_time ASC;
