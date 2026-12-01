package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import vn.rikkei.cinemabox.booking.BookingResponse;
import vn.rikkei.cinemabox.booking.CreateBookingRequest;
import vn.rikkei.cinemabox.common.ApiError;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingApiTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void datVeThanhCongVaGiamGiaGold() {
        // Showtime 9: price = 80000, available_seats = 100
        // Customer 1: GOLD -> 20% off => 80000 * 2 * 80 / 100 = 128000
        ResponseEntity<BookingResponse> resp = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(1L, 9L, 2), BookingResponse.class);

        assertEquals(HttpStatus.CREATED, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(128000L, resp.getBody().totalAmount());
        assertEquals("CONFIRMED", resp.getBody().status());
        assertNotNull(resp.getBody().paymentRef());

        Integer remaining = jdbc.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 9", Integer.class);
        assertEquals(98, remaining);
    }

    @Test
    void thanhToanThatBaiHoanTacDuLieu() {
        // Showtime 14: price = 250000, available_seats = 40
        // Customer 2 (STANDARD), quantity = 5 => 1,250,000 > 1,000,000 => 402 PAYMENT_FAILED
        Integer beforeBookings = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'", Integer.class);

        ResponseEntity<ApiError> resp = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(2L, 14L, 5), ApiError.class);

        assertEquals(HttpStatus.PAYMENT_REQUIRED, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("PAYMENT_FAILED", resp.getBody().error());

        Integer remaining = jdbc.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 14", Integer.class);
        assertEquals(40, remaining);

        Integer afterBookings = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'", Integer.class);
        assertEquals(beforeBookings, afterBookings);
    }

    @Test
    void datVeDongThoiKhongBanVuotGhe() throws Exception {
        // Showtime 7: available_seats = 8, price = 90000
        int threads = 15;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<ResponseEntity<String>> task = () -> {
                ready.countDown();
                start.await();
                return rest.postForEntity("/api/bookings", new CreateBookingRequest(2L, 7L, 1), String.class);
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();

        int ok = 0;
        int conflict = 0;
        for (Future<ResponseEntity<String>> f : futures) {
            HttpStatus status = HttpStatus.valueOf(f.get().getStatusCode().value());
            if (status == HttpStatus.CREATED) {
                ok++;
            } else if (status == HttpStatus.CONFLICT) {
                conflict++;
            }
        }
        pool.shutdown();

        assertEquals(8, ok);
        assertEquals(7, conflict);

        Integer remaining = jdbc.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 7", Integer.class);
        assertEquals(0, remaining);
    }

    @Test
    void datVeDongThoiLanThanhToanLoi() throws Exception {
        // Showtime 14: available_seats = 40, price = 250000
        // 6 requests qty=2 (500k -> 201), 6 requests qty=5 (1.25M -> 402 PAYMENT_FAILED)
        int total = 12;
        ExecutorService pool = Executors.newFixedThreadPool(total);
        CountDownLatch ready = new CountDownLatch(total);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            final int qty = (i % 2 == 0) ? 2 : 5;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return rest.postForEntity("/api/bookings", new CreateBookingRequest(2L, 14L, qty), String.class);
            }));
        }

        ready.await();
        start.countDown();

        int ok = 0;
        int paymentFailed = 0;
        for (Future<ResponseEntity<String>> f : futures) {
            HttpStatus status = HttpStatus.valueOf(f.get().getStatusCode().value());
            if (status == HttpStatus.CREATED) {
                ok++;
            } else if (status == HttpStatus.PAYMENT_REQUIRED) {
                paymentFailed++;
            }
        }
        pool.shutdown();

        assertEquals(6, ok);
        assertEquals(6, paymentFailed);

        Integer remaining = jdbc.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 14", Integer.class);
        assertEquals(40 - 6 * 2, remaining);
    }

    @Test
    void huyVeVaRangBuocCoSoDuLieu() {
        ResponseEntity<BookingResponse> created = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(2L, 9L, 3), BookingResponse.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        Long bookingId = created.getBody().id();

        ResponseEntity<BookingResponse> cancelled = rest.postForEntity(
                "/api/bookings/" + bookingId + "/cancel", null, BookingResponse.class);
        assertEquals(HttpStatus.OK, cancelled.getStatusCode());
        assertEquals("CANCELLED", cancelled.getBody().status());

        Integer remaining = jdbc.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 9", Integer.class);
        assertEquals(100, remaining);

        // Huỷ lại lần 2 -> 409 INVALID_STATE
        ResponseEntity<ApiError> secondCancel = rest.postForEntity(
                "/api/bookings/" + bookingId + "/cancel", null, ApiError.class);
        assertEquals(HttpStatus.CONFLICT, secondCancel.getStatusCode());
        assertEquals("INVALID_STATE", secondCancel.getBody().error());

        // Kiểm tra ràng buộc CHECK trong CSDL không cho available_seats âm
        assertThrows(DataAccessException.class, () ->
                jdbc.update("UPDATE showtimes SET available_seats = -1 WHERE id = 9"));
    }

    @Test
    void datVeLoiValidationNotFoundVaHetGhe() {
        // quantity = 0 -> 400 VALIDATION_FAILED
        ResponseEntity<ApiError> badQty = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(1L, 9L, 0), ApiError.class);
        assertEquals(HttpStatus.BAD_REQUEST, badQty.getStatusCode());
        assertEquals("VALIDATION_FAILED", badQty.getBody().error());

        // customerId không tồn tại -> 404 NOT_FOUND
        ResponseEntity<ApiError> missingCust = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(9999L, 9L, 1), ApiError.class);
        assertEquals(HttpStatus.NOT_FOUND, missingCust.getStatusCode());
        assertEquals("NOT_FOUND", missingCust.getBody().error());

        // Showtime 10 có available_seats = 0 -> 409 NOT_ENOUGH_SEATS
        ResponseEntity<ApiError> noSeats = rest.postForEntity(
                "/api/bookings", new CreateBookingRequest(1L, 10L, 1), ApiError.class);
        assertEquals(HttpStatus.CONFLICT, noSeats.getStatusCode());
        assertEquals("NOT_ENOUGH_SEATS", noSeats.getBody().error());
    }
}

