/*
 *  Che779 Android - trang "Khác": cài đặt gom theo mục đích sử dụng.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.config.ProfilesActivity;
import ru.playsoftware.j2meloader.settings.MachineMode;

/** Dựng trang Khác từ SharedPreferences; ghi thẳng vào cùng khoá với màn Cài đặt chi tiết. */
final class MorePage {
	private final Activity activity;
	private final SharedPreferences sp;
	private final LinearLayout box;
	private final Runnable onAbout;

	MorePage(Activity activity, SharedPreferences sp, LinearLayout box, Runnable onAbout) {
		this.activity = activity;
		this.sp = sp;
		this.box = box;
		this.onAbout = onAbout;
	}

	/** Dựng lại toàn bộ trang theo giá trị hiện tại. */
	void build() {
		final Context c = activity;
		box.removeAllViews();
		buildMachineCard(c);

		box.addView(SessionRows.sectionLabel(c, "GIAO DIỆN"));
		LinearLayout g = SessionRows.group(c);
		SessionRows.settingRow(c, g, R.drawable.tki_moon, "Chủ đề", "Tối, sáng hoặc theo giờ",
				choiceLabel(R.array.pref_theme_entries, R.array.pref_theme_values, "pref_theme",
						c.getString(R.string.pref_theme_default)),
				() -> chooseList("Chủ đề", R.array.pref_theme_entries, R.array.pref_theme_values, "pref_theme",
						c.getString(R.string.pref_theme_default)));
		bool(g, R.drawable.tki_eye, "Toàn màn hình", "Ẩn thanh trạng thái", "pref_main_fullscreen", true);
		box.addView(g);

		box.addView(SessionRows.sectionLabel(c, "HIỆU NĂNG VÀ PIN"));
		g = SessionRows.group(c);
		SessionRows.settingRow(c, g, R.drawable.tki_battery, "Chế độ pin", "Bình thường · Tiết kiệm · Siêu tiết kiệm",
				powerLabel(), () -> chooseList("Chế độ pin", R.array.pref_power_entries, R.array.pref_power_values,
						"pref_power_mode", "0"));
		bool(g, R.drawable.tki_chip, "Tự dọn bộ nhớ", "Khi còn ít bộ nhớ trống", "pref_mem_auto", true);
		bool(g, R.drawable.tki_info, "Báo khi tiến trình bị tắt", "Hiện hộp giải thích khi game sập hoặc hết bộ nhớ",
				javax.microedition.shell.ExitReasons.PREF_REPORT, true);
		box.addView(g);

		box.addView(SessionRows.sectionLabel(c, "PHÍM VÀ MÀN HÌNH"));
		g = SessionRows.group(c);
		SessionRows.settingRow(c, g, R.drawable.tki_keyboard, "Bàn phím ảo", "Kích thước, độ mờ, giao diện",
				sp.getInt("pref_kp_size", 100) + "%", this::chooseKeypadSize);
		bool(g, R.drawable.tki_vibrate, "Rung khi chạm", null, "pref_vibration_switch", true);
		bool(g, R.drawable.tki_camera, "Giữ màn hình sáng", null, "pref_wakelock_switch", false);
		box.addView(g);

		box.addView(SessionRows.sectionLabel(c, "TAB VÀ BONG BÓNG"));
		g = SessionRows.group(c);
		bool(g, R.drawable.tki_layers, "Lưới lấp đầy", "Ô co theo hình game", "pref_fill_grid",
				c.getResources().getBoolean(R.bool.default_fill_grid));
		bool(g, R.drawable.tki_record, "Thanh công cụ nổi", "Macro, Bộ nhớ, Tốc độ nằm sẵn trong game",
				"pref_tool_dock", true);
		bool(g, R.drawable.tki_layers, "Mỗi game một cửa sổ nổi", "Từ 2 tab trở lên, mỗi tab một cửa sổ riêng",
				"pref_multi_float", true);
		SessionRows.settingRow(c, g, R.drawable.tki_window, "Số cửa sổ nổi tối đa", "Tab vượt quá số này vẫn chạy nền, mở lại từ bong bóng",
				String.valueOf(floatMax()), () -> new AlertDialog.Builder(activity)
						.setTitle("Số cửa sổ nổi tối đa")
						.setSingleChoiceItems(new String[]{"2", "3", "4"}, floatMax() - 2, (d, which) -> {
							sp.edit().putString("pref_multi_float_max", String.valueOf(which + 2)).apply();
							d.dismiss();
							build();
						})
						.setNegativeButton(android.R.string.cancel, null)
						.show());
		SessionRows.switchRow(c, g, R.drawable.tki_download, "Bong bóng", "Kích thước, độ mờ, chỉ hiện khi treo",
				sp.getBoolean("pref_bubble_enabled", true), (b, on) -> {
					sp.edit().putBoolean("pref_bubble_enabled", on).apply();
					if (on && android.os.Build.VERSION.SDK_INT >= 23
							&& !android.provider.Settings.canDrawOverlays(activity)) {
						activity.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
								android.net.Uri.parse("package:" + activity.getPackageName())));
					}
				});
		bool(g, R.drawable.tki_layers, "Mỗi game một tiến trình riêng", "Tối đa 3 game cô lập, tốn thêm RAM",
				javax.microedition.shell.IsoSlots.PREF_ISOLATE_ALL, false);
		SessionRows.settingRow(c, g, R.drawable.tki_lock, "Mức ẩn", "Tắt · Mềm · Kín · Ẩn hoàn toàn",
				choiceLabel(R.array.pref_hide_entries, R.array.pref_hide_values, "pref_hide_level", "0"),
				() -> chooseList("Mức ẩn", R.array.pref_hide_entries, R.array.pref_hide_values, "pref_hide_level", "0"));
		box.addView(g);

		box.addView(SessionRows.sectionLabel(c, "DỮ LIỆU"));
		g = SessionRows.group(c);
		SessionRows.settingRow(c, g, R.drawable.tki_folder, "Thư mục game", Config.getEmulatorDir(), null,
				() -> activity.startActivity(new Intent(activity, AdvancedSettingsActivity.class)));
		SessionRows.settingRow(c, g, R.drawable.tki_save, "Hồ sơ cấu hình", "Cấu hình đã lưu, dùng lại cho game khác",
				null, () -> activity.startActivity(new Intent(activity, ProfilesActivity.class)));
		box.addView(g);

		box.addView(SessionRows.sectionLabel(c, "THÔNG TIN"));
		g = SessionRows.group(c);
		SessionRows.settingRow(c, g, R.drawable.tki_refresh, "Cập nhật",
				"Bản " + ru.playsoftware.j2meloader.update.UpdateManager.currentVersion(activity) + " · kiểm tra ngay", null,
				() -> ru.playsoftware.j2meloader.update.UpdateManager.check(activity, true));
		SessionRows.settingRow(c, g, R.drawable.tki_sun, "Cài đặt chi tiết",
				"Giao diện, phím, hiệu năng, bong bóng, dữ liệu", null,
				() -> activity.startActivity(new Intent(activity, AdvancedSettingsActivity.class)));
		SessionRows.settingRow(c, g, R.drawable.tki_info, "Giới thiệu", "Phiên bản và giấy phép thành phần", null, onAbout);
		SessionRows.settingRow(c, g, R.drawable.tki_exit, "Thoát hoàn toàn", "Đóng mọi game đang chạy và thoát ứng dụng",
				null, () -> {
					javax.microedition.shell.BubbleService.quitGames(activity.getApplicationContext());
					activity.finish();
				});
		box.addView(g);
	}

	private void bool(LinearLayout g, int icon, String title, String sub, final String key, boolean def) {
		SessionRows.switchRow(activity, g, icon, title, sub, sp.getBoolean(key, def),
				(b, on) -> sp.edit().putBoolean(key, on).apply());
	}

	private void buildMachineCard(Context c) {
		LinearLayout card = SessionRows.group(c);
		card.setPadding(SessionRows.dp(c, 14), SessionRows.dp(c, 12), SessionRows.dp(c, 14), SessionRows.dp(c, 14));
		card.addView(SessionRows.text(c, "Chế độ máy", 15, R.color.tk_text, false));
		LinearLayout seg = new LinearLayout(c);
		seg.setOrientation(LinearLayout.HORIZONTAL);
		seg.setBackgroundResource(R.drawable.tk_dock);
		seg.setPadding(SessionRows.dp(c, 4), SessionRows.dp(c, 4), SessionRows.dp(c, 4), SessionRows.dp(c, 4));
		LinearLayout.LayoutParams sl = SessionRows.margins(c, 0, 10, 0, 0);
		sl.height = SessionRows.dp(c, 46);
		seg.setLayoutParams(sl);
		String cur = MachineMode.current(sp);
		for (int i = 0; i < MachineMode.VALUES.length; i++) {
			final String v = MachineMode.VALUES[i];
			TextView t = SessionRows.text(c, MachineMode.LABELS[i], 13,
					v.equals(cur) ? R.color.tk_accent : R.color.tk_dim, false);
			t.setGravity(Gravity.CENTER);
			if (v.equals(cur)) {
				t.setBackgroundResource(R.drawable.tk_dock_on);
			}
			t.setOnClickListener(x -> {
				MachineMode.apply(sp, v);
				build();
			});
			seg.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
		}
		card.addView(seg);
		TextView d = SessionRows.text(c, "Đổi cùng lúc chế độ pin, dọn bộ nhớ, tự ngủ và chu kỳ thông báo. "
				+ "Chọn Tự chọn để chỉnh từng mục.", 12, R.color.tk_dim, false);
		d.setPadding(0, SessionRows.dp(c, 10), 0, 0);
		card.addView(d);
		box.addView(card);
	}

	private String powerLabel() {
		String v = sp.getString("pref_power_mode", "0");
		return "1".equals(v) ? "Tiết kiệm" : "2".equals(v) ? "Siêu tiết kiệm" : "Bình thường";
	}

	private String choiceLabel(int entriesRes, int valuesRes, String key, String def) {
		String[] entries = activity.getResources().getStringArray(entriesRes);
		String[] values = activity.getResources().getStringArray(valuesRes);
		String v = sp.getString(key, def);
		for (int i = 0; i < values.length && i < entries.length; i++) {
			if (values[i].equals(v)) {
				return entries[i];
			}
		}
		return "";
	}

	private int floatMax() {
		try {
			return Math.max(2, Math.min(4, Integer.parseInt(sp.getString("pref_multi_float_max", "3"))));
		} catch (Exception e) {
			return 3;
		}
	}

	private void chooseList(String title, int entriesRes, int valuesRes, final String key, String def) {
		final String[] entries = activity.getResources().getStringArray(entriesRes);
		final String[] values = activity.getResources().getStringArray(valuesRes);
		String cur = sp.getString(key, def);
		int checked = -1;
		for (int i = 0; i < values.length; i++) {
			if (values[i].equals(cur)) {
				checked = i;
			}
		}
		new AlertDialog.Builder(activity)
				.setTitle(title)
				.setSingleChoiceItems(entries, checked, (d, which) -> {
					sp.edit().putString(key, values[which]).apply();
					d.dismiss();
					build();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void chooseKeypadSize() {
		final int[] sizes = {70, 85, 100, 115, 130, 140};
		String[] names = new String[sizes.length];
		int checked = -1;
		int cur = sp.getInt("pref_kp_size", 100);
		for (int i = 0; i < sizes.length; i++) {
			names[i] = sizes[i] + "%";
			if (sizes[i] == cur) {
				checked = i;
			}
		}
		new AlertDialog.Builder(activity)
				.setTitle("Kích thước bàn phím ảo")
				.setSingleChoiceItems(names, checked, (d, which) -> {
					sp.edit().putInt("pref_kp_size", sizes[which]).apply();
					d.dismiss();
					build();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}
}
