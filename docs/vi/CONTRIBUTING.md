# Đóng góp cho RMX3370 Toolkit

[English](../../.github/CONTRIBUTING.md) · [Quay lại RMX3370 Toolkit](../../README.vi.md)

Bạn có thể báo lỗi, sửa tài liệu hoặc gửi bản vá. Đọc [quy tắc ứng xử](CODE_OF_CONDUCT.md) trước khi tham gia và [báo riêng](SECURITY.md) nếu vấn đề liên quan đến bảo mật.

## Làm việc với trợ lý AI

Mở thư mục gốc hoặc gửi riêng [AGENTS.md](../../AGENTS.md) dưới dạng văn bản. Xem [cách sử dụng trên máy mới](AI.md) để chọn môi trường và thử một yêu cầu chỉ đọc. Hãy đối chiếu kết quả với [CI](../../.github/workflows/ci.yml) và giữ thông tin đăng nhập ngoài cuộc trò chuyện.

## Tìm phần cần sửa

- [Mô-đun](../../modules/) để đóng gói ZIP và kiểm thử ứng dụng.
- [Đóng gói kernel](../../scripts/) để chuẩn bị môi trường Windows và WSL.
- [Khôi phục](../../edl/) để kiểm tra phạm vi ghi của từng tệp XML.

Tìm trong [các issue hiện có](https://github.com/hongphong5115/rmx3370_misc/issues) trước. Với thay đổi lớn, hãy mô tả nhu cầu và các bản firmware liên quan trong [đề xuất tính năng](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml).

## Chuẩn bị bản vá

Fork dự án, tạo nhánh từ `main` và tách các thay đổi không liên quan. Giữ thông tin ghi công và tuân thủ [giấy phép dự án](../../LICENSE) và thông báo bản quyền của bên thứ ba. Loại bỏ nhật ký riêng tư, tệp độc quyền, khóa ký và sản phẩm biên dịch trước khi gửi.

```sh
git diff --check
git diff --cached --check
```

Với gói ZIP, hãy tạo lại gói và kiểm tra nội dung. Với ứng dụng, nêu rõ bạn đã chạy bộ kiểm thử hay mới biên dịch. Với XML hoặc trình cài đặt, liệt kê các phân vùng bị ảnh hưởng và điều kiện áp dụng. Sửa tài liệu không cần ghi dữ liệu vào điện thoại.

## Gửi pull request

Mô tả hành vi trước và sau thay đổi, liên kết issue liên quan và liệt kê những gì đã kiểm tra. Ghi rõ các phần chưa thử, kể cả trên thiết bị thật. Khi sửa tài liệu, kiểm tra đường dẫn và cập nhật bản dịch. Khi cập nhật bản phát hành, đối chiếu cả tên tệp lẫn mã kiểm tra.

[Báo lỗi biên dịch](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=build_report.yml) · [Hỏi đáp](https://github.com/hongphong5115/rmx3370_misc/discussions/categories/q-a) · [Hỗ trợ](SUPPORT.md)
