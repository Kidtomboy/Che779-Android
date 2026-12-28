package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import java.io.IOException;

import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.info.AboutDialogFragment;
import ru.playsoftware.j2meloader.config.ProfilesActivity;
import ru.playsoftware.j2meloader.util.LogUtils;

/** Trang Công cụ: thẻ công cụ, nhật ký và hướng xử lý sự cố. */
final class ToolsPage {
	interface Host {
		void pickZip();

		void backupOut();

		void backupIn();

		void showAdd();

		void showSessions();
	}

	private final Fragment f;
	private final LinearLayout box;
	private final Host host;

	ToolsPage(Fragment f, LinearLayout box, Host host) {
		this.f = f;
		this.box = box;
		this.host = host;
	}

	void build() {
		final Context ctx = f.requireContext();
		final FragmentActivity activity = f.requireActivity();
		box.removeAllViews();
		View proxy = SessionRows.toolCard(ctx, R.drawable.tki_share, "Proxy",
				"Quản lý proxy, lọc HTTP, SOCKS4, SOCKS5, mỗi tab một đường mạng", null, 0,
				() -> activity.startActivity(new Intent(activity, javax.microedition.shell.ProxyManagerActivity.class)));
		View profiles = SessionRows.toolCard(ctx, R.drawable.tki_save, "Hồ sơ cấu hình",
				"Cấu hình đã lưu, dùng lại cho game khác", null, 0,
				() -> activity.startActivity(new Intent(activity, ProfilesActivity.class)));
		View zip = SessionRows.toolCard(ctx, R.drawable.tki_download, "Nhập từ ZIP",
				"Thêm nhiều game một lần từ file ZIP", null, 0,
				host::pickZip);
		View guide = SessionRows.toolCard(ctx, R.drawable.tki_info, "Hướng dẫn",
				"Cách dùng nhiều tab, phím và cửa sổ nổi", null, 0,
				() -> activity.startActivity(new Intent(activity, ru.playsoftware.j2meloader.GuideActivity.class)));
		box.addView(SessionRows.pair(ctx, proxy, profiles));
		box.addView(SessionRows.pair(ctx, zip, guide));
		View macro = SessionRows.toolCard(ctx, R.drawable.tki_info, "Macro",
				"Ghi và phát lại phím, cảm ứng", "game online: cảnh báo", R.color.tk_sand,
				() -> activity.startActivity(new Intent(activity, javax.microedition.shell.MacroLibraryActivity.class)));
		View speed = SessionRows.toolCard(ctx, R.drawable.tki_info, "Tốc độ giả lập",
				"Nhanh hoặc chậm hơn cho game", "online: có cảnh báo", R.color.tk_sky,
				() -> toolHint("Tốc độ giả lập", "Mở trong game: thanh công cụ nổi, nút Tốc độ. Chỉ có tác dụng với game đã cài bằng bản có hỗ trợ; game cũ cần Cài lại."));
		View mem = SessionRows.toolCard(ctx, R.drawable.tki_info, "Sửa bộ nhớ",
				"Tìm và đổi giá trị đang chạy", "online: có cảnh báo", R.color.tk_rose,
				() -> toolHint("Sửa bộ nhớ", "Mở trong game: thanh công cụ nổi, nút Bộ nhớ. Nhập giá trị, quay lại game cho nó đổi, rồi lọc tiếp bằng giá trị mới. Game online vẫn sửa được nhưng sẽ có cảnh báo, vì máy chủ có thể đặt lại giá trị."));
		View keys = SessionRows.toolCard(ctx, R.drawable.tki_info, "Đồng bộ phím",
				"Dùng chung bố trí phím giữa các tab", null, 0,
				() -> toolHint("Đồng bộ phím", "Mở trong game: Menu, Đồng bộ phím, chọn các tab muốn dùng chung bố trí phím."));
		View backup = SessionRows.toolCard(ctx, R.drawable.tki_save, "Sao lưu dữ liệu",
				"Xuất hoặc nhập dữ liệu lưu của cả thư viện", "tự động", R.color.tk_accent,
				this::showBackupChoice);
		box.addView(SessionRows.pair(ctx, backup, macro));
		box.addView(SessionRows.pair(ctx, speed, mem));
		box.addView(SessionRows.pair(ctx, keys, null));
		box.addView(SessionRows.sectionLabel(ctx, "NHẬT KÝ"));
		LinearLayout g = SessionRows.group(ctx);
		SessionRows.settingRow(ctx, g, R.drawable.tki_download, "Lưu nhật ký lỗi", "Ghi nhật ký ra file để gửi khi báo lỗi",
				null, () -> {
					try {
						LogUtils.writeLog();
						Toast.makeText(activity, R.string.log_saved, Toast.LENGTH_SHORT).show();
					} catch (IOException e) {
						Toast.makeText(activity, R.string.error, Toast.LENGTH_SHORT).show();
					}
				});
		SessionRows.settingRow(ctx, g, R.drawable.tki_info, "Giới thiệu", "Phiên bản và thông tin ứng dụng", null,
				() -> new AboutDialogFragment().show(f.getChildFragmentManager(), "about"));
		box.addView(g);
		box.addView(SessionRows.sectionLabel(ctx, "KHI CÓ SỰ CỐ"));
		LinearLayout h = SessionRows.group(ctx);
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Game thoát ngoài ý muốn",
				"Mở lại game từ Thư viện, hoặc lưu nhật ký để gửi khi báo lỗi", "Nhật ký", () -> {
					try {
						LogUtils.writeLog();
						Toast.makeText(activity, R.string.log_saved, Toast.LENGTH_SHORT).show();
					} catch (IOException e) {
						Toast.makeText(activity, R.string.error, Toast.LENGTH_SHORT).show();
					}
				});
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Game không phản hồi",
				"Trong game: Menu, Tab, Khởi động lại tab. Hoặc đóng phiên ở trang Phiên", "Phiên",
				() -> host.showSessions());
		SessionRows.settingRow(ctx, h, R.drawable.tki_share, "Mất kết nối mạng",
				"Kiểm tra mạng, hoặc đổi sang proxy khác", "Proxy", () -> activity.startActivity(
						new Intent(activity, javax.microedition.shell.ProxyManagerActivity.class)));
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Bộ nhớ còn thấp",
				"Đóng bớt phiên không dùng để hệ thống không tắt game", "Phiên",
				() -> host.showSessions());
		SessionRows.settingRow(ctx, h, R.drawable.tki_download, "Không đọc được game",
				"Chọn lại file .jar hoặc .jad, hoặc nhập từ ZIP", "Chọn file", host::showAdd);
		box.addView(h);
	}

	private void showBackupChoice() {
		new AlertDialog.Builder(f.requireActivity()).setTitle("Sao lưu cả thư viện")
				.setMessage("Dữ liệu lưu của mọi game được tự chụp khi đóng tab. Bạn cũng có thể xuất ra một tệp zip, hoặc nhập lại từ tệp đó. Nên đóng hết phiên trước khi nhập.")
				.setPositiveButton("Xuất ra tệp", (d, w) -> host.backupOut())
				.setNegativeButton("Nhập từ tệp", (d, w) -> host.backupIn())
				.setNeutralButton("Đóng", null).show();
	}

	private void toolHint(String title, String msg) {
		new AlertDialog.Builder(f.requireActivity()).setTitle(title).setMessage(msg)
				.setPositiveButton(android.R.string.ok, null).show();
	}
}
