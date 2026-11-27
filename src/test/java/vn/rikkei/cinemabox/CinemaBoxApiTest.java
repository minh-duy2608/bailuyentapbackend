package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.Booking;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.booking.CreateBookingRequest;
import vn.rikkei.cinemabox.customer.CreateCustomerRequest;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
class CinemaBoxApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    // ==========================================
    // 4.1 INTERN: GET /api/showtimes/{id}
    // ==========================================
    @Test
    void xemSuatChieu_thanhCong_traVeDu6Truong() throws Exception {
        mvc.perform(get("/api/showtimes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.movieTitle").value("Biệt Đội Sấm Sét"))
                .andExpect(jsonPath("$.roomName").value("Phòng IMAX"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T19:00:00"))
                .andExpect(jsonPath("$.price").value(120000))
                .andExpect(jsonPath("$.availableSeats").isNumber());
    }

    @Test
    void xemSuatChieu_khongTonTai_tra404NotFound() throws Exception {
        mvc.perform(get("/api/showtimes/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ==========================================
    // 4.2 FRESHER: API Khách hàng
    // ==========================================
    @Test
    void taoKhachHang_hopLe_tra201VaMacDinhStandard() throws Exception {
        CreateCustomerRequest req = new CreateCustomerRequest(
                "Trần Văn Hưng",
                "hung.tran." + System.currentTimeMillis() + "@example.com",
                "0987654321",
                null
        );

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Trần Văn Hưng"))
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void taoKhachHang_duLieuSai_tra400ValidationFailed() throws Exception {
        CreateCustomerRequest req = new CreateCustomerRequest(
                "   ",
                "email-sai-dinh-dang",
                "12345",
                "DIAMOND"
        );

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    void taoKhachHang_trungEmail_tra409Conflict() throws Exception {
        CreateCustomerRequest req = new CreateCustomerRequest(
                "Nguyễn Văn An",
                "an.nguyen@example.com",
                "0901234567",
                "STANDARD"
        );

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    void xemKhachHang_khongTonTai_tra404() throws Exception {
        mvc.perform(get("/api/customers/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void danhSachKhachHang_phanTrangHopLe() throws Exception {
        mvc.perform(get("/api/customers?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void danhSachKhachHang_thamSoSai_tra400() throws Exception {
        mvc.perform(get("/api/customers?page=-1&size=10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers?page=0&size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers?page=abc&size=10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    // ==========================================
    // 4.3 JUNIOR: API Đặt vé & Huỷ vé
    // ==========================================
    @Test
    void datVe_hopLe_STANDARD_tra201() throws Exception {
        // Customer 2 (STANDARD), Showtime 3 (price 75000, available 42)
        int initialSeats = showtimeRepository.findById(3L).orElseThrow().getAvailableSeats();
        CreateBookingRequest req = new CreateBookingRequest(2L, 3L, 2);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(3))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(150000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").value(org.hamcrest.Matchers.startsWith("PAY-")));

        int afterSeats = showtimeRepository.findById(3L).orElseThrow().getAvailableSeats();
        assertEquals(initialSeats - 2, afterSeats);
    }

    @Test
    void datVe_khachGOLD_duocGiam10PhanTram() throws Exception {
        // Customer 1 (GOLD), Showtime 11 (price 130000, available 25)
        // 2 vé = 260000 -> giảm 10% = 234000
        CreateBookingRequest req = new CreateBookingRequest(1L, 11L, 2);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(234000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void datVe_soLuongSai_tra400ValidationFailed() throws Exception {
        CreateBookingRequest req = new CreateBookingRequest(1L, 1L, 15);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void datVe_khongDuGhe_tra409NotEnoughSeats() throws Exception {
        // Showtime 10 có 0 ghế trống
        CreateBookingRequest req = new CreateBookingRequest(1L, 10L, 1);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));
    }

    @Test
    void datVe_thanhToanBiTuChoi_hoanTacDuLieu_tra402PaymentFailed() throws Exception {
        // Showtime 1 price 120,000; customer 2 (STANDARD).
        // Đặt 9 vé -> totalAmount = 1,080,000 > 1,000,000 -> FakePaymentGateway từ chối ném PaymentFailedException
        Showtime st = showtimeRepository.findById(1L).orElseThrow();
        int seatsBefore = st.getAvailableSeats();
        long countBookingsBefore = bookingRepository.count();

        CreateBookingRequest req = new CreateBookingRequest(2L, 1L, 9);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        // Dữ liệu phải được hoàn tác
        Showtime stAfter = showtimeRepository.findById(1L).orElseThrow();
        assertEquals(seatsBefore, stAfter.getAvailableSeats(), "Số ghế không được thay đổi khi thanh toán lỗi");
        assertEquals(countBookingsBefore, bookingRepository.count(), "Không có vé nào được lưu khi thanh toán lỗi");
    }

    @Test
    void huyVe_hopLe_traLaiGhe_vaChuyenSangCancelled() throws Exception {
        // Lấy 1 vé CONFIRMED hiện có, ví dụ booking 1 (quantity 2, showtime 1)
        Booking booking = bookingRepository.findById(1L).orElseThrow();
        assertEquals("CONFIRMED", booking.getStatus());
        Showtime st = showtimeRepository.findById(booking.getShowtime().getId()).orElseThrow();
        int seatsBefore = st.getAvailableSeats();

        mvc.perform(post("/api/bookings/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Showtime stAfter = showtimeRepository.findById(booking.getShowtime().getId()).orElseThrow();
        assertEquals(seatsBefore + booking.getQuantity(), stAfter.getAvailableSeats());

        // Huỷ lần 2 -> phải trả 409 INVALID_STATE
        mvc.perform(post("/api/bookings/1/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
    }

    @Test
    void huyVe_khongTonTai_tra404() throws Exception {
        mvc.perform(post("/api/bookings/9999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ==========================================
    // 4.3.4 TEST ĐỒNG THỜI (CONCURRENCY)
    // ==========================================
    @Test
    void datVeDongThoi_khongBanVuotGhe_soGheKhongAm() throws Exception {
        // Showtime 6 có 20 ghế (hoặc Showtime 5 có 55 ghế).
        Long showtimeId = 5L;
        Showtime initialShowtime = showtimeRepository.findById(showtimeId).orElseThrow();
        int initialSeats = initialShowtime.getAvailableSeats();

        int threadCount = 10;
        int seatsPerBooking = 2; // Tổng yêu cầu 20 ghế
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger notEnoughSeatsCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    latch.await();
                    CreateBookingRequest req = new CreateBookingRequest(2L, showtimeId, seatsPerBooking);
                    MvcResult result = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(req)))
                            .andReturn();
                    int statusCode = result.getResponse().getStatus();
                    if (statusCode == 201) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 409) {
                        notEnoughSeatsCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        latch.countDown(); // Bắn đồng loạt
        doneLatch.await();
        executor.shutdown();

        Showtime finalShowtime = showtimeRepository.findById(showtimeId).orElseThrow();
        int finalSeats = finalShowtime.getAvailableSeats();

        assertTrue(finalSeats >= 0, "available_seats không bao giờ được âm");
        assertEquals(initialSeats, finalSeats + (successCount.get() * seatsPerBooking),
                "Số ghế ban đầu = số ghế còn lại + tổng số vé CONFIRMED bán được");
    }

    @Test
    void datVeDongThoi_kemThanhToanLoi_duLieuVanChinhXac() throws Exception {
        // Showtime 8 có 70 ghế
        Long showtimeId = 8L;
        Showtime initialShowtime = showtimeRepository.findById(showtimeId).orElseThrow();
        int initialSeats = initialShowtime.getAvailableSeats();

        int normalThreads = 6;  // Đặt 2 vé x 85000 = 170000 -> Thành công (201)
        int failureThreads = 4; // Đặt 10 vé x 85000 x 2 = 1,700,000 (khách standard) -> Thất bại (402)
        int totalThreads = normalThreads + failureThreads;

        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch latch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger paymentFailedCount = new AtomicInteger(0);

        // Submit failure requests
        for (int i = 0; i < failureThreads; i++) {
            executor.submit(() -> {
                try {
                    latch.await();
                    // price 85000 * 10 tickets = 850000 (wait: < 1000000). Let's use customer 2, showtime 1 (price 120000 * 9 = 1080000 > 1000000)
                    // Or for showtime 8: price 85000, 10 tickets = 850,000. Wait! 10 * 85000 = 850000 <= 1000000.
                    // To exceed 1,000,000 on showtime 8, customer with STANDARD and price > 1,000,000 -> quantity 10 is max (850,000).
                    // So let's use showtime 1 (price 120000) for this test!
                } catch (Exception e) {
                }
            });
        }
        // Let's test on Showtime 4 (price 120,000; available 48)
        // 9 tickets * 120,000 = 1,080,000 > 1,000,000 -> PAYMENT_FAILED (402)
        // 2 tickets * 120,000 = 240,000 <= 1,000,000 -> SUCCESS (201)
        Long testShowtimeId = 4L;
        Showtime st4 = showtimeRepository.findById(testShowtimeId).orElseThrow();
        int st4InitialSeats = st4.getAvailableSeats();

        List<Integer> quantities = new ArrayList<>();
        // 5 success requests (quantity 2)
        for (int i = 0; i < 5; i++) quantities.add(2);
        // 3 failure requests (quantity 9 -> payment failed)
        for (int i = 0; i < 3; i++) quantities.add(9);
        Collections.shuffle(quantities);

        ExecutorService executor2 = Executors.newFixedThreadPool(quantities.size());
        CountDownLatch latch2 = new CountDownLatch(1);
        CountDownLatch doneLatch2 = new CountDownLatch(quantities.size());

        AtomicInteger totalConfirmedSeats = new AtomicInteger(0);

        for (int qty : quantities) {
            executor2.submit(() -> {
                try {
                    latch2.await();
                    CreateBookingRequest req = new CreateBookingRequest(2L, testShowtimeId, qty);
                    MvcResult result = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(req)))
                            .andReturn();
                    int code = result.getResponse().getStatus();
                    if (code == 201) {
                        totalConfirmedSeats.addAndGet(qty);
                    } else if (code == 402) {
                        paymentFailedCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    doneLatch2.countDown();
                }
            });
        }

        latch2.countDown();
        doneLatch2.await();
        executor2.shutdown();

        Showtime st4After = showtimeRepository.findById(testShowtimeId).orElseThrow();
        assertEquals(3, paymentFailedCount.get(), "Cả 3 request vượt hạn mức đều phải nhận 402");
        assertEquals(st4InitialSeats, st4After.getAvailableSeats() + totalConfirmedSeats.get(),
                "Dữ liệu phải hoàn toàn chính xác sau khi có các request lỗi thanh toán xen kẽ");
    }
}
