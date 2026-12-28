# Nhật ký thay đổi

Chỉ ghi những gì **phiên bản hiện tại** có. Lịch sử các bản trước không còn được lưu ở đây.

## [1.4.2] — Đang phát triển

- Bong bóng nổi tự ẩn khi giao diện chính của ứng dụng (Thư viện, Phiên, Khác, Cài đặt...) đang ở phía trước, hiện lại khi rời ra (chưa kiểm chứng trên thiết bị).
- Thanh trên của game không còn lặp tên game khi thanh tab đã ghi tên đó.
- Sửa bộ nhớ game thành cửa sổ nổi kéo được, không che bàn phím thao tác; game mạng vẫn dùng được kèm cảnh báo (tốc độ game vốn đã vậy).
- Hộp "có tiến trình bị tắt" chỉ báo khi sập, treo hoặc hết bộ nhớ (không báo khi do vuốt đóng hay trình dọn dẹp); thêm công tắc tắt hẳn trong Khác.
- Màn thiết lập cũ được thay bằng "Cài đặt chi tiết" theo giao diện Che779; lối vào cũ chuyển thẳng sang màn mới.
- Viết lại lớp Che779: MicroActivity (3600 → ~2100 dòng) tách thành các lớp nhỏ (proxy, bàn phím, chế độ pin, bảng nhanh, lưới/cửa sổ nổi/bong bóng, số tab), AppsListFragment tách trang Công cụ và nhập ZIP. Không đổi tính năng; chưa kiểm chứng trên thiết bị.
- Sửa theo video thử bản dev: cửa sổ nổi một game chạy tiếp thay vì kẹt "Tạm dừng"; mở app từ biểu tượng không còn đóng màn hình game (MainActivity đổi singleTask → singleTop); thẻ "ĐANG CHẠY" hết hạn sau 7 giây thay vì 20; mở phiên đã mất báo "Phiên game đã dừng" và về menu thay vì hộp lỗi; không báo "Hết RAM" của tiến trình chính; ghi vết mọi lần tiến trình game bị tắt; nền cửa sổ tối (hết chớp trắng); tiêu đề không còn "0 game" khi chưa nạp; bỏ nhãn "chỉ offline" ở Sửa bộ nhớ. Chưa kiểm chứng trên thiết bị.
- Chế độ "Mỗi game một tiến trình riêng" không còn tạo thêm thẻ trong danh sách ứng dụng gần đây: mọi game nằm chung một tác vụ với ứng dụng (chưa kiểm chứng trên thiết bị).
- Trang Phiên: thêm dòng đo RAM/CPU của các tiến trình game và cảnh báo khi máy sắp thiếu bộ nhớ (chưa kiểm chứng trên thiết bị).
- Bắt đầu đợt đối chiếu 12 thiết kế giao diện; mới bổ sung nhãn truy cập và focus cho ô thao tác trong bảng trượt ở màn hình chính.
- Chưa hoàn thành 12 thiết kế. Build/unit test đang chờ CI; TalkBack trên thiết bị chưa kiểm chứng.

## [1.4.1.1] — Đang phát triển (chưa kiểm chứng trên máy thật)

- Giữ game sống khi về menu: dịch vụ nền luôn bật khi mở game (không phụ thuộc quyền bong bóng), bật lại khi rời màn hình; giữ CPU khi tắt màn hình.
- Ô Âm thanh trong bảng nhanh.

## [1.4.1] — Đang phát triển (chưa kiểm chứng trên máy thật)

