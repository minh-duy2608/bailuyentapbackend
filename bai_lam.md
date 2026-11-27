# Bài làm CinemaBox – Database + Backend

Họ tên:
Mã sinh viên:
Lớp:

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/showtimes/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có): Đã hoàn thành toàn bộ mã nguồn SQL và API tầng Intern và Fresher.

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

1. **Khóa bi quan (Pessimistic Locking)**: Sử dụng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên phương thức `findByIdForUpdate` của `ShowtimeRepository` để khóa dòng dữ liệu của suất chiếu (`SELECT ... FOR UPDATE`) ngay khi bắt đầu giao dịch đặt vé. Việc kiểm tra số ghế trống, gọi thanh toán và trừ ghế diễn ra tuần tự và nguyên tử cho mỗi suất chiếu, tránh race condition giữa các luồng.
2. **Ràng buộc cơ sở dữ liệu**: Bổ sung `CONSTRAINT ck_showtimes_available_seats CHECK (available_seats >= 0)` vào bảng `showtimes` trong `schema.sql` để bảo đảm ở tầng dữ liệu số ghế không bao giờ âm kể cả trong tình huống bất thường.
3. **Kiểm chứng**: Đã kiểm chứng bằng test đồng thời đa luồng `datVeDongThoi_khongBanVuotGhe_soGheKhongAm` trong `CinemaBoxApiTest` (chạy 10 luồng đặt vé đồng thời trên cùng một suất chiếu với `CountDownLatch`), đảm bảo `available_seats >= 0` và số ghế ban đầu luôn bằng số ghế còn lại cộng tổng số vé CONFIRMED đã bán thêm.

### Cách bạn hoàn tác khi thanh toán lỗi

1. Phương thức nghiệp vụ `BookingService.create` được đánh dấu `@Transactional`. 
2. Khi `PaymentGateway.charge(customerId, totalAmount)` bị từ chối (do số tiền > 1.000.000đ), hệ thống ném ngoại lệ không kiểm tra `PaymentFailedException`.
3. Nhờ cơ chế quản lý giao dịch của Spring Boot, ngoại lệ này kích hoạt rollback tự động toàn bộ transaction: số ghế của suất chiếu không bị trừ và bản ghi vé `Booking` không được ghi nhận vào cơ sở dữ liệu.
4. Lớp `GlobalExceptionHandler` bắt `PaymentFailedException` và chuyển đổi thành phản hồi HTTP `402 PAYMENT_FAILED` theo cấu trúc `ApiError` chuẩn.
5. Đã kiểm chứng qua test `datVe_thanhToanBiTuChoi_hoanTacDuLieu_tra402PaymentFailed` và `datVeDongThoi_kemThanhToanLoi_duLieuVanChinhXac`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

#### Lớp `CinemaBoxApiTest`:
1. `xemSuatChieu_thanhCong_traVeDu6Truong`: Kiểm tra GET `/api/showtimes/1` trả về HTTP 200, đủ 6 trường, định dạng thời gian `yyyy-MM-dd'T'HH:mm:ss`.
2. `xemSuatChieu_khongTonTai_tra404NotFound`: Kiểm tra GET `/api/showtimes/9999` trả về 404 NOT_FOUND đúng định dạng `ApiError`.
3. `taoKhachHang_hopLe_tra201VaMacDinhStandard`: Kiểm tra POST `/api/customers` hợp lệ trả về 201, mặc định memberLevel là STANDARD khi không truyền.
4. `taoKhachHang_duLieuSai_tra400ValidationFailed`: Kiểm tra body sai (tên rỗng, email sai, sđt sai, memberLevel lạ) trả về 400 VALIDATION_FAILED và liệt kê chi tiết các trường vi phạm.
5. `taoKhachHang_trungEmail_tra409Conflict`: Kiểm tra tạo khách trùng email trả về 409 CONFLICT.
6. `xemKhachHang_khongTonTai_tra404`: Kiểm tra GET `/api/customers/9999` trả về 404 NOT_FOUND.
7. `danhSachKhachHang_phanTrangHopLe`: Kiểm tra GET `/api/customers?page=0&size=5` trả về đúng phân trang theo khung `PageResponse`.
8. `danhSachKhachHang_thamSoSai_tra400`: Kiểm tra các tham số phân trang không hợp lệ (page âm, size = 0, size > 50, chuỗi chữ cái) trả về 400 BAD_REQUEST.
9. `datVe_hopLe_STANDARD_tra201`: Kiểm tra đặt vé hợp lệ cho khách STANDARD, trừ ghế và lưu vé CONFIRMED kèm `paymentRef`.
10. `datVe_khachGOLD_duocGiam10PhanTram`: Kiểm tra khách GOLD được áp dụng giảm giá 10% làm tròn xuống đúng quy định.
11. `datVe_soLuongSai_tra400ValidationFailed`: Kiểm tra số lượng vé ngoài khoảng 1..10 trả về 400 VALIDATION_FAILED.
12. `datVe_khongDuGhe_tra409NotEnoughSeats`: Kiểm tra suất chiếu không còn đủ ghế trả về 409 NOT_ENOUGH_SEATS, dữ liệu không đổi.
13. `datVe_thanhToanBiTuChoi_hoanTacDuLieu_tra402PaymentFailed`: Chứng minh giao dịch thanh toán thất bại trả về 402 PAYMENT_FAILED và rollback toàn bộ dữ liệu.
14. `huyVe_hopLe_traLaiGhe_vaChuyenSangCancelled`: Kiểm tra POST `/api/bookings/{id}/cancel` chuyển trạng thái CANCELLED, trả lại ghế; huỷ lần 2 trả 409 INVALID_STATE.
15. `huyVe_khongTonTai_tra404`: Kiểm tra huỷ vé không tồn tại trả về 404 NOT_FOUND.
16. `datVeDongThoi_khongBanVuotGhe_soGheKhongAm`: Kiểm tra đặt vé đồng thời nhiều luồng không bao giờ bán vượt quá số ghế còn lại, ghế không âm.
17. `datVeDongThoi_kemThanhToanLoi_duLieuVanChinhXac`: Kiểm tra nhiều luồng đặt vé đồng thời xen kẽ request lỗi thanh toán, kết quả trả về đúng mã và dữ liệu ghế khớp số vé thành công.

