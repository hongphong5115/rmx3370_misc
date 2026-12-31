# RMX3370 Toolkit

[English](README.md) · **Tiếng Việt**

<a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest"><img src="https://img.shields.io/github/v/release/hongphong5115/rmx3370_misc?label=release&amp;color=2878b5&amp;style=flat-square&amp;labelColor=242935" alt="Release"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/hongphong5115/rmx3370_misc/ci.yml?branch=main&amp;label=CI&amp;style=flat-square&amp;labelColor=242935" alt="CI"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/actions/workflows/codeql.yml"><img src="https://img.shields.io/github/actions/workflow/status/hongphong5115/rmx3370_misc/codeql.yml?branch=main&amp;label=CodeQL&amp;style=flat-square&amp;labelColor=242935" alt="CodeQL"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/tree/main/modules"><img src="https://img.shields.io/badge/Android-13-4c8b6e?logo=android&amp;logoColor=white&amp;style=flat-square&amp;labelColor=242935" alt="Android 13"></a>
<a href="modules/dev-agy/README.md"><img src="https://img.shields.io/badge/realme_UI-4.0-2878b5?label=realme%20UI&amp;style=flat-square&amp;labelColor=242935" alt="realme UI 4.0"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-677484?label=license&amp;style=flat-square&amp;labelColor=242935" alt="MIT"></a>

Hai mô-đun NoMount và một ứng dụng Vector cho **realme GT Neo 2** (`RMX3370`, `bitra`). Bạn có thể cài riêng từng gói. Kho mã nguồn còn có bộ công cụ đóng gói kernel trên Windows và WSL.

**[Bản phát hành mới nhất](https://github.com/hongphong5115/rmx3370_misc/releases/latest)** · [Tài liệu](docs/vi/) · [RMX3370 Kernel](https://github.com/hongphong5115/kernel_rmx3370/blob/main/README.vi.md) · [Báo lỗi](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml) · [Đề xuất tính năng](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml)

## Chọn gói cần tải

**v1.0.0** là phiên bản của bộ Toolkit. Mỗi gói có số phiên bản và yêu cầu riêng. Bạn có thể chọn từng gói theo nhu cầu.

[Kiểm tra tệp](#kiểm-tra-tệp) · [Biên dịch](#biên-dịch) · [Khôi phục](#khôi-phục) · [Hỗ trợ](#đóng-góp)

| Tải về · [v1.0.0](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) | Công dụng |
| --- | --- |
| **[Noto Emoji ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/noto-emoji-u18-nomount-v2.057.2.zip)**<br>`v2.057.2` | Cập nhật emoji lên Unicode 18 cho Android và EmojiCompat, kèm biểu tượng cờ và phông chữ cho ứng dụng cũ. [Xem bốn tệp phông chữ](modules/noto-emoji-u18/build_emoji.py). |
| **[Core AIO ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/realme-aio-v2.0.1.zip)**<br>`v2.0.1` | Tắt đồng thời Soter, O1 Ultra Vision và Dolby Atmos. [Xem cấu hình trước khi cài](modules/realme-aio/profile/). |
| **[realme APK](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/com.realme.apk)**<br>`v1.3.0` | Gán thao tác cho từng góc vuốt, chỉnh chiều xoay và thanh hệ thống theo ứng dụng, cho phép nhiều ứng dụng cùng phát âm thanh. [Hướng dẫn sử dụng](modules/dev-agy/README.md). |

### Trước khi cài

- **Hai gói ZIP** cần NoMount 2.4.x trên kernel tương thích. Dự án nhắm tới Android 13 với realme UI 4.0.
- **Ứng dụng realme** (`com.realme`) dành cho Vector 2.2 trên ROM RU `RMX3370_13.1.0.1100(EX01)`. Biểu tượng ứng dụng mặc định bị ẩn. Hãy mở phần cài đặt từ trình quản lý mô-đun.
- Nếu bạn cần **kernel**, hãy tải [ZIP kernel và mã kiểm tra tương ứng](https://github.com/hongphong5115/kernel_rmx3370/releases/latest) ở trang phát hành riêng.

### Xem thử Noto Emoji

<a href="https://github.com/googlefonts/noto-emoji/releases/tag/v2026-09-24-unicode18_0"><img align="right" width="84" alt="Noto Emoji, khuôn mặt nứt" src="https://raw.githubusercontent.com/googlefonts/noto-emoji/v2026-09-24-unicode18_0/2D/svg/emoji_u1faeb.svg"></a>

Hình bên phải là [mẫu gốc của Google Noto](https://github.com/googlefonts/noto-emoji/blob/v2026-09-24-unicode18_0/2D/svg/emoji_u1faeb.svg) cho *cracking face*, một biểu tượng mới trong [Unicode Emoji 18.0](https://unicode.org/emoji/charts-18.0/emoji-released.html).

Hãy sao chép **🫫** (`U+1FAEB`) vào ứng dụng bạn muốn kiểm tra. Nếu chỉ thấy ô vuông, ứng dụng hoặc phông chữ có thể chưa hỗ trợ ký tự này. Ứng dụng có bộ emoji riêng có thể hiển thị hình khác.

<br clear="right">

## Kiểm tra tệp

Đối chiếu mã SHA-256 của từng tệp ZIP hoặc APK với dòng tương ứng trong [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt). Nếu mã không khớp, hãy dừng cài đặt.

[Hướng dẫn cho Windows, Linux và macOS](docs/vi/VERIFY.md) · [Ghi chú phát hành](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) · [Mã nguồn v1.0.0](https://github.com/hongphong5115/rmx3370_misc/tree/v1.0.0)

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

[Hỏi đáp](https://github.com/hongphong5115/rmx3370_misc/discussions/categories/q-a) · [Báo lỗi biên dịch](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=build_report.yml) · [Tìm issue](https://github.com/hongphong5115/rmx3370_misc/issues)

Khi báo lỗi, hãy ghi rõ tên gói, phiên bản framework, vùng ROM và hiện tượng gặp phải. Chỉ gửi những dòng nhật ký liên quan sau khi đã ẩn thông tin cá nhân. [Báo riêng lỗi bảo mật](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new).

[Hướng dẫn đóng góp](docs/vi/CONTRIBUTING.md) · [Hỗ trợ](docs/vi/SUPPORT.md) · [Quy tắc ứng xử](docs/vi/CODE_OF_CONDUCT.md) · [Chính sách bảo mật](docs/vi/SECURITY.md)

## Nguồn và giấy phép

Toolkit dùng [NoMount](https://github.com/maxsteeel/nomount), [Google Noto Emoji](https://github.com/googlefonts/noto-emoji) và [AnyKernel3](https://github.com/osm0sis/AnyKernel3) cùng [kernel RMX3370](https://github.com/hongphong5115/kernel_rmx3370).

Mã của Toolkit sử dụng [giấy phép MIT](LICENSE). Phông chữ, công cụ bên thứ ba và mã kernel giữ giấy phép riêng.

[Các dự án gốc và thông tin bản quyền](THIRD-PARTY-NOTICES.md)