- Giao diện mới theo bản mẫu: Thư viện, Phiên, Công cụ, Khác; thanh trên game, bảng nhanh, hộp "Rời khỏi game" ba lựa chọn, bong bóng có danh sách phiên.
- Chế độ Cô lập (mỗi game một tiến trình riêng, tối đa 3) và nhiều cửa sổ nổi (mỗi game một cửa sổ, tối đa 3).
- Thanh công cụ nổi trong game (Macro, Bộ nhớ, Tốc độ); proxy có Thêm/Sửa/Xóa từng dòng.
- Danh sách phiên giữ được khi về menu (nhịp sống 4 giây); game được xếp Online ngay khi bắt đầu thử mạng.
- Macro cảm ứng và sửa macro; sửa bộ nhớ không chắn game; menu gom thư mục; giới hạn số cửa sổ nổi; hộp chẩn đoán tiến trình bị tắt.
- Thông báo gọn (Mở menu / Chế độ pin / Dừng hết), màn chào mừng lần đầu, hộp xin quyền dạng thẻ, mục "Khi có sự cố" ở trang Công cụ.
- Macro: lưu nhiều macro có tên dùng chung các tab, tốc độ phát ½x/1x/2x. Sao lưu cả thư viện: xuất và nhập zip.
- Cập nhật: hiện ghi chú, dung lượng, SHA-256; "Tải và cài" tải trong app và đối chiếu SHA-256 trước khi cài.
- Chưa làm lại: màn cấu hình game (vẫn là form cũ có nhóm), trang Macro riêng, bàn phím ảo kiểu Nokia, công tắc âm thanh, màn hình chính V2.

Chưa kiểm chứng trên máy thật (`NOT_RUN`). Lát cắt đầu của bản 1.4.0:

- **Số phiên bản:** `versionName` luôn dạng số `M.m.p.r` (ví dụ `1.4.0.0`); `versionCode` tính từ file `VERSION` theo công thức `M*100000000 + m*1000000 + p*10000 + r`, tăng đơn điệu và không phụ thuộc git. Bỏ hậu tố `-dev-N`. Đổi cách tính là một chiều: máy đã cài bản mới không cài lại được bản cũ có `versionCode` nhỏ hơn.
- **Cập nhật:** kiểm tra bản mới nhất trên GitHub, so sánh theo từng số (không so chữ); báo rõ bản mới hơn, bằng nhau hoặc nhỏ hơn bản phát hành; lỗi mạng thì vẫn mở được trang tải thủ công.
- **Trang chủ mới:** tiêu đề, ba chip (Tác vụ, Đang chạy, Sắp xếp), lưới game 3 cột, thanh điều hướng nổi 3 mục (Trang chủ, Thêm, Khác). Bỏ Bộ sưu tập và Tìm kiếm.
- **Tác vụ:** game thoát màn hình vẫn được giữ; chip Tác vụ đưa game về, chip Đang chạy liệt kê và đóng từng tác vụ hoặc đóng tất cả.
- **Nhấn giữ game:** bảng trượt mới (Khởi chạy, Thiết lập, Ghim lên đầu, Đổi tên, Lối tắt, Cài đặt lại, Gỡ cài đặt, Thông tin).
- **Khác (cài đặt):** nhóm "Mặc định J2ME" ở đầu, "Che779 thêm" ở giữa, "Thông tin" ở cuối (cập nhật, hướng dẫn, giới thiệu, lưu nhật ký, thoát hoàn toàn).
- **Chưa làm:** tốc độ giả lập, sửa bộ nhớ game, mục "Tác vụ" trong menu trong game, chỉnh lại màu các màn trong game. Bản V2 giữ giao diện cũ (overlay có bản layout riêng).

## [1.3.6] — Bản phát hành

