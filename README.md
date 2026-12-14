# Ecommerce

[![CI](https://github.com/Bingil35/Ecommerce/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Bingil35/Ecommerce/actions/workflows/ci.yml)

## Unit test backend Kala

Backend sử dụng Java 25, Maven, JUnit Jupiter, Mockito và AssertJ. Unit test nằm trong
`backend/src/test/java/com/example/backend`; repository và các dịch vụ phụ thuộc được
mock, nên không cần chạy PostgreSQL hay khởi động Spring Boot.

Chạy từ thư mục gốc dự án trên PowerShell:

```powershell
cd backend
.\mvnw.cmd clean test
```

Nếu đã cài Maven, có thể dùng `mvn clean test`. Lần đầu cần kết nối mạng để tải
dependency. Trên Linux/macOS dùng `bash mvnw clean test`.

Chạy một class hoặc một test cụ thể:

```powershell
.\mvnw.cmd "-Dtest=CartServiceTest" test
.\mvnw.cmd "-Dtest=AuthServiceTest#sellerLoginRejectsCustomerAndPreservesLastLogin" test
```

Các nghiệp vụ đã có unit test:

| Test | Phạm vi |
| --- | --- |
| `AuthServiceTest` | Dữ liệu đăng nhập, mật khẩu, tài khoản bị khóa, vai trò người bán, cấp token và thời điểm đăng nhập |
| `CartServiceTest` | Thêm/gộp/sửa/xóa giỏ hàng, quyền sở hữu, trạng thái sản phẩm, giá từ server và tồn kho khả dụng |
| `CartControllerTest` | Response envelope, HTTP 200/201, truyền danh tính người dùng, lỗi request và xung đột dữ liệu |
| `InventoryServiceTest` | Nhập/điều chỉnh kho, số lượng giữ chỗ, giới hạn số lượng, ngưỡng và thông báo tồn thấp |
| `CodPaymentServiceTest` | Xác nhận nhận hàng/COD, trạng thái giao hàng, đơn con bị hủy, lịch sử trạng thái và xác nhận lặp lại |
| `ProductApprovalPolicyTest` | Chuyển sản phẩm đã duyệt về PENDING khi nội dung thay đổi |
| `ProductOptionValidationTest` | Khoảng trắng Unicode, dấu tiếng Việt, tên/giá trị trùng và thuộc tính thiếu dữ liệu |

Kết quả chi tiết nằm trong `backend/target/surefire-reports/`. Đây là phạm vi kiểm thử
hiện tại, chưa phải coverage cho toàn bộ backend. Unit test gọi trực tiếp service/controller;
không kiểm chứng HTTP routing, security filter, truy vấn SQL, rollback hay khóa đồng thời của database.

Các test `BackendApplicationIT` và `StorefrontApiIT` kiểm tra khởi động Spring và HTTP,
không chạy trong `test` mặc định. Để chạy cả unit test và kiểm tra khởi động ứng dụng,
cần khởi tạo PostgreSQL kiểm thử riêng và đặt `API_TEST_DB_URL`,
`API_TEST_DB_USERNAME`, `API_TEST_DB_PASSWORD` rồi chạy:

```powershell
.\mvnw.cmd -Pintegration-tests verify
```

Kết quả integration test nằm trong `backend/target/failsafe-reports/`.

Khi bổ sung unit test, đặt tên class `*Test`, dùng `@ExtendWith(MockitoExtension.class)`
nếu cần mock và tạo entity/DTO thật làm dữ liệu đầu vào. Chỉ stub các lời gọi cần cho
từng tình huống; kiểm tra cả kết quả, thay đổi trạng thái và việc không ghi dữ liệu khi
nghiệp vụ bị từ chối. Không dùng `@SpringBootTest` cho unit test.
