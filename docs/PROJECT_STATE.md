# Trạng thái dự án — Che779 Android

**Phiên bản nguồn:** `1.4.2` (theo tệp `VERSION`; không suy ra trạng thái phát hành từ số phiên bản).
**Nhánh công việc giao diện:** `giao-dien-12-thiet-ke`, tách từ `main` tại `e19c0fbc39f2c53893ddadc61f6506155eb3cde7`.
**Phạm vi hiện tại:** triển khai từng phần theo 12 bản thiết kế giao diện do Cherry cung cấp; chưa có căn cứ để tuyên bố hoàn thành toàn bộ.

## Nền tảng đã xác nhận trong source

- Ứng dụng dựa trên J2ME Loader; lớp điều phối đa phiên nằm ở `javax.microedition.shell.*`.
- Lõi trạng thái phiên có `com.che779.core.SessionStore`, `SessionInfo`, `SessionState`, `CommandBus` và `Policy`.
- Giao diện mới đã có các thành phần `HomeSheet`, `SessionRows`, `QuickPanel`, `GridPanel`, `ProxyUi`, `MacroPanel`, `GuideActivity` và bộ màu/kích thước `tk_*`.
- Các thành phần trên là hiện trạng mã nguồn; không đồng nghĩa mọi luồng đã được kiểm thử trên thiết bị.

## Tiến độ đợt 12 thiết kế

- [x] Tạo nhánh riêng `giao-dien-12-thiet-ke`; không sửa trực tiếp `main`.
- [x] Đọc cấu trúc source, kiến trúc và các thành phần giao diện hiện có.
- [x] Bổ sung nhãn truy cập cho ô thao tác trong `HomeSheet` để TalkBack nhận diện.
- [ ] Đối chiếu lần lượt 12 thiết kế với implementation thực tế, đánh dấu phần có sẵn / thiếu / sai hành vi.
- [ ] Triển khai từng nhóm chức năng, không tạo bản sao nguồn dữ liệu phiên.
- [ ] Chạy unit test, build CI và kiểm thử thiết bị; ghi rõ kết quả từng loại.
- [ ] Cập nhật CHANGELOG, TESTING, DEBUG_LOG và tài liệu bàn giao sau khi có bằng chứng.

## Ranh giới và rủi ro

- Không thay đổi kiến trúc vòng đời phiên hoặc gọi trực tiếp vào tiến trình game từ giao diện.
- `SessionStore` là nguồn dữ liệu trạng thái phiên; không tạo danh sách phiên thứ hai trong từng màn hình.
- Không coi hình thiết kế là bằng chứng một tính năng đã tồn tại hoặc hoạt động.
- Build thành công không thay thế kiểm thử trên thiết bị thật.
- Mọi thay đổi trong nhánh này cần được Claude review trước khi hợp nhất vào `main`.

## Bằng chứng Git

- Base: `e19c0fbc39f2c53893ddadc61f6506155eb3cde7`.
- Nhánh: `giao-dien-12-thiet-ke`.
- Commit và CI sẽ được bổ sung sau khi thao tác Git hoàn tất; không ghi SHA giả định.