- **Workflow:** CI trên main build thêm bản clone (artifact `Che779-Android-Clone-APK`) để clone luôn đi theo bản chính; Termux đã chuyển sang Che779-Linux.
Gói `com.che779.emulator`, `versionCode 136`. Mọi thứ của 1.3.3, thêm các mục dưới đây. Chưa kiểm chứng trên máy thật (`DEVICE_VERIFIED` chưa có); CI build bản chính xanh (`CI_VERIFIED`). Bản V2 (thử nghiệm) giữ nguyên `dev-2.0.1`, chưa build lại.
- Khởi động lại tab hàng loạt (nhập 1-6, 1,3,5); khóa tab; tự khởi động lại tab treo hoặc thoát ngoài ý muốn (tắt mặc định, tối đa 5 lần liên tiếp).
- Trang hướng dẫn sử dụng (hỏi một lần lúc mở app đầu; có trong Thiết lập và menu game).
- Quản lý proxy ở Thiết lập: không giới hạn số lượng, lọc HTTP/SOCKS4/SOCKS5, nhập file hoặc dán, kiểm tra hàng loạt (có chế độ Tự động), xóa đã chọn/chết/theo bộ lọc.
- Nút +: nhớ danh sách game, không quét lại mỗi lần bấm.
- Hướng dẫn sử dụng làm lại thành từng trang (vuốt hoặc Tiếp/Quay lại).
- Bàn phím Che779 thêm kiểu "Phím tắt": thêm/sửa/xóa nút, mỗi nút bấm một chuỗi phím.
- Cập nhật chuyển sang thủ công: mở trang tải bản mới nhất trong trình duyệt (bỏ tải/cài trong app và công tắc tự kiểm tra).
- Cài đặt, proxy, macro, phím tắt, ảnh nền bàn phím sao lưu vào thư mục Che779Data cạnh thư mục game, cài lại app tự khôi phục.
- Menu game: "Khởi động lại tab"; "Khóa tab" tự đổi thành "Mở khóa tab" khi tab đang khóa. Giao diện quản lý proxy làm lại.
- Menu xếp lại theo nhóm; sửa chữ "Khóa hướng màn hình".
- Đồng bộ phím theo nhóm màu (chấm màu trong hộp thoại, dải màu dưới tab).
- Bỏ bàn phím J2ME gốc và mục "Sửa bàn phím ảo"; dùng bàn phím Che779.
- Tùy biến bàn phím Che779 trong Cài đặt: độ trong suốt, cỡ nút, giao diện, ảnh nền.
- Bàn phím Che779 gõ chữ vào ô nhập (TextBox/TextField).
- Macro phím có cảnh báo lần đầu; cửa sổ nổi nhỏ kéo thả được (Ghi, Phát, lặp ×1/×10/∞, Xóa); phát không giới hạn thời gian cho tới khi bấm Dừng.

## [1.3.3] — Bản phát hành

Gói `com.che779.emulator`, `versionCode 133`. Mọi thứ của 1.3.2, thêm:
- Việt hóa comment trong mã lớp vỏ Che779 và dọn tài liệu. **Không đổi chức năng.** Chưa kiểm chứng trên máy thật.
- Bản V2 (thử nghiệm) giữ nguyên `dev-2.0.1` (`versionCode 201`).

## [1.3.2] — Bản phát hành

Gói `com.che779.emulator`, `versionCode 132`. Mọi thứ của 1.3.1, thêm:
- **Sửa lỗi nghiêm trọng:** bấm dồn các nút thanh công cụ không còn chồng nhiều hộp thoại (nền tối chồng nền tối). Chỉ một hộp thoại tại một thời điểm; nút thanh công cụ có chống bấm đúp (500 ms) và bị bỏ qua khi đang có hộp thoại.
- **Lấp đầy ô lưới** (công tắc trong Cài đặt, **mặc định tắt**): ô theo hình dạng game, tự chọn 2 hoặc 3 cột sao cho vừa màn hình (tối đa 3 cột); trên 12 tab giữ cỡ ô và vuốt xuống.
- **Lấp đầy cửa sổ nổi** (công tắc riêng, mặc định tắt): cửa sổ nổi co theo hình dạng game, kéo đổi cỡ vẫn giữ tỉ lệ.
- **Kiểm tra cập nhật** (Cài đặt, mục "Cập nhật"): so với Release `v*` mới nhất của GitHub, hiện ghi chú, tải APK, đối chiếu SHA-256 với `SHA256SUMS.txt` rồi mở trình cài đặt (giữ dữ liệu vì cùng khoá ký). Công tắc "Tự kiểm tra khi mở app" (mặc định tắt, tối đa một lần/ngày). Bản clone chỉ mở trang tải. Chưa kiểm chứng trên máy thật.
- Chưa kiểm chứng trên máy thật: cả ba mục trên. Công tắc ở Cài đặt chạy ở tiến trình khác với màn hình game, nên có thể chỉ có hiệu lực sau khi mở lại lưới.

## [dev-2.0.1] — Bản V2 (thử nghiệm, tag `dev-2.0.1`)

