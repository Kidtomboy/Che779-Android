/*
 *  Che779 Android - màn "Cài đặt chi tiết" theo giao diện Che779, thay cho màn thiết lập cũ của J2ME Loader.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import static ru.playsoftware.j2meloader.util.Constants.PREF_ADD_CUTOUT_AREA;
import static ru.playsoftware.j2meloader.util.Constants.PREF_CUSTOM_BACKGROUND;
import static ru.playsoftware.j2meloader.util.Constants.PREF_EMULATOR_DIR;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import com.nononsenseapps.filepicker.Utils;

import java.io.File;

import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.base.BaseActivity;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.config.ProfilesActivity;
import ru.playsoftware.j2meloader.util.FileUtils;
import ru.playsoftware.j2meloader.util.PickDirResultContract;

public class AdvancedSettingsActivity extends BaseActivity {
	private SharedPreferences sp;
	private LinearLayout box;

	private final ActivityResultLauncher<String> openDirLauncher = registerForActivityResult(
			new PickDirResultContract(), this::onPickDir);
	private final ActivityResultLauncher<String[]> pickBackground = registerForActivityResult(
			new ActivityResultContracts.OpenDocument(), this::onPickBackground);
	private final ActivityResultLauncher<String[]> pickKeypadBg = registerForActivityResult(
			new ActivityResultContracts.OpenDocument(), uri -> {
				if (uri != null) {
					boolean ok = javax.microedition.shell.KeypadStyle.saveBackground(this, uri);
					Toast.makeText(this, ok ? R.string.kp_bg_saved : R.string.kp_bg_failed, Toast.LENGTH_SHORT).show();
				}
			});

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		if (getSupportActionBar() != null) {
			getSupportActionBar().hide();
		}
		sp = PreferenceManager.getDefaultSharedPreferences(this);
		LinearLayout root = new LinearLayout(this);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setBackgroundColor(getResources().getColor(R.color.tk_bg));
		root.setFitsSystemWindows(true);
		LinearLayout head = new LinearLayout(this);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.setPadding(SessionRows.dp(this, 14), SessionRows.dp(this, 10), SessionRows.dp(this, 14), SessionRows.dp(this, 6));
		TextView back = SessionRows.text(this, "←", 22, R.color.tk_text, false);
		back.setPadding(SessionRows.dp(this, 4), SessionRows.dp(this, 4), SessionRows.dp(this, 14), SessionRows.dp(this, 4));
		back.setOnClickListener(v -> finish());
		head.addView(back);
		head.addView(SessionRows.text(this, "Cài đặt chi tiết", 20, R.color.tk_text, true));
		root.addView(head);
		ScrollView sv = new ScrollView(this);
		box = new LinearLayout(this);
		box.setOrientation(LinearLayout.VERTICAL);
		int p = SessionRows.dp(this, 14);
		box.setPadding(p, 0, p, p * 2);
		sv.addView(box);
		root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		setContentView(root);
		build();
	}

	@Override
	protected void onPause() {
		super.onPause();
		javax.microedition.shell.Che779Backup.saveAsync(this);
	}

	private void build() {
		box.removeAllViews();
		LinearLayout g;

		box.addView(SessionRows.sectionLabel(this, "GIAO DIỆN"));
		g = SessionRows.group(this);
		list(g, R.drawable.tki_moon, "Chủ đề", R.array.pref_theme_entries, R.array.pref_theme_values, "pref_theme",
				getString(R.string.pref_theme_default));
		bool(g, R.drawable.tki_moon, "Nền đen", "Cho chủ đề tối", "pref_black_background", false);
		SessionRows.settingRow(this, g, R.drawable.tki_camera, "Hình nền tùy chỉnh", "Đặt ảnh làm nền màn hình chính",
				sp.getString(PREF_CUSTOM_BACKGROUND, null) == null ? "Chưa đặt" : "Đã đặt",
				() -> pickBackground.launch(new String[]{"image/*"}));
		SessionRows.settingRow(this, g, R.drawable.tki_trash, "Xóa hình nền", "Quay lại nền mặc định", null, () -> {
			sp.edit().remove(PREF_CUSTOM_BACKGROUND).apply();
			build();
		});
		bool(g, R.drawable.tki_eye, "Màn hình chính toàn viền", "Ẩn thanh trạng thái ở danh sách game", "pref_main_fullscreen", true);
		bool(g, R.drawable.tki_window, "Thanh hành động trong game", "Hiện ở game toàn màn hình", "pref_actionbar_switch", false);
		bool(g, R.drawable.tki_eye, "Thanh trạng thái trong game", "Hiện ở game toàn màn hình", "pref_statusbar_switch", false);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
			bool(g, R.drawable.tki_window, "Vẽ cả vùng tai thỏ", null, PREF_ADD_CUTOUT_AREA, true);
		}
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "MÀN HÌNH VÀ PHÍM"));
		g = SessionRows.group(this);
		bool(g, R.drawable.tki_camera, "Giữ màn hình sáng", null, "pref_wakelock_switch", false);
		bool(g, R.drawable.tki_camera, "Chụp ảnh màn hình thô", "Chụp đúng độ phân giải game", "pref_screenshot_switch", false);
		bool(g, R.drawable.tki_vibrate, "Rung khi chạm", null, "pref_vibration_switch", true);
		seek(g, R.drawable.tki_keyboard, "Độ mờ bàn phím ảo", "pref_kp_opacity", 30, 100, 100, "%");
		seek(g, R.drawable.tki_keyboard, "Kích thước bàn phím ảo", "pref_kp_size", 70, 140, 100, "%");
		list(g, R.drawable.tki_keyboard, "Giao diện bàn phím ảo", R.array.kp_theme_entries, R.array.kp_theme_values,
				"pref_kp_theme", "light");
		SessionRows.settingRow(this, g, R.drawable.tki_camera, "Nền bàn phím ảo", "Chọn ảnh làm nền phím", null,
				() -> pickKeypadBg.launch(new String[]{"image/*"}));
		SessionRows.settingRow(this, g, R.drawable.tki_trash, "Xóa nền bàn phím ảo", null, null, () ->
				javax.microedition.shell.KeypadStyle.clearBackground(this));
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "HIỆU NĂNG VÀ PIN"));
		g = SessionRows.group(this);
		list(g, R.drawable.tki_battery, "Chế độ pin", R.array.pref_power_entries, R.array.pref_power_values, "pref_power_mode", "0");
		bool(g, R.drawable.tki_chip, "Chạy không giao diện", "Giảm tải khi game ở nền", "pref_headless", false);
		bool(g, R.drawable.tki_chip, "Tự dọn bộ nhớ", "Khi còn ít bộ nhớ trống", "pref_mem_auto", true);
		number(g, R.drawable.tki_chip, "Ngưỡng dọn bộ nhớ (MB)", "Dọn khi bộ nhớ trống thấp hơn mức này", "pref_mem_threshold_mb", "150");
		number(g, R.drawable.tki_refresh, "Chu kỳ kiểm tra bộ nhớ (giây)", null, "pref_mem_interval_s", "30");
		list(g, R.drawable.tki_pause, "Tự ngủ khi không chạm", R.array.che779_sleep_entries, R.array.che779_sleep_values,
				"pref_auto_sleep_sec", "0");
		bool(g, R.drawable.tki_info, "Báo khi tiến trình bị tắt", "Hiện hộp giải thích khi game sập hoặc hết bộ nhớ",
				javax.microedition.shell.ExitReasons.PREF_REPORT, true);
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "TAB VÀ CỬA SỔ NỔI"));
		g = SessionRows.group(this);
		bool(g, R.drawable.tki_grid, "Lưới lấp đầy", "Ô co theo hình game", "pref_fill_grid",
				getResources().getBoolean(R.bool.default_fill_grid));
		bool(g, R.drawable.tki_window, "Cửa sổ nổi lấp đầy", "Game phủ kín cửa sổ nổi", "pref_fill_float",
				getResources().getBoolean(R.bool.default_fill_float));
		bool(g, R.drawable.tki_refresh, "Tự khởi động lại game", "Khi game thoát ngoài ý muốn", "pref_auto_restart", false);
		SessionRows.settingRow(this, g, R.drawable.tki_wifi, "Quản lý proxy", "Proxy dùng chung và riêng từng tab", null,
				() -> startActivity(new Intent(this, javax.microedition.shell.ProxyManagerActivity.class)));
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "BONG BÓNG VÀ THÔNG BÁO"));
		g = SessionRows.group(this);
		bool(g, R.drawable.tki_download, "Chỉ hiện bong bóng khi treo", null, "pref_bubble_only_hang", false);
		seek(g, R.drawable.tki_download, "Kích thước bong bóng", "pref_bubble_size", 32, 96, 56, "");
		seek(g, R.drawable.tki_download, "Độ mờ bong bóng", "pref_bubble_alpha", 20, 100, 85, "%");
		list(g, R.drawable.tki_lock, "Mức ẩn", R.array.pref_hide_entries, R.array.pref_hide_values, "pref_hide_level", "0");
		list(g, R.drawable.tki_refresh, "Chu kỳ cập nhật thông báo", R.array.pref_notif_entries, R.array.pref_notif_values,
				"pref_notif_interval", "5");
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "DỮ LIỆU"));
		g = SessionRows.group(this);
		SessionRows.settingRow(this, g, R.drawable.tki_folder, "Thư mục game", Config.getEmulatorDir(), null, () -> {
			if (FileUtils.isExternalStorageLegacy()) {
				openDirLauncher.launch(null);
			} else {
				openFileManager();
			}
		});
		SessionRows.settingRow(this, g, R.drawable.tki_save, "Hồ sơ cấu hình", "Cấu hình đã lưu, dùng lại cho game khác",
				null, () -> startActivity(new Intent(this, ProfilesActivity.class)));
		bool(g, R.drawable.tki_star, "Thông báo kiểu mascot (3D)", "Thử nghiệm", "micro3d_using_message", false);
		box.addView(g);

		box.addView(SessionRows.sectionLabel(this, "TRỢ GIÚP"));
		g = SessionRows.group(this);
		SessionRows.settingRow(this, g, R.drawable.tki_info, "Hướng dẫn nhanh", "Xem lại cách dùng ứng dụng", null,
				() -> startActivity(new Intent(this, ru.playsoftware.j2meloader.GuideActivity.class)));
		SessionRows.settingRow(this, g, R.drawable.tki_info, "Trợ giúp", "Các câu hỏi thường gặp", null,
				() -> new ru.playsoftware.j2meloader.info.HelpDialogFragment().show(getSupportFragmentManager(), "help"));
		SessionRows.settingRow(this, g, R.drawable.tki_save, "Lưu nhật ký lỗi", "Ghi log gần nhất ra tệp để gửi hỗ trợ", null, () -> {
			try {
				ru.playsoftware.j2meloader.util.LogUtils.writeLog();
				Toast.makeText(this, R.string.log_saved, Toast.LENGTH_SHORT).show();
			} catch (java.io.IOException e) {
				Toast.makeText(this, R.string.error, Toast.LENGTH_SHORT).show();
			}
		});
		box.addView(g);
	}

	private void bool(LinearLayout g, @DrawableRes int icon, String title, String sub, final String key, boolean def) {
		SessionRows.switchRow(this, g, icon, title, sub, sp.getBoolean(key, def),
				(b, on) -> sp.edit().putBoolean(key, on).apply());
	}

	private void list(LinearLayout g, @DrawableRes int icon, final String title, int entriesRes, int valuesRes,
					  final String key, String def) {
		final String[] entries = getResources().getStringArray(entriesRes);
		final String[] values = getResources().getStringArray(valuesRes);
		String cur = sp.getString(key, def);
		int checked = -1;
		for (int i = 0; i < values.length && i < entries.length; i++) {
			if (values[i].equals(cur)) {
				checked = i;
			}
		}
		final int sel = checked;
		SessionRows.settingRow(this, g, icon, title, null, sel >= 0 ? entries[sel] : "", () ->
				new AlertDialog.Builder(this).setTitle(title)
						.setSingleChoiceItems(entries, sel, (d, which) -> {
							sp.edit().putString(key, values[which]).apply();
							d.dismiss();
							build();
						}).setNegativeButton(android.R.string.cancel, null).show());
	}

	private void seek(LinearLayout g, @DrawableRes int icon, final String title, final String key, final int min,
					  final int max, final int def, final String unit) {
		final int cur = sp.getInt(key, def);
		SessionRows.settingRow(this, g, icon, title, null, cur + unit, () -> {
			final SeekBar bar = new SeekBar(this);
			bar.setMax(max - min);
			bar.setProgress(Math.max(min, Math.min(max, cur)) - min);
			final TextView val = SessionRows.text(this, (bar.getProgress() + min) + unit, 16, R.color.tk_text, false);
			val.setGravity(Gravity.CENTER);
			bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
				@Override
				public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
					val.setText((p + min) + unit);
				}

				@Override
				public void onStartTrackingTouch(SeekBar s) {
				}

				@Override
				public void onStopTrackingTouch(SeekBar s) {
				}
			});
			LinearLayout c = new LinearLayout(this);
			c.setOrientation(LinearLayout.VERTICAL);
			int p = SessionRows.dp(this, 20);
			c.setPadding(p, p, p, 0);
			c.addView(val);
			c.addView(bar);
			new AlertDialog.Builder(this).setTitle(title).setView(c)
					.setPositiveButton(android.R.string.ok, (d, w) -> {
						sp.edit().putInt(key, bar.getProgress() + min).apply();
						build();
					}).setNegativeButton(android.R.string.cancel, null).show();
		});
	}

	private void number(LinearLayout g, @DrawableRes int icon, final String title, String sub, final String key, String def) {
		final String cur = sp.getString(key, def);
		SessionRows.settingRow(this, g, icon, title, sub, cur, () -> {
			final EditText in = new EditText(this);
			in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
			in.setText(cur);
			in.setSelection(in.getText().length());
			new AlertDialog.Builder(this).setTitle(title).setView(in)
					.setPositiveButton(android.R.string.ok, (d, w) -> {
						String t = in.getText().toString().trim();
						if (!t.isEmpty()) {
							sp.edit().putString(key, t).apply();
							build();
						}
					}).setNegativeButton(android.R.string.cancel, null).show();
		});
	}

	private void onPickBackground(Uri uri) {
		if (uri == null) {
			return;
		}
		try {
			getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
		} catch (Exception ignored) {
		}
		sp.edit().putString(PREF_CUSTOM_BACKGROUND, uri.toString()).apply();
		build();
	}

	private void onPickDir(Uri uri) {
		if (uri == null) {
			return;
		}
		File file = Utils.getFileForUri(uri);
		String path = file.getAbsolutePath();
		if (!FileUtils.initWorkDir(file)) {
			new AlertDialog.Builder(this).setTitle(R.string.error).setCancelable(false)
					.setMessage(getString(R.string.create_apps_dir_failed, path))
					.setNegativeButton(android.R.string.cancel, null)
					.setPositiveButton(R.string.choose, (d, w) -> openDirLauncher.launch(null)).show();
			return;
		}
		sp.edit().putString(PREF_EMULATOR_DIR, path).apply();
		build();
	}

	private void openFileManager() {
		String authority = getPackageName() + ".documentProvider";
		String root = new File(Config.getEmulatorDir()).getAbsolutePath();
		for (String action : new String[]{Intent.ACTION_VIEW, "android.provider.action.BROWSE"}) {
			try {
				Intent i = new Intent(action);
				i.addCategory(Intent.CATEGORY_DEFAULT);
				i.setData(DocumentsContract.buildRootUri(authority, root));
				i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
						| Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
				startActivity(i);
				return;
			} catch (ActivityNotFoundException ignored) {
			}
		}
		for (String pkg : new String[]{"com.google.android.documentsui", "com.android.documentsui"}) {
			try {
				Intent i = new Intent(Intent.ACTION_MAIN);
				i.setClassName(pkg, "com.android.documentsui.files.FilesActivity");
				i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
				startActivity(i);
				return;
			} catch (ActivityNotFoundException ignored) {
			}
		}
	}
}
