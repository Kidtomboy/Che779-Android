# Lỗi và rủi ro đã biết

Chủ dự án quyết định: các lỗi dưới đây **chưa sửa, chờ có yêu cầu**.

## Lỗi đang gặp

| # | Lỗi | Chi tiết |
|---|---|---|
| 1 | **Bản ghép nhiều game con (x3/x6/x12) không vào được game con** | Menu ghép hiện nhưng chạm chỉ sáng dòng. Log: 221 lớp có trong jar gốc báo "không tìm thấy" (package `b`…), rồi luồng khởi động kết thúc im lặng. Nghi: file dex chia nhiều phần thiếu/không nạp đủ, hoặc dex cũ còn lại từ lần cài trước. Chưa có log mới để kết luận. Chỉ sửa khi có người trả tiền. |
| 2 | **Bàn phím J2ME gốc thụt xuống sau khi thoát chế độ lưới** | Đang che bằng bàn phím ảo mới và mục menu "Sửa bàn phím ảo". Chưa tìm nguyên nhân gốc (cần `che779-diag.txt` ngay sau lỗi). |
| 3 | Lưới → danh sách có thể trắng màn hình | Đã đổi cách dựng lại view; chưa xác nhận. |

## Hạn chế

- Bàn phím ảo mới **không gõ chữ** vào ô nhập (Form/TextBox dùng ô nhập Android); trên màn hình không phải Canvas chỉ gửi mũi tên + OK.
- `Session.killThreads()` đoán luồng theo tên lớp; hai game trùng tên lớp có thể ngắt nhầm; game cố tình bỏ qua ngắt vẫn có thể sống.
- `Session.current()` rơi về tab đang hiện; `Authenticator` toàn cục có thể lấy nhầm tài khoản proxy khi chạy ở luồng không thuộc tab nào.
- Quyền Manifest rộng + `usesCleartextTraffic=true` chưa có bảng lý do; `MemoryGuard` gọi `System.gc()` chưa đo hiệu quả.
- Chế độ pin Headless chỉ là mức đơn giản (ngừng vẽ + đưa ứng dụng về nền).
- Chưa có đồng bộ chạm (chỉ đồng bộ phím, mặc định tắt).
- Hai bản clone không dùng chung dữ liệu (cài trùng game sẽ tốn gấp đôi dung lượng).
- Tùy chọn đổi thư mục dữ liệu chỉ có tác dụng ở chế độ lưu trữ cũ (Android 10 trở xuống).
- Mã chẩn đoán (`Che779Diag`, log nạp lớp, đếm lớp dex, thread dump) vẫn bật; nên chuyển sang bật bằng cờ trong Cài đặt trước khi phát hành rộng.


## 2026-12-20 — Đợt 1: phiên không được đăng ký vào kho trạng thái trung tâm

- **Mức độ:** HIGH (lỗi tích hợp logic; chưa tái hiện runtime).
- **Độ tin cậy:** HIGH đối với phát hiện tĩnh; runtime reproduction: NOT_RUN.
- **Bằng chứng trước sửa:** `Session.create()` chỉ thêm vào `ALL`; không có `TaskCore.STORE.add()` ở đường tạo phiên. `MidletThread` gọi `TaskCore.STORE.transition(session.id, RUNNING)` sau INIT. `SessionStore.transition()` trả false khi không tìm thấy ID. `TaskCore.setForeground()`, listener và `RunningTasks.publish()` đều đọc từ STORE.
- **Ảnh hưởng dự kiến:** phiên mới không xuất hiện trong snapshot tập trung; các chuyển trạng thái sau đó bị bỏ qua; giao diện/heartbeat liên tiến trình có thể nhận danh sách rỗng hoặc thiếu phiên.
- **Sửa:** thêm `STORE.add()` trong `Session.create()` với trạng thái mặc định OPENING; đồng bộ tên tại `MicroActivity.addSession()` sau khi gán appName/label.
- **Kiểm thử:** thêm `newlyRegisteredSessionCanEnterRunningState` vào `CoreTest.java`; chưa chạy.
- **Không khẳng định:** chưa xác minh bằng thiết bị hoặc runtime log. Không chạy CI trong lúc đợt triển khai còn dang dở.


## Bổ sung đợt triển khai — an toàn thứ tự khởi tạo phiên (2026-12-20)

- Rà soát sâu hơn `Session.create()` cho thấy phiên đã được đưa vào `ALL` và `SessionStore` sau khi gọi `EventQueue.startProcessing()`. Dù INIT hiện được gửi sau khi hàm trả về, thứ tự này vẫn tạo cửa sổ không nhất quán và không dọn kho nếu khởi tạo queue ném lỗi.
- Đã đổi thứ tự: đăng ký vào `TaskCore.STORE` và `Session.ALL` trước khi khởi động event queue; nếu khởi tạo/khởi động ném `RuntimeException` hoặc `Error`, dừng queue (nếu đã tạo), gỡ phiên khỏi hai kho, khôi phục trạng thái active nếu phiên mới vừa chiếm active, rồi ném lỗi tiếp để không che nguyên nhân.
- Tệp: `app/src/main/java/javax/microedition/shell/Session.java`.
- Commit: `d14dea986222adda64cfc4b4c8d292cdd4df2b04`.
- Đây là sửa thứ tự và dọn dẹp khi lỗi ở mức source review; chưa có kiểm thử runtime tạo queue thất bại, chưa chạy unit test/build/CI. Theo yêu cầu Cherry, không chủ động chạy CI khi các đợt code chưa hoàn tất.
- Các nhóm thiết kế còn lại (Memory Editor, Snapshot/Backup, Proxy, Macro, Keyboard/Key Mapper, Floating Window, Update/Guide, Library/UI và kiểm thử đa phiên trên thiết bị) chưa được nghiệm thu; không đánh dấu hoàn tất chỉ vì đã có class tương ứng.


## Bổ sung — bảo đảm thử lại khôi phục bản sao lưu lỗi (2026-12-20)

- Phát hiện tĩnh: `Che779Backup.restoreIfFresh()` trước đây luôn ghi `che779_restored_v1=true` sau khối `catch (Throwable)`, kể cả khi JSON hỏng, nạp SharedPreferences thất bại hoặc chép ảnh nền lỗi. Điều này khiến lần khởi động sau bỏ qua khôi phục vĩnh viễn.
- Sửa `load()` trả về kết quả `Editor.commit()`; chỉ ghi dấu đã khôi phục sau khi file backup tồn tại, JSON đọc được, preferences/macro nạp thành công và ảnh nền (nếu có) được chép xong. Khi không có backup hoặc có lỗi, giữ MARK=false để thử lại lần sau.
- Tệp: `app/src/main/java/javax/microedition/shell/Che779Backup.java`; commit `ea70441e01ac16674c22095c1c3ccd4ef82c7104`.
- Chưa có kiểm thử Android SharedPreferences/IO cho lỗi JSON hoặc commit false; chưa chạy unit test/build/CI. Đây là sửa source, chưa phải xác minh runtime.
