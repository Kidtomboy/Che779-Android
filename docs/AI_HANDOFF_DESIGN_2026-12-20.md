# Bàn giao Claude — đợt triển khai 12 thiết kế giao diện

Ngày ghi nhận: 2026-12-20
Repository: `Kidtomboy/Che779-Android`
Nhánh làm việc: `giao-dien-12-thiet-ke`
Base: `e19c0fbc39f2c53893ddadc61f6506155eb3cde7`
Ngôn ngữ trao đổi và commit: tiếng Việt.

## Yêu cầu gốc

Cherry cung cấp 12 bản thiết kế gồm Thư viện, trung tâm Phiên, menu thao tác game, chỉnh bộ nhớ, sao lưu/khôi phục, cập nhật, hướng dẫn, màn hình trong game dọc/ngang, nhập văn bản, soạn bố cục phím, nhiều tab, cửa sổ nổi/bong bóng, Công cụ, Proxy, thông báo, khởi động lần đầu, cấp quyền và xử lý sự cố. Kèm nguyên tắc chống lỗi vòng đời và ngôn ngữ thiết kế.

## Những gì đã kiểm tra trong source

- `VERSION` hiện ghi `1.4.2`.
- `SessionStore` và `SessionInfo` đã cung cấp mô hình snapshot phiên tập trung.
- Các lớp giao diện có sẵn gồm `HomeSheet`, `SessionRows`, `QuickPanel`, `GridPanel`, `ProxyUi`, `MacroPanel`, `GuideActivity`.
- Token giao diện `tk_*` đã tồn tại trong `app/src/main/res/values/c779_tokens.xml`.
- `MicroActivity.java` là tệp lớn (~108 KB), chứa nhiều logic vòng đời; không nên thay toàn bộ hoặc tách lớp nếu chưa có kiểm thử tương ứng.
- Tài liệu cũ có chỗ chưa đồng bộ: `docs/PROJECT_STATE.md` ghi 1.3.6 trong khi `VERSION` ghi 1.4.2. Đây là sai khác tài liệu, không tự kết luận phiên bản phát hành.

## Thay đổi trong lượt này

- Tạo nhánh riêng `giao-dien-12-thiet-ke`, không ghi trực tiếp lên `main`.
- Bổ sung `contentDescription` và khả năng focus cho ô thao tác trong `HomeSheet` để cải thiện khả năng truy cập.
- Đồng bộ tài liệu trạng thái và tạo bản ghi bàn giao này.
- Chưa tuyên bố build, test hoặc kiểm thử thiết bị thành công.

## Quy tắc tiếp tục

1. Dùng `SessionStore.snapshot()` làm nguồn dữ liệu phiên dùng chung; không tạo bản sao ở Thư viện, Phiên, QuickPanel, thông báo hoặc bong bóng.
2. Mọi lệnh thay đổi trạng thái phiên phải đi qua lớp điều phối/chính sách hiện có; giao diện chỉ phát yêu cầu.
3. Lệnh nguy hiểm (đóng tab, đóng tất cả, dừng game) phải tôn trọng khóa tab và trạng thái online.
4. Một phiên chỉ có một trạng thái hợp lệ theo `SessionState`; tránh cập nhật trạng thái trực tiếp từ nhiều UI.
5. Giữ nguyên các quyết định hiện có trong `docs/DECISIONS.md`; không tự ý thay đổi số tab, macro hoặc hành vi tự mở lại tab nếu tài liệu quyết định không cho phép.
6. Mỗi nhóm thiết kế cần được đối chiếu với source trước khi code; ghi file/function cụ thể và tiêu chí nghiệm thu.
7. Sau mỗi nhóm thay đổi: cập nhật `CHANGELOG.md`, `docs/PROJECT_STATE.md`, `docs/TESTING.md`, `docs/DEBUG_LOG.md` và `docs/AI_CHANNEL.md` khi phù hợp.
8. Chỉ ghi `[ĐÃ CHẠY]` khi có log chạy thật; build CI, unit test và kiểm thử máy thật phải phân biệt.
9. Commit tiếng Việt; giữ nhánh riêng và mở PR để Claude/Cherry review, không tự merge.

## Hạng mục cần Claude tiếp tục

- Lập bảng ánh xạ đủ 12 thiết kế → màn hình/lớp hiện có → phần thiếu → file cần sửa → tiêu chí test.
- Ưu tiên hoàn thiện trung tâm Phiên và đồng bộ trạng thái vì đây là nền tảng cho các giao diện còn lại.
- Kiểm tra kỹ `SessionStore`, `CommandBus`, `Policy`, `MicroActivity`, `QuickPanel` và `SessionRows` trước khi sửa logic vòng đời.
- Xác minh CI/build hiện tại; nếu CI đỏ, xử lý lỗi build độc lập trước khi mở rộng tính năng.

## Trạng thái xác minh

- Source: [ĐÃ ĐỌC MÃ] các tệp nêu trên ở base đã ghi.
- Thay đổi accessibility: đã ghi trên nhánh làm việc.
- Build / unit test / thiết bị: [CHƯA CHẠY] trong lượt bàn giao này.
