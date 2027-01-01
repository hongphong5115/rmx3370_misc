# Dùng trợ lý AI với dự án

[English](../AI.md) · **Tiếng Việt**

Khi đổi máy hoặc đổi trợ lý, hãy bắt đầu với [AGENTS.md](../../AGENTS.md). Tệp này nằm ở thư mục gốc và ghi rõ repo, cách kiểm tra, phạm vi được sửa và điều kiện phát hành. Bạn có thể đọc tệp như văn bản thông thường mà không cần lịch sử trò chuyện hay lệnh riêng.

## Đưa đúng tài liệu cho trợ lý

| Trợ lý có thể đọc được gì? | Cách làm |
| --- | --- |
| Thư mục dự án trên máy hoặc trên máy chủ | Mở thư mục chứa `AGENTS.md` và tạo cuộc trò chuyện mới. Nếu công cụ không tự nạp tệp, yêu cầu đọc tệp này trước. |
| Chỉ một số tệp | Đính kèm `AGENTS.md` cùng mã nguồn hoặc phần thay đổi liên quan. Nếu chuẩn bị phát hành, gửi thêm [quy trình phát hành](../../.github/RELEASING.md). |
| Cửa sổ chat trên web hoặc điện thoại | Mở [AGENTS.md](../../AGENTS.md) trên GitHub, chọn **Raw** rồi sao chép nội dung. Chỉ gửi đường dẫn có thể chưa đủ. |
| Chỉ nhận văn bản hoặc gọi qua API | Dán hướng dẫn, sau đó ghi yêu cầu, mã commit nếu có và phần mã liên quan. Loại bỏ thông tin riêng tư và khóa truy cập. |
| Hỗ trợ kỹ năng dùng lại được | Mở [tài liệu về quy trình GitHub](../../.agents/skills/rmx3370-github/SKILL.md). Bạn cũng có thể dùng tệp này như văn bản thông thường. |

Mở từng repo RMX3370 thành một dự án riêng. Nên dùng hướng dẫn từ đúng phiên bản mã nguồn đang sửa. Việc đọc tài liệu không tự cấp quyền cho trợ lý truy cập GitHub, máy tính hoặc điện thoại.

## Thử một yêu cầu chỉ đọc

```text
Đọc AGENTS.md hoặc tài liệu tôi gửi kèm. Cho tôi biết tên repo, nhánh và
mã commit bạn xác minh được. Nêu ba bài kiểm tra bắt buộc trước khi
phát hành và những việc cần xin phép riêng. Nếu không đọc được repo,
nói rõ bạn còn thiếu gì. Không sửa tệp, không chạy workflow, không
phát hành và không thao tác trên điện thoại.
```

Với RMX3370 Toolkit, ba mục cần kiểm tra là **Documentation**, **NoMount modules** và **Vector APK**. Bản APK thử nghiệm dùng để kiểm tra quá trình build. Trước khi phát hành phải xác minh riêng chứng chỉ ký.

## Chọn môi trường

Có thể clone Toolkit để xem hoặc sửa tài liệu trên Windows, Linux và macOS. Mở PowerShell, Bash hoặc zsh tại nơi muốn lưu dự án rồi chạy lệnh sau.

```sh
git clone https://github.com/hongphong5115/rmx3370_misc.git
```

- **Linux** — Xem [hướng dẫn tạo ZIP và APK](../../modules/README.md). Phần ứng dụng cần JDK, Android SDK và tệp API JAR phù hợp.
- **Windows** — Các công cụ dành riêng cho Windows chạy trong PowerShell. Nếu bộ tạo ZIP yêu cầu bản WSL có tên khác, hãy chạy trực tiếp bên trong Linux.
- **macOS** — Có thể đọc mã và tài liệu trên bản clone thông thường. Để kiểm tra ZIP và APK giống CI, dùng môi trường Linux hoặc GitHub Actions.
- **Cloud và container** — Kiểm tra SDK, JDK và shell hiện có. Chỉ dùng khóa thử nghiệm tạm thời trong CI.

Máy mới có thể tạo APK hợp lệ nhưng ký bằng khóa khác. Nếu cần phát hành bản cập nhật cho ứng dụng đã cài, hãy giữ khóa ký gốc ở nơi an toàn và đối chiếu chứng chỉ với bản trước. Xem thêm [cách kiểm tra tệp](VERIFY.md).

## Kiểm tra kết quả

Xem [hướng dẫn đóng góp](CONTRIBUTING.md) để chạy kiểm tra trên máy. Để xem trạng thái trên GitHub, mở [Actions](https://github.com/hongphong5115/rmx3370_misc/actions). Nếu đã có Python 3.10 trở lên và GitHub CLI đã đăng nhập, có thể chạy [công cụ chỉ đọc](../../.agents/skills/rmx3370-github/scripts/preflight.py) từ thư mục gốc.

```sh
python3 .agents/skills/rmx3370-github/scripts/preflight.py --repo toolkit
```

Trên Windows có thể thay `python3` bằng `py -3` hoặc `python`. Công cụ kiểm tra nhánh `main` trên GitHub. Thêm `--expect` cùng mã commit đủ 40 ký tự để đối chiếu đúng phiên bản. Dùng `--repo both` và bỏ `--expect` nếu muốn xem cả hai repo. Với nhánh khác, hãy xem kết quả của đúng commit trong Actions.

CodeQL chạy xong vẫn có thể còn cảnh báo. Build thành công chưa chứng minh ứng dụng hay kernel hoạt động trên thiết bị. Git khôi phục các tệp đã đưa vào repo. Bạn vẫn cần cài lại công cụ, đăng nhập tài khoản và tự quản lý khóa ký riêng.
