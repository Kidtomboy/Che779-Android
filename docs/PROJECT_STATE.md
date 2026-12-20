# Trạng thái dự án — Che779 Android

**Phiên bản nguồn:** `1.4.2` (đọc từ `VERSION`; không đồng nghĩa đã phát hành).
**Nhánh mặc định:** `main`.
**HEAD tại lần rà soát:** `5f985a905c0342f80c025ebecdaf7411d3bc58fc`.
**Đợt công việc:** đối chiếu và triển khai 12 thiết kế giao diện Cherry cung cấp.
**Nguyên tắc:** commit tiếng Việt, làm trực tiếp trên `main` theo chỉ thị Cherry; không tạo nhánh/PR nếu Cherry không yêu cầu.

## Nền tảng mã nguồn đã xác nhận

- Lõi phiên: `SessionStore`, `SessionInfo`, `SessionState`, `CommandBus`, `Policy` tại `app/src/main/java/com/che779/core/`.
- Giao diện chính: `HomeSheet`, `SessionRows`; giao diện trong game: `MicroActivity`, `QuickPanel`, `GridPanel`, `FloatingController`.
- Công cụ hiện có: `MemoryScanner`, `MemoryEditorDialog`, `DataSnapshots`, `SnapshotHelper`, `MacroLibrary`, `MacroEditor`, `ProxyStore`, `ProxyUi`, `ProxyTester`, `GuideActivity`, `UpdateManager`, `KeyMapperActivity`.
- Bộ token giao diện: `app/src/main/res/values/c779_tokens.xml`.
- Unit tests lõi hiện có: `CoreTest.java`, `SnapshotTest.java`, `DiagnosticLogStoreTest.java`.

## Trạng thái triển khai 12 thiết kế

| Nhóm thiết kế | Mã nguồn liên quan đã tìm thấy | Kết luận ban đầu |
|---|---|---|
| Thư viện / danh sách game | `HomeSheet`, `AppsListFragment`, `TileStyle` | Có nền tảng; cần đối chiếu bố cục và thao tác với mẫu |
| Trung tâm Phiên | `SessionStore`, `SessionRows`, `QuickPanel` | Có mô hình phiên tập trung; cần xác minh mọi bề mặt cùng đọc snapshot |
| Menu thao tác game | `HomeSheet`, `QuickPanel`, `MicroActivity` | Có thành phần; cần kiểm kê từng hành động và trạng thái |
| Sửa bộ nhớ | `MemoryScanner`, `MemoryEditorDialog` | Có công cụ; cần xác minh lọc, kiểu dữ liệu, cảnh báo online |
| Bản chụp / sao lưu | `DataSnapshots`, `SnapshotHelper`, `Che779Backup` | Có logic lưu; cần kiểm tra đường khôi phục và bảo toàn dữ liệu |
| Cập nhật | `UpdateManager` | Có luồng cập nhật; cần xác minh hash, thông báo và xử lý lỗi |
| Hướng dẫn / sự cố | `GuideActivity`, nhật ký chẩn đoán | Có hướng dẫn; cần đối chiếu đủ tình huống và hành động |
| Trong game dọc/ngang, nhập văn bản | `MicroActivity`, bàn phím Che779 / `VirtualKeyboard` | Cần kiểm thử bố cục, xoay màn hình và luồng nhập chữ |
| Soạn bố cục phím | `KeyMapperActivity`, `KeyMapper` | Có thành phần cấu hình; cần đối chiếu kéo/thả, lưu và mặc định |
| Nhiều tab / lưới | `GridPanel`, `SessionStore`, `SessionRows` | Có nền tảng; cần kiểm tra chuyển đổi, thêm/đóng tab và đồng bộ |
| Cửa sổ nổi / bong bóng | `FloatingController`, `BubbleService` | Có triển khai; cần kiểm thử vòng đời và quyền overlay |
| Công cụ / Proxy / Macro / thông báo / thiết lập | `ProxyUi`, `MacroLibrary`, `QuickPanel`, `BubbleService`, `SettingsActivity` | Có nhiều phần; cần đánh giá riêng từng chức năng và trạng thái |

Bảng trên chỉ xác nhận **đã tìm thấy mã nguồn liên quan**, không xác nhận giao diện đã khớp thiết kế hoặc hành vi đã đạt nghiệm thu.

## Tiến độ và bằng chứng Git

