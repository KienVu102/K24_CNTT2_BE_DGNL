# Bài làm CinemaBox – Database + Backend

Họ tên: Vũ Đình Kiên
Mã sinh viên: B24DTCN233
Lớp: CNTT2

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/rooms/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có): Đã hoàn thiện cả phần cơ bản và nâng cao (huỷ vé `POST /api/bookings/{id}/cancel`, ràng buộc `CHECK (available_seats >= 0)` trong `schema.sql`, test đồng thời và test đồng thời lẫn thanh toán lỗi).

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Sử dụng khoá bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên truy vấn `ShowtimeRepository.findByIdForUpdate(id)` (`SELECT ... FOR UPDATE`) bên trong transaction `@Transactional` của `BookingService.create(...)`. Nhờ đó các request đặt vé cùng lúc vào cùng một `showtimeId` được tuần tự hoá tại dòng suất chiếu đó (trong khi các suất chiếu khác vẫn chạy song song), tránh tình trạng đọc cùng một giá trị `available_seats` rồi trừ vượt quá số ghế, kết hợp thêm ràng buộc `CHECK (available_seats >= 0)` ở tầng CSDL. Đã kiểm chứng bằng test đa luồng `BookingApiTest.datVeDongThoiKhongBanVuotGhe()` (15 luồng đặt cùng lúc vào suất còn 8 ghế: đúng 8 thành công `201`, 7 báo `409 NOT_ENOUGH_SEATS`, `available_seats = 0`).

### Cách bạn hoàn tác khi thanh toán lỗi

Phương thức `BookingService.create(...)` được đánh dấu `@Transactional`. Sau khi trừ `available_seats`, hệ thống gọi `paymentGateway.charge(...)`; khi cổng thanh toán từ chối sẽ ném `PaymentFailedException` (một `RuntimeException`), khiến Spring tự động rollback toàn bộ transaction (không lưu `Booking`, số ghế `available_seats` giữ nguyên trong CSDL), đồng thời `GlobalExceptionHandler` bắt ngoại lệ này và trả về HTTP `402 PAYMENT_FAILED`. Đã kiểm chứng bằng `BookingApiTest.thanhToanThatBaiHoanTacDuLieu()` và `BookingApiTest.datVeDongThoiLanThanhToanLoi()`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

- `TuKiemTraTest` (có sẵn, giữ nguyên): `apiMauTraVePhim`, `loiKhongTimThayDungDinhDangChung`.
- `SqlVerificationTest`:
  - `i1PhimThang11`: kiểm tra I1 lọc đúng phim khởi chiếu 01/11/2026–30/11/2026 và thứ tự sắp xếp.
  - `i2SuatBuoiToi`: kiểm tra I2 lọc suất từ 18:00:00–23:59:59 còn ghế trống.
  - `i3VeKhachGold`: kiểm tra I3 lọc vé `CONFIRMED` của khách `GOLD`.
  - `f1EmployeesConstraints`: kiểm tra F1 tạo bảng `employees`, giá trị mặc định `hired_at`, `room_id` NULL, và các ràng buộc `UNIQUE`, `CHECK` (`role`, `salary`), `FOREIGN KEY`.
  - `f2VeTheoTheLoai`: kiểm tra F2 thống kê `so_phim`, `so_ve` theo mọi thể loại.
  - `f3KhachMuaNhieu`: kiểm tra F3 lọc khách có tổng vé `CONFIRMED >= 6`.
- `RoomAndCustomerApiTest`:
  - `getRoomByIdThanhCongVa404`: kiểm tra `GET /api/rooms/{id}` trả đúng `showtimeCount` và 404 khi không tồn tại.
  - `taoKhachHangHopLeVaMacDinhStandard`: kiểm tra `POST /api/customers` trim `fullName`, mặc định `STANDARD`, trả 201.
  - `taoKhachHangLoiValidationVaTrungEmailVaJsonHong`: kiểm tra 400 `VALIDATION_FAILED` (kèm `details`), 409 `CONFLICT` khi trùng email, 400 `BAD_REQUEST` khi JSON hỏng.
  - `xemVaPhanTrangKhachHang`: kiểm tra `GET /api/customers/{id}`, 404, phân trang mặc định, trang vượt quá, và 400 khi `page`/`size` sai.
- `BookingApiTest`:
  - `datVeThanhCongVaGiamGiaGold`: kiểm tra đặt vé `CONFIRMED`, giảm giá 20% cho khách `GOLD`, trừ `available_seats`.
  - `thanhToanThatBaiHoanTacDuLieu`: kiểm tra thanh toán vượt hạn mức trả 402 `PAYMENT_FAILED` và hoàn tác số ghế / không lưu vé.
  - `datVeDongThoiKhongBanVuotGhe`: 15 luồng đặt đồng thời vào suất còn 8 ghế, đảm bảo không bán vượt và không từ chối nhầm.
  - `datVeDongThoiLanThanhToanLoi`: 12 luồng đặt đồng thời gồm cả 6 request thanh toán lỗi, kiểm tra mã trả về và số ghế khớp.
  - `huyVeVaRangBuocCoSoDuLieu`: kiểm tra `POST /api/bookings/{id}/cancel`, lỗi `409 INVALID_STATE` khi huỷ lại, và ràng buộc `CHECK (available_seats >= 0)` trong CSDL.
  - `datVeLoiValidationNotFoundVaHetGhe`: kiểm tra 400 `VALIDATION_FAILED`, 404 `NOT_FOUND`, và 409 `NOT_ENOUGH_SEATS`.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách chống bán vượt ghế khi nhiều request đặt vé đồng thời trên H2 | Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `ShowtimeRepository.findByIdForUpdate` trong `@Transactional` | Giữ; phù hợp với `LOCK_TIMEOUT=10000` có sẵn, chỉ khoá theo từng `showtimeId`, đã kiểm chứng bằng test 15 luồng đồng thời `datVeDongThoiKhongBanVuotGhe` |
| 2 | Cách đảm bảo hoàn tác ghế khi `PaymentGateway` ném `PaymentFailedException` | Dùng `@Transactional` của Spring để tự rollback khi ném `RuntimeException` và bắt ở `GlobalExceptionHandler` trả 402 | Giữ; đơn giản, an toàn tuyệt đối với transaction DB, đã kiểm chứng bằng `thanhToanThatBaiHoanTacDuLieu` |
| 3 | Viết test kiểm tra đồng thời và ràng buộc CSDL | Dùng `ExecutorService` + `CountDownLatch` + `TestRestTemplate` và thêm `CHECK (available_seats >= 0)` vào `schema.sql` | Giữ; giúp kiểm chứng sát thực tế qua HTTP và bảo vệ thêm ở tầng CSDL |
