# Hướng dẫn đưa website lên máy chủ

Tài liệu này dành cho người cài đặt máy chủ. Toàn bộ hệ thống chạy trên **một máy chủ** bằng Docker:
website, API, cơ sở dữ liệu, kho tài liệu, trợ lý AI, quét virus, HTTPS và sao lưu hằng đêm.

## 1. Chuẩn bị

| Cần có | Ghi chú |
| --- | --- |
| Máy chủ Linux 64-bit, từ 4 vCPU, 8 GB RAM, 80 GB ổ đĩa | Quét virus và cơ sở dữ liệu chiếm nhiều bộ nhớ nhất |
| Docker Engine và Docker Compose bản 2.24 trở lên | Cài theo <https://docs.docker.com/engine/install/> |
| Tên miền | Trỏ **3** bản ghi về địa chỉ IP của máy chủ: `tenmien.vn`, `www.tenmien.vn`, `files.tenmien.vn` |
| Tường lửa | Chỉ mở cổng 80, 443 và cổng SSH |
| Hộp thư gửi đi (SMTP, cổng 587) | Dùng để gửi mã đăng nhập, xác nhận và nhắc lịch. Cấu hình SPF, DKIM cho tên miền để thư không vào mục spam |
| Khóa Gemini API | Tạo tại Google AI Studio. Nên bật gói trả phí: gói miễn phí có hạn mức mỗi ngày |
| Tài khoản ngân hàng | Hiện trên phiếu thu phí kèm mã QR. Bỏ trống nếu chưa dùng |

## 2. Cài đặt lần đầu

```bash
git clone <địa chỉ kho mã nguồn> lawfirm && cd lawfirm
cp .env.production.example .env.production
chmod 600 .env.production
nano .env.production        # điền theo chú thích trong tệp
```

Dữ liệu luật của trợ lý AI **không nằm trong Git**. Chép từ máy đang phát triển lên máy chủ trước khi chạy:

```bash
scp -r ai_agent/data/processed ai_agent/data/cache nguoidung@maychu:lawfirm/ai_agent/data/
```

Thiếu `processed`, trợ lý AI sẽ từ chối mọi câu hỏi. Thiếu `cache`, lần khởi động đầu phải tính lại chỉ mục, mất nhiều phút.

Khởi động:

```bash
docker compose -f docker-compose.prod.yml --env-file .env.production up -d --build
docker compose -f docker-compose.prod.yml --env-file .env.production ps
```

Lần đầu mất khoảng 10-20 phút để dựng và tải dữ liệu. Cho đến khi quét virus tải xong dữ liệu, việc tải tệp lên bị
từ chối kèm lời nhắn thử lại sau.

## 3. Việc cần làm trước khi mở cho khách

1. Đăng nhập `https://tenmien.vn/login` bằng tài khoản quản trị trong `.env.production`. Đổi mật khẩu và bật
   **xác thực 2 lớp** tại trang Tài khoản.
2. Xóa hai dòng `BOOTSTRAP_ADMIN_*` khỏi `.env.production` rồi chạy lại lệnh khởi động.
3. Tạo tài khoản cho từng nhân sự. Không dùng chung tài khoản.
4. Gửi thử một yêu cầu tư vấn bằng email thật: kiểm tra thư xác nhận, đính kèm tệp và tải tệp về.
5. Lập một phiếu thu phí thử, quét mã QR bằng ứng dụng ngân hàng và **đối chiếu tên chủ tài khoản** trước khi hủy phiếu.
6. Hỏi thử trợ lý AI.
7. Luật sư duyệt trang Chính sách bảo mật và nội dung dịch vụ, bài viết.
8. Kiểm tra sao lưu và thử phục hồi (mục 4).

## 4. Sao lưu và phục hồi

- Cơ sở dữ liệu: mỗi đêm lúc 2 giờ vào `backups/database`, giữ 14 bản.
- Tài liệu: mỗi ngày vào `backups/files`. Tệp đã xóa trên hệ thống vẫn còn trong bản sao lưu.

Bản sao lưu nằm cùng máy chủ sẽ mất theo máy chủ. **Hãy chép thư mục `backups` sang nơi khác mỗi ngày**, ví dụ bằng
`rclone` hoặc `rsync` từ một máy khác. Bản sao lưu chứa dữ liệu khách hàng nên nơi lưu phải được mã hóa.

```bash
# Sao lưu ngay
docker compose -f docker-compose.prod.yml --env-file .env.production exec backup-database bash /backup.sh now
# Phục hồi (có hỏi xác nhận, tự sao lưu trạng thái hiện tại trước)
bash deploy/restore.sh backups/database/<tên tệp>.sql.gz
```

Khi khách yêu cầu xóa dữ liệu, sau khi xóa trên phần mềm hãy xóa cả tệp của khách trong `backups/files`. Các bản sao lưu
cơ sở dữ liệu cũ tự hết hạn sau 14 ngày.

## 5. Vận hành

| Việc | Cách làm |
| --- | --- |
| Cập nhật phiên bản | Sao lưu, `git pull`, rồi chạy lại lệnh khởi động. Cơ sở dữ liệu tự nâng cấp |
| Xem lỗi | `docker compose -f docker-compose.prod.yml --env-file .env.production logs --tail 200 backend` |
| Đổi thông tin liên hệ trên website | Sửa các dòng `NEXT_PUBLIC_*` rồi chạy lại lệnh khởi động, có `--build` |
| Nhân sự mất điện thoại xác thực | Dùng mã khôi phục, hoặc quản trị viên bấm **Tắt 2 lớp** ở trang Người dùng |
| Theo dõi website | Dùng dịch vụ giám sát bên ngoài gọi `https://tenmien.vn` và `https://tenmien.vn/api/v1/services` mỗi vài phút |

**Đổi `JWT_SECRET`** làm mọi người phải đăng nhập lại và làm mất hiệu lực thiết lập xác thực 2 lớp: ai đang bật phải dùng
mã khôi phục để vào rồi thiết lập lại.

## 6. Giới hạn của thiết kế này

- Một máy chủ: khi máy chủ hỏng, website dừng cho đến khi phục hồi từ bản sao lưu.
- Các giới hạn chống lạm dụng (đăng nhập, gửi biểu mẫu, hỏi AI) đếm trong bộ nhớ, nên chỉ đúng khi mỗi dịch vụ chạy một bản.
- Nếu đặt thêm Cloudflare hoặc proxy khác phía trước, phải khai báo `trusted_proxies` trong `deploy/Caddyfile`; nếu không,
  mọi khách sẽ bị tính chung một địa chỉ.
- Kho tài liệu dùng `pgsty/minio`, bản cộng đồng duy trì sau khi MinIO, Inc. ngừng phát hành image công khai năm 2026.
