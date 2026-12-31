# Kiểm tra tệp đã tải

[Quay lại RMX3370 Toolkit](../../README.vi.md) · [Tệp phát hành](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) · [English](../VERIFY.md)

Tải gói cài đặt và [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt) từ **cùng một bản phát hành**. Lưu hai tệp vào cùng thư mục và mở cửa sổ dòng lệnh tại đó. Hãy kiểm tra trước khi giải nén hoặc cài đặt.

## Mã SHA-256 đã công bố · v1.0.0

```text
6351b4744de3f252c309cd2d4f5e5003d2adb05909ec34439f534e6cc111efc7  realme-aio-v2.0.1.zip
56893517ce3478e3b7ee811d2bcb955f1defca55881e6bb2541a66690d423844  noto-emoji-u18-nomount-v2.057.2.zip
72779f56c6dadd936cf389e51ac95df4415f0017c1d80f7d319a8999580b1550  com.realme.apk
```

Tìm dòng có đúng tên tệp bạn vừa tải rồi so sánh đủ 64 ký tự. Chữ hoa và chữ thường có giá trị như nhau.

Nếu tải gói khác, hãy thay `realme-aio-v2.0.1.zip` trong ví dụ bằng tên tệp ZIP hoặc APK của bạn.

## Windows PowerShell

```powershell
Get-FileHash -LiteralPath .\realme-aio-v2.0.1.zip -Algorithm SHA256 | Format-List
```

## Linux / WSL

```sh
sha256sum --ignore-missing -c SHA256SUMS.txt
```

Mỗi tệp đã tải phải có chữ `OK` ở cuối dòng. Lệnh bỏ qua các gói bạn không tải. Nếu tên một tệp không xuất hiện trong kết quả, tệp đó chưa được kiểm tra.

## macOS

```sh
shasum -a 256 realme-aio-v2.0.1.zip
```

## Khi mã không khớp

Nếu mã không khớp, hãy dừng cài đặt. Kiểm tra phiên bản và tên tệp rồi tải lại. Nếu kết quả vẫn khác, gửi cả hai mã trong [báo cáo lỗi](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml).

Mã trùng khớp chỉ cho biết tệp giống với bản đã công bố. Hãy kiểm tra thêm [yêu cầu của từng gói](../../README.vi.md#trước-khi-cài).

## Đối chiếu bản tự biên dịch

Mã kiểm tra đã công bố áp dụng cho tệp tải từ bản phát hành. Khi tự đóng gói, bạn có thể thu được mã ZIP khác dù từng tệp sau khi giải nén đều trùng khớp. Chẳng hạn, zlib và zlib-ng nén cùng dữ liệu theo hai cách khác nhau. Hãy đối chiếu danh sách, quyền truy cập và SHA-256 của từng tệp đã giải nén.

[CI](../../modules/#what-ci-runs) ký APK bằng khóa thử tạm thời nên mã của APK cũng khác. Với tệp tải về, luôn kiểm tra theo mã của đúng bản phát hành.
