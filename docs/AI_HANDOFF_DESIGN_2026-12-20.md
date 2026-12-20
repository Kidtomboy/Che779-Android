# Bàn giao Claude — đợt 12 thiết kế giao diện

Ngày: 2026-12-20  
Repository: `Kidtomboy/Che779-Android`  
Nhánh: `main`  
HEAD đã rà soát: `5f985a905c0342f80c025ebecdaf7411d3bc58fc`  
Base đối chiếu: `e19c0fbc39f2c53893ddadc61f6506155eb3cde7`  
Ngôn ngữ commit và tài liệu: tiếng Việt.

## Yêu cầu của Cherry

Dùng 12 ảnh thiết kế làm đích tham chiếu cho thư viện game, phiên đang chạy, thao tác game, sửa bộ nhớ, snapshot/backup, cập nhật, hướng dẫn, màn hình game dọc/ngang, nhập văn bản, soạn bố cục phím, đa tab/lưới, cửa sổ nổi/bong bóng, công cụ, proxy, macro, thông báo, thiết lập và xử lý sự cố. Các nguyên tắc kiến trúc trong ảnh là tiêu chí bắt buộc, không phải gợi ý trang trí.

## Xác nhận repository và lịch sử

- Cherry đã yêu cầu đẩy thẳng lên `main`; vì vậy tài liệu này không được ghi nhánh làm việc riêng hoặc yêu cầu PR.
- Danh sách nhánh GitHub tại lần rà soát chỉ có `main` và `build-v2`; không có `giao-dien-12-thiet-ke`.
- So sánh `e19c0fbc39f2c53893ddadc61f6506155eb3cde7` → `5f985a905c0342f80c025ebecdaf7411d3bc58fc` cho thấy 5 commit, thay đổi 5 tệp. Phần mã ứng dụng được thêm trong đợt này là 3 dòng accessibility trong `HomeSheet.tile()`; chưa có triển khai đầy đủ 12 thiết kế.
- Commit HEAD hiện tại: `5f985a905c0342f80c025ebecdaf7411d3bc58fc`, thông điệp `Ghi thay đổi giao diện đang phát triển vào nhật ký`.
- CI run [50588880681](https://github.com/Kidtomboy/Che779-Android/actions/runs/50588880681) đang chạy khi ghi tài liệu; trạng thái build/unit test chưa được xác nhận.

## Bản đồ source ban đầu — không đồng nghĩa nghiệm thu

| Khu vực trong thiết kế | Thành phần source đã tìm thấy | Việc cần xác minh / hoàn thiện |
|---|---|---|
| Thư viện | `AppsListFragment`, `HomeSheet`, `TileStyle` | Bố cục danh sách/ô, nhãn trạng thái, thêm game, tìm kiếm/sắp xếp |
| Phiên đang chạy | `SessionStore`, `SessionRows`, `QuickPanel` | Một danh sách phiên duy nhất trên mọi bề mặt; bộ lọc, mở/tạm dừng/đóng |
| Nhấn giữ game | `HomeSheet`, các menu trong `MicroActivity` | Đủ hành động, xác nhận thao tác nguy hiểm, trạng thái khóa/online |
| Sửa bộ nhớ | `MemoryScanner`, `MemoryEditorDialog` | Tìm/lọc kiểu dữ liệu, sửa an toàn, cảnh báo game online |
| Snapshot/backup | `DataSnapshots`, `SnapshotHelper`, `Che779Backup` | Tự chụp trước khi sửa, khôi phục có thể hoàn tác, xuất/nhập toàn thư viện |
| Cập nhật | `UpdateManager` | SHA-256, phiên bản, lỗi mạng, nội dung cập nhật và cài đặt an toàn |
| Hướng dẫn/sự cố | `GuideActivity`, nhật ký chẩn đoán | Đủ hướng dẫn ngắn, lỗi có nguyên nhân và hành động khắc phục |
| Màn hình game / nhập chữ | `MicroActivity`, `VirtualKeyboard`, bàn phím Che779 | Dọc/ngang, vùng chạm, tự hiện/ẩn bàn phím Android khi cần nhập văn bản |
| Soạn bố cục phím | `KeyMapperActivity`, `KeyMapper` | Kéo/thả, chỉnh cỡ/độ mờ, lưu/mặc định, vùng chạm đủ lớn |
| Đa tab/lưới | `GridPanel`, `SessionStore`, `SessionRows` | Chuyển danh sách-lưới, thêm tab, đóng tab, giữ đúng phiên đang chọn |
| Cửa sổ nổi/bong bóng | `FloatingController`, `BubbleService` | Kéo/đổi cỡ, danh sách phiên, quay lại app khác không mất trạng thái |
| Công cụ/Proxy/Macro/thông báo/thiết lập | `QuickPanel`, `ProxyUi`, `ProxyStore`, `MacroLibrary`, `BubbleService`, `SettingsActivity` | Gom chức năng nhất quán, trạng thái hiển thị cùng nguồn dữ liệu, lỗi có hành động |

## Nguyên tắc kiến trúc bắt buộc

1. `SessionStore.snapshot()` là nguồn sự thật duy nhất về danh sách và trạng thái phiên. Không tạo danh sách bản sao ở Thư viện, Phiên, bảng nhanh, thông báo hoặc bong bóng.
2. Mọi thay đổi trạng thái đi qua `CommandBus` và `Policy`; UI chỉ gửi yêu cầu và hiển thị kết quả.
3. Lệnh đóng/dừng phải kiểm tra khóa tab, trạng thái online và vòng đời trước khi gọi executor.
4. Một phiên chỉ có một trạng thái hợp lệ theo `SessionState`; không cập nhật trạng thái song song từ nhiều UI.
5. Không thay toàn bộ `MicroActivity` hoặc tách lớp lớn nếu chưa có test vòng đời phù hợp.
6. Không tự ý đổi số tab, macro, hành vi tự mở lại tab hoặc quyết định đã ghi trong `docs/DECISIONS.md`.
7. Không coi sự tồn tại của class là bằng chứng tính năng hoàn chỉnh; cần kiểm tra call-site, luồng dữ liệu, lỗi và trạng thái rỗng.

## Quy trình tiếp tục

- Làm trực tiếp trên `main`, commit tiếng Việt theo chỉ thị Cherry.
- Trước mỗi nhóm: kiểm tra HEAD mới nhất, xác định file/hàm và tiêu chí chấp nhận.
- Sau mỗi nhóm: thêm/cập nhật unit test; chạy test/build; cập nhật CHANGELOG, TESTING, DEBUG_LOG, PROJECT_STATE và AI_CHANNEL.
- Phân biệt `STATIC_REVIEW`, `UNIT_TEST_VERIFIED`, `CI_VERIFIED`, `DEVICE_VERIFIED`. Không nâng nhãn nếu thiếu bằng chứng.
- Không xóa nhánh/tag/Release và không thay đổi hành vi ngoài phạm vi đã duyệt.

## Trạng thái tại lần bàn giao

- Đã đọc source: các lớp nêu trong bảng.
- Đã thêm accessibility cho ô thao tác trong `HomeSheet.tile()`; chưa xác minh TalkBack trên thiết bị.
- Đã tạo tài liệu bàn giao và ghi nhận tiến độ; các thiết kế còn lại chưa được triển khai/đối chiếu đầy đủ.
- Build/unit test: chờ CI run 50588880681 hoàn tất.
- Thiết bị thật: `NOT_RUN`.
- Ưu tiên tiếp theo: hoàn thành ma trận nghiệm thu chi tiết cho trung tâm Phiên; rà soát mọi nơi đọc/ghi session trước khi sửa UI.
