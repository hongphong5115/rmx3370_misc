<p align="center">
  <a href="https://hongphong5115.github.io/rmx3370_misc/vi.html"><img src="docs/assets/banner.svg" width="100%" alt="RMX3370 Toolkit · realme GT Neo 2 · bitra"></a>
</p>

<p align="center">
  <strong>Mô-đun, ứng dụng tùy chỉnh và công cụ đóng gói cho realme GT Neo 2.</strong><br>
  <a href="https://hongphong5115.github.io/rmx3370_misc/vi.html"><strong>Xem tài liệu →</strong></a> &nbsp;·&nbsp; <a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest">Bản mới nhất</a> &nbsp;·&nbsp; <a href="https://github.com/hongphong5115/kernel_rmx3370/blob/main/README.vi.md">RMX3370 Kernel</a>
</p>

<p align="center">
  <a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest"><img src="https://img.shields.io/github/v/release/hongphong5115/rmx3370_misc?label=release&amp;color=b7a6ff&amp;style=flat-square&amp;labelColor=242935" alt="Release"></a>
  <a href="https://github.com/hongphong5115/rmx3370_misc/tree/main/modules"><img src="https://img.shields.io/badge/Android-13-96e5c3?logo=android&amp;logoColor=white&amp;style=flat-square&amp;labelColor=242935" alt="Android 13"></a>
  <a href="modules/dev-agy/README.md"><img src="https://img.shields.io/badge/realme_UI-4.0-b7a6ff?label=realme%20UI&amp;style=flat-square&amp;labelColor=242935" alt="realme UI 4.0"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-ccd5e1?label=license&amp;style=flat-square&amp;labelColor=242935" alt="MIT"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · <strong>Tiếng Việt</strong> &nbsp; / &nbsp; <a href="https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml">Báo lỗi</a> · <a href="https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml">Đề xuất tính năng</a>
</p>


## Chọn gói cần tải

Nếu chỉ muốn đổi bộ emoji, bạn chỉ cần tải **Noto Emoji**. Nếu muốn khóa chiều xoay màn hình theo từng ứng dụng hoặc ẩn thanh điều hướng, hãy chọn **realme APK**. Ba gói này dùng độc lập với nhau.