#### Lớp `SqlScriptsTest`:
1. `testI1PhimHanhDong`: Kiểm tra truy vấn I1 trả về đúng các phim thể loại ACTION sắp xếp ngày phát hành giảm dần, tiêu đề tăng dần.
2. `testI2SuatChieu0512`: Kiểm tra truy vấn I2 lấy đúng các suất chiếu ngày 05/12/2026 có từ 20 ghế trống trở lên.
3. `testI3VeCuaKhach`: Kiểm tra truy vấn I3 lọc các vé CONFIRMED của khách hàng theo email an.nguyen@example.com.
4. `testF1Reviews`: Kiểm tra câu lệnh tạo bảng reviews và xác thực các ràng buộc FK, UNIQUE, CHECK rating 1..5.
5. `testF2DoanhThuTheoPhim`: Kiểm tra truy vấn F2 thống kê đủ danh sách phim, chuyển đổi NULL thành 0 cho các phim chưa bán vé.
6. `testF3KhachChiTieuCao`: Kiểm tra truy vấn F3 lọc danh sách khách hàng có chi tiêu từ 500.000 đồng trở lên.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách thiết kế xử lý đồng thời để tránh bán vượt số ghế khi có cả request bị từ chối thanh toán | Dùng Pessimistic Locking (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên bảng `showtimes` trong cùng một `@Transactional` với lời gọi `PaymentGateway.charge`. | **Giữ nguyên**: Vì việc giữ khóa hàng trong khi gọi thanh toán đảm bảo các request thất bại do thanh toán sẽ rollback ngay lập tức mà không làm ảnh hưởng hoặc từ chối nhầm các request hợp lệ tiếp theo. Đã kiểm chứng qua test `datVeDongThoi_kemThanhToanLoi_duLieuVanChinhXac`. |
| 2 | Cách đảm bảo an toàn tuyệt đối mức cơ sở dữ liệu để số ghế trống không âm | Thêm ràng buộc `CHECK (available_seats >= 0)` trong định nghĩa bảng `showtimes` ở `schema.sql`. | **Giữ nguyên**: Đáp ứng trọn vẹn tiêu chí nâng cao 4.3.4b (DB-JA1) mà không vi phạm quy tắc schema của đề bài. |
| 3 | Cách xử lý ngoại lệ cho hủy vé khi vé đã bị hủy trước đó | Định nghĩa ngoại lệ riêng `InvalidStateException` và ánh xạ sang HTTP 409 với mã lỗi `INVALID_STATE` trong `GlobalExceptionHandler`. | **Giữ nguyên**: Đúng chuẩn mã lỗi và mã HTTP quy định ở mục 4.3.4a. Đã kiểm chứng qua test `huyVe_hopLe_traLaiGhe_vaChuyenSangCancelled`. |