Gói `com.che779.emulatorv2`, tên "Che779 Emulator V2", dữ liệu `J2ME-Che779v2`, `versionCode 201`. Có mọi tính năng của 1.3.1, thêm:
- Danh sách game: nút **nguồn** (thoát hẳn, có hỏi), nút **xoá** từng game (có hỏi); giữ vào game vẫn hiện công cụ J2ME; "Sắp xếp" chuyển vào menu 3 chấm.
- Nút **Giao diện game** mở lưới ô; tab đầu là ô **"Mở game"** để chọn game (khi đã có tab thì không còn ô "Thêm tab" thừa).
- Mỗi ô: tiêu đề, ✕, proxy, dừng, phóng to. ✕ ở tab cuối = thoát game, về ô "Mở game"; ✕ lần nữa báo "Không được xoá tab cuối cùng".
- Nút "+" thanh dưới (bấm một lần) thêm một ô "Mở game" trống; chạm ô để chọn game. Cửa sổ nổi: 2 ô/dòng, kéo rộng gần hết màn hình thì 3 ô/dòng.
- **Kiểm tra cập nhật** (Cài đặt → Cập nhật): kênh tag `dev-*` (kể cả pre-release), tệp `Che779-AndroidV2-<ver>.apk`; cách hoạt động như bản chính.
- Công tắc **Lấp đầy ô lưới** / **Lấp đầy cửa sổ nổi** (mặc định BẬT; tắt = kiểu bản chính); sửa lỗi bấm dồn chồng nhiều hộp thoại (gộp từ bản chính 1.3.2).
- **Chế độ thêm game**: thủ công (chọn game) hoặc tự động (bản sao game tab đang chọn); lưu qua các lần mở app.
- Chưa kiểm chứng trên máy thật: giao diện trống khi chưa có game, thao tác nút nguồn dừng game nền.

## [1.3.1] — Bản phát hành

Nền: J2ME Loader 1.8.2. Gói `com.che779.emulator`, `versionCode 131`.

### Mới trong 1.3.1 (so với 1.3.0)
- Sửa: rời dạng lưới tự tắt đồng bộ tab (tránh thao tác lan sang tab khác); thu nhỏ vùng thả X của bóng nổi.
- Proxy mới: tách khỏi "Chuyển hướng IP"; form Host/Port/User/Pass + HTTP/SOCKS4/SOCKS5 (danh sách); bảng theo tab (lưới/cửa sổ nổi) có chọn, sửa, xoá, tích bật/tắt; nhập TXT/JSON/CSV hoặc dán; nút Kiểm tra; dữ liệu dùng chung.
- Thông báo: bộ đếm thời gian chạy; chu kỳ cập nhật chọn trong Cài đặt (mặc định 5 phút).
- **Xin quyền lần đầu mở app** (từng bước, mỗi quyền hỏi một lần, từ chối không chặn app): bong bóng/hiển thị trên ứng dụng khác → thông báo → bỏ tối ưu pin.
- Quay lại từ cửa sổ nổi (chế độ danh sách): dựng lại khung game và áp lại thanh công cụ/thanh hệ thống/vị trí lớp phím J2ME để hết lệch/ghost (giả thuyết: thanh tác vụ ẩn/hiện làm lệch bố cục).
- Sửa lỗi "SetCurrentEvent … child already has a parent" (màn hình ma, không bấm được OK) khi quay lại từ cửa sổ nổi/đa nhiệm: gỡ view khỏi cha cũ trước khi gắn và dựng lại view khi nối lại phiên đang chạy.
- **Cửa sổ nổi**: kéo ngón trên bất kỳ nút nào của thanh công cụ là di chuyển được cửa sổ (chạm nhẹ vẫn là bấm nút); nút thu nhỏ theo bề ngang cửa sổ (22–34dp).
- **Chia dex nhỏ hơn**: mỗi file dex tối đa 150 class (trước 500), tối đa 6 luồng song song; jar trên 300 class mới chia.
- **Sửa bản ghép x6**: tách dex theo từng file .jar thay vì giải nén ra thư mục (tránh mất class do trùng tên hoa/thường). Cần cài lại bản ghép.
- **Thanh nút cửa sổ nổi**: `<` `>` + ô số tab (chạm để chọn tab), `*` (bản ghép), proxy ⇄, đồng bộ ô vuông (hộp thoại chọn tab), khởi động lại tab ⟳ (có nút Đổi proxy). Hộp thoại hiện trên cửa sổ nổi.
- **Cài đặt mới**: Treo Online (chế độ pin, cấp độ ẩn), Bóng nổi (chỉ hiện khi treo, kích thước, độ trong), Tối ưu hiệu năng (Headless). Sửa lỗi bàn phím J2ME "ma" sau khi đóng bàn phím Nokia (giờ ẩn hẳn).
- **Bàn phím Nokia và Android** (hai biểu tượng riêng), chọn ở thanh dưới hoặc ngay trên bàn phím.
- **Thanh icon phía dưới** gom mọi chức năng; thanh tab phía trên chỉ còn số tab.
- **Khởi động lại tab/nhập số tab** trong menu ba chấm; tab cũ được đóng hẳn cùng các kết nối trước khi mở lại.
- **Bong bóng hiện ngay khi vào game**; nhấn giữ chỉ mở menu, chạm để thu game vào cửa sổ nổi.
- **Chạy ngầm** kể cả khi xóa khỏi recents; chỉ dừng hẳn bằng "Thoát" ở menu chính hoặc nút "Dừng" ở thông báo.
- **Thông báo** có nút "Chế độ" và "Dừng", hiện chế độ pin hiện tại.
- **Nhập game từ file ZIP** ở menu chính.
- Sửa lỗi treo giao diện khi thoát tab cuối.
- **Phát hành tự động** khi gắn thẻ `vX.Y.Z`: APK chính, APK clone (`com.che779.emulatorv2`, dữ liệu `J2ME-Che779v2`) và `SHA256SUMS.txt` (tính sau cùng trên đúng các file đăng).