[Kiểm tra tệp](#kiểm-tra-tệp) · [Biên dịch](#biên-dịch) · [Khôi phục](#khôi-phục) · [Hỗ trợ](#đóng-góp)

| Tải về · [v1.0.0](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) | Công dụng |
| --- | --- |
| **[Noto Emoji ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/noto-emoji-u18-nomount-v2.057.2.zip)**<br>`v2.057.2` | Cập nhật emoji lên Unicode 18 cho Android và EmojiCompat, kèm biểu tượng cờ và phông chữ cho ứng dụng cũ. [Xem bốn tệp phông chữ](modules/noto-emoji-u18/build_emoji.py). |
| **[Core AIO ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/realme-aio-v2.0.1.zip)**<br>`v2.0.1` | Tắt đồng thời Soter, O1 Ultra Vision và Dolby Atmos. [Xem cấu hình trước khi cài](modules/realme-aio/profile/). |
| **[realme APK](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/com.realme.apk)**<br>`com.realme` | Gán thao tác cho từng góc vuốt, chỉnh chiều xoay và thanh hệ thống theo ứng dụng, cho phép nhiều ứng dụng cùng phát âm thanh. [Hướng dẫn sử dụng](modules/dev-agy/README.md). |

### Trước khi cài

- **Hai gói ZIP** cần NoMount 2.4.x trên kernel tương thích. Dự án nhắm tới Android 13 với realme UI 4.0.
- **Ứng dụng realme** dành cho Vector 2.2 trên ROM RU `RMX3370_13.1.0.1100(EX01)`. Biểu tượng ứng dụng mặc định bị ẩn. Hãy mở phần cài đặt từ trình quản lý mô-đun.
- Nếu bạn cần **kernel**, hãy tải [ZIP kernel và mã kiểm tra tương ứng](https://github.com/hongphong5115/kernel_rmx3370/releases/latest) ở trang phát hành riêng.

## Kiểm tra tệp

[Chọn ZIP hoặc APK trên trang kiểm tra](https://hongphong5115.github.io/rmx3370_misc/vi.html#verify). Trình duyệt tính SHA-256 ngay trên máy và cho biết tệp khớp với gói nào trong bản v1.0.0. Nếu không khớp, hãy dừng cài đặt.

<details>
<summary>Kiểm tra bằng PowerShell, Linux hoặc WSL</summary>

Lưu [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt) vào cùng thư mục với các gói đã tải.

Trong PowerShell, chạy lệnh sau và so sánh đủ 64 ký tự với dòng tương ứng của từng tệp.

```powershell
Get-ChildItem -File -Path *.zip,*.apk | Get-FileHash -Algorithm SHA256
```

Trên Linux hoặc WSL, kiểm tra xem từng tệp bạn tải có được đánh dấu `OK` hay không.

```sh
sha256sum --ignore-missing -c SHA256SUMS.txt
```

</details>

## Biên dịch

```sh
git clone --depth 1 https://github.com/hongphong5115/rmx3370_misc.git
cd rmx3370_misc
```

Nếu muốn tự tạo mô-đun hoặc APK, hãy xem [hướng dẫn đóng gói](modules/). Các script Python lưu kết quả trong thư mục `out/`. Bạn có thể biên dịch bộ kiểm thử ứng dụng mà chưa cần kết nối điện thoại.

Nếu muốn tạo ZIP kernel, hãy xem [quy trình dành cho Windows và WSL2](scripts/). Các script chuẩn bị mã kernel, bộ biên dịch và [trình cài AnyKernel3](anykernel/). Thư mục [stock](stock/) có thông tin tham khảo về cấu trúc của một tệp boot gốc.

## Khôi phục

> [!CAUTION]
> Cả hai tệp XML dành cho EDL đều chứa lệnh ghi phân vùng, kể cả tệp có chữ `test` trong tên. Tệp khôi phục dùng ba ảnh vbmeta đã tắt xác minh. Hãy giữ bản sao phân vùng gốc của chính máy bạn. Ghi sai vị trí có thể khiến máy không khởi động được.

- **TWRP và F2FS.** Recovery mới có thể tạo tệp mà Linux 4.19.157 không đọc được. Khi recovery không tương thích, tránh ghi vào `/data` hoặc `/sdcard`. Quy trình ban đầu lưu tệp tạm trong `/tmp`.
- **Qualcomm EDL 9008.** Hãy đối chiếu [các phân vùng sẽ ghi](edl/) và [yêu cầu trên Windows](tools/). Bạn cần có sẵn Firehose phù hợp với máy và các tệp ảnh phân vùng.
- **Camera bị ngược sau khi đổi vùng ROM.** [Bảng so sánh cảm biến](fixes/) cho biết hai cấu hình `icm4x6xa` khác nhau ở trục nào. Hãy kiểm tra đúng loại cảm biến trước khi cân nhắc sửa dữ liệu hiệu chuẩn.

## Đóng góp

Khi báo lỗi, hãy ghi rõ tên gói, phiên bản framework, vùng ROM và hiện tượng gặp phải. Chỉ trích những dòng nhật ký liên quan và ẩn thông tin cá nhân. [Báo riêng lỗi bảo mật](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new).

[Hướng dẫn đóng góp](.github/CONTRIBUTING.md) · [Hỗ trợ](.github/SUPPORT.md) · [Quy tắc ứng xử](.github/CODE_OF_CONDUCT.md) · [Chính sách bảo mật](.github/SECURITY.md)

## Nguồn và giấy phép

Toolkit dùng [NoMount](https://github.com/maxsteeel/nomount), [Google Noto Emoji](https://github.com/googlefonts/noto-emoji) và [AnyKernel3](https://github.com/osm0sis/AnyKernel3) cùng [kernel RMX3370](https://github.com/hongphong5115/kernel_rmx3370).

Mã của Toolkit sử dụng [giấy phép MIT](LICENSE). Phông chữ, công cụ bên thứ ba và mã kernel giữ giấy phép riêng.