- Cherry yêu cầu làm trực tiếp trên `main`; không tạo nhánh mới và không chờ PR.
- Không có nhánh `giao-dien-12-thiet-ke` trong danh sách nhánh GitHub tại lần kiểm tra này.
- Base đối chiếu: `e19c0fbc39f2c53893ddadc61f6506155eb3cde7`.
- HEAD được kiểm tra: `5f985a905c0342f80c025ebecdaf7411d3bc58fc`.
- So sánh base → HEAD: 5 commit; các tệp thay đổi gồm `HomeSheet.java`, `CHANGELOG.md`, `docs/AI_CHANNEL.md`, `docs/PROJECT_STATE.md`, `docs/AI_HANDOFF_DESIGN_2026-12-20.md`.
- Thay đổi mã trong `HomeSheet.tile()`: thêm `contentDescription` và focus cho ô thao tác. Chưa có bằng chứng kiểm thử TalkBack trên thiết bị.
- CI cho HEAD `5f985a9`: workflow `Build bản dev (tự động)`, run [50588880681](https://github.com/Kidtomboy/Che779-Android/actions/runs/50588880681) đang chạy tại thời điểm ghi nhận; chưa kết luận xanh/đỏ.
- Không tuyên bố build hoặc unit test thành công trước khi workflow hoàn tất.

## Tiêu chí hoàn tất

1. Có ma trận đối chiếu từng thiết kế: màn hình, thành phần hiện có, thiếu/sai, tệp/hàm dự kiến, tiêu chí nghiệm thu.
2. Không tạo nguồn dữ liệu phiên thứ hai; các giao diện đọc từ `SessionStore.snapshot()`.
3. Mọi lệnh trạng thái đi qua `CommandBus` và `Policy`; không gọi thẳng tiến trình game từ UI.
4. Lệnh nguy hiểm tôn trọng khóa tab, trạng thái online và trạng thái vòng đời.
5. Có unit test cho logic mới; CI chạy thành công trên đúng HEAD.
6. Kiểm thử thiết bị được ghi riêng; không lấy CI thay cho thiết bị thật.
7. Cập nhật `CHANGELOG.md`, `docs/TESTING.md`, `docs/DEBUG_LOG.md`, `docs/AI_CHANNEL.md` và tài liệu bàn giao tương ứng bằng bằng chứng thực tế.
8. Commit và nội dung bàn giao dùng tiếng Việt.


## Tiến độ triển khai thực tế — đợt 1 (2026-12-20)

**HEAD mới nhất đã ghi:** `9880b79f3555a298a2a91ce9ee20c5b20ce4e7b7` trên `main`.

| Hạng mục | Thay đổi | Bằng chứng | Trạng thái |
|---|---|---|---|
| Đăng ký phiên | `Session.create()` thêm phiên vào `TaskCore.STORE` ngay ở `OPENING` | `Session.java`, commit `06c48d2` | Đã sửa source |
| Tên hiển thị | Đồng bộ tên vào store sau khi gán tên game/nhãn | `MicroActivity.java`, commit `2f33028` | Đã sửa source |
| Unit test | Kiểm tra phiên đăng ký có thể chuyển OPENING → RUNNING | `CoreTest.java`, commit `9880b79` | Đã thêm; CHƯA CHẠY |
| CI / build | Không khởi chạy theo yêu cầu Cherry | — | `SKIPPED` đến khi hoàn tất đợt |

Lỗi gốc đã xác nhận bằng source: trước sửa, `Session.create()` đưa phiên vào `Session.ALL` nhưng không gọi `TaskCore.STORE.add()`; `MidletThread` gọi `STORE.transition(id, RUNNING)` sau INIT, nhưng store không có ID đó. Việc sửa đăng ký bảo đảm vòng đời bắt đầu ở `OPENING` trước INIT.

**Chưa hoàn tất:** xác minh mọi đường tạo phiên (bao gồm tiến trình cô lập và phục hồi), trạng thái online/lock, xử lý lỗi INIT, dữ liệu publish liên tiến trình và UI trang Phiên. Không dùng kết quả source review để tuyên bố runtime đã hoạt động.


### Bổ sung trong cùng đợt 1 — đồng bộ nhãn tùy chỉnh

- Khi rà lại thứ tự thực thi, phát hiện tên được ghi vào STORE trước khi `pendingLabel` được áp dụng; đã chuyển `STORE.setName()` xuống sau khi gán nhãn, rồi mới publish snapshot.
- Mở rộng `newlyRegisteredSessionCanEnterRunningState` để kiểm tra tên tùy chỉnh được giữ trong snapshot.
- Commit bổ sung: `088ea1cbf0df5bc370dc8a02c119bf2d6c1a784c` (sửa thứ tự); `a36432b031a644d68d2e3575fc96d7594f2689d8` (mở rộng test).
- Vẫn chưa chạy test/build/CI; CI tiếp tục `SKIPPED` cho đến khi hoàn thành đợt 1.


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