### Tính năng của ứng dụng

### Đã được chủ dự án thử trên máy thật
- **Đa tab:** mỗi game là một phiên riêng trong cùng một ứng dụng; cấu hình hiển thị và mạng riêng từng tab.
- **Thanh tab dạng danh sách:** đổi tên tab bằng chạm giữ, nhân bản tab, chọn game.
- **Chế độ lưới:** xem nhiều game cùng lúc, chuyển qua lại với danh sách.
- **Bong bóng nổi:** thu game thành bong bóng kéo được; chạm để mở cửa sổ game nổi (đổi cỡ, thu nhỏ).
- **Treo, ẩn, ngủ màn hình, quản lý bộ nhớ:** Treo (ngừng vẽ), nhiều mức ẩn, ngủ màn hình đen, tự dọn bộ nhớ, cảnh báo RAM thấp.
- **Proxy theo tab và chuyển hướng IP:** SOCKS5/HTTP, danh sách proxy, gán hàng loạt.

### Có trong bản này, chưa được xác nhận trên máy thật
- Đồng bộ phím giữa các tab (tick từng tab).
- Bàn phím ảo kiểu J2ME (chế độ lưới, cửa sổ nổi, thay thế bàn phím gốc khi bị lỗi).
- Số tab cố định (đóng tab 3 rồi mở lại vẫn là tab 3); dữ liệu tài khoản theo số tab.
- Thoát hẳn có hỏi *Thoát hết / Đóng tab này*.
- Đường dẫn `c:/` → `J2ME-Che779/`, dự phòng `fs/c/` rồi `/sdcard/`.
- Bong bóng: kéo vào ✕ để tắt, chạm đúp mở ứng dụng; ô Cài đặt nhanh; 4 chế độ pin (Bình thường, Tiết kiệm, Siêu tiết kiệm, Headless).
- Bản clone: workflow tạo thêm bản cài độc lập (tên gói, tên app, thư mục dữ liệu riêng).

### Bảo mật và độ ổn định
- Workflow clone kiểm tra dữ liệu nhập; khóa ký thử chỉ dùng cho bản thử, bản release chỉ ký khi được cấp đủ 4 biến `CHE779_RELEASE_*`.
- Nhật ký chẩn đoán xoay vòng (tối đa 3 MiB mỗi thế hệ); giới hạn thread dump 3 lần/tab và 20 lần/tiến trình.
- Cấu hình mạng từ chối cổng ngoài 1–65535, địa chỉ IPv6 và giao thức lạ.

### Phát hành
- Mỗi lần gắn thẻ `vX.Y.Z`, GitHub tự kiểm thử, build và tạo `Che779-Android-<phiên bản>.apk` cùng `SHA256SUMS.txt`.
