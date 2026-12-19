package ru.playsoftware.j2meloader;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

/**
 * First-run permission flow, one step at a time: floating bubble, notifications, battery.
 * Every step is asked at most once; refusing never blocks the app.
 */
public final class PermissionWizard {
	private static final String KEY = "perm_wizard_step";
	private static final int STEP_OVERLAY = 0, STEP_NOTIF = 1, STEP_BATTERY = 2, DONE = 3;
	private static boolean showing;

	private PermissionWizard() {
	}

	public static void next(final Activity a) {
		if (showing || a.isFinishing()) {
			return;
		}
		if (welcome(a)) {
			return;
		}
		final SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(a);
		final int step = sp.getInt(KEY, STEP_OVERLAY);
		switch (step) {
			case STEP_OVERLAY:
				if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(a)) {
					advance(sp, a);
					return;
				}
				ask(a, sp, "bong bóng nổi",
						"Cho phép hiển thị trên ứng dụng khác để game chạy trong cửa sổ nổi và bong bóng khi bạn thoát ra màn hình chính.",
						() -> a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
								Uri.parse("package:" + a.getPackageName()))));
				break;
			case STEP_NOTIF:
				if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(a,
						Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
					advance(sp, a);
					return;
				}
				ask(a, sp, "thông báo",
						"Cho phép thông báo để hiện nút \"Chế độ\" và \"Dừng\" và giữ game chạy nền ổn định.",
						() -> ActivityCompat.requestPermissions(a,
								new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4711));
				break;
			case STEP_BATTERY:
				PowerManager pm = (PowerManager) a.getSystemService(Context.POWER_SERVICE);
				if (Build.VERSION.SDK_INT < 23 || pm == null || pm.isIgnoringBatteryOptimizations(a.getPackageName())) {
					advance(sp, a);
					return;
				}
				ask(a, sp, "chạy nền không bị hạn chế pin",
						"Chọn \"Không hạn chế\" (không tối ưu pin) cho ứng dụng để hệ thống không tắt game khi chạy nền.",
						() -> {
							try {
								a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
										Uri.parse("package:" + a.getPackageName())));
							} catch (Exception e) {
								try {
									a.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
								} catch (Exception ignored) {
								}
							}
						});
				break;
			default:
				break;
		}
	}

	private static void advance(SharedPreferences sp, Activity a) {
		sp.edit().putInt(KEY, sp.getInt(KEY, STEP_OVERLAY) + 1).apply();
		next(a);
	}

	private static android.view.View card(Activity a, String title, String msg) {
		float d = a.getResources().getDisplayMetrics().density;
		android.widget.LinearLayout box = new android.widget.LinearLayout(a);
		box.setOrientation(android.widget.LinearLayout.VERTICAL);
		int p = (int) (20 * d);
		box.setPadding(p, p, p, (int) (8 * d));
		box.setBackgroundResource(R.drawable.tk_card);
		android.widget.TextView t = new android.widget.TextView(a);
		t.setText(title);
		t.setTextSize(18);
		t.setTypeface(null, android.graphics.Typeface.BOLD);
		t.setTextColor(a.getResources().getColor(R.color.tk_text));
		android.widget.TextView m = new android.widget.TextView(a);
		m.setText(msg);
		m.setTextSize(14);
		m.setLineSpacing(0, 1.2f);
		m.setTextColor(a.getResources().getColor(R.color.tk_dim));
		m.setPadding(0, (int) (10 * d), 0, 0);
		box.addView(t);
		box.addView(m);
		return box;
	}

	private static void style(AlertDialog dlg) {
		android.view.Window w = dlg.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
		}
		android.app.Activity a = dlg.getOwnerActivity();
		int acc = dlg.getContext().getResources().getColor(R.color.tk_accent);
		int dim = dlg.getContext().getResources().getColor(R.color.tk_dim);
		if (dlg.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
			dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(acc);
		}
		if (dlg.getButton(AlertDialog.BUTTON_NEGATIVE) != null) {
			dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(dim);
		}
	}

	/** Màn chào mừng, chỉ hiện một lần ở lần chạy đầu. */
	public static boolean welcome(final Activity a) {
		final SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(a);
		if (sp.getBoolean("welcome_shown", false) || a.isFinishing()) {
			return false;
		}
		showing = true;
		AlertDialog dlg = new AlertDialog.Builder(a)
				.setView(card(a, "Chào mừng đến Che779",
						"1. Thêm game: bấm nút + trên Thư viện rồi chọn file .jar hoặc .jad.\n"
								+ "2. Chạy nhiều game cùng lúc: mỗi game là một tab, thu nhỏ thành cửa sổ nổi hoặc bong bóng.\n"
								+ "3. Công cụ: macro, sửa bộ nhớ, tốc độ và proxy nằm trong thanh công cụ nổi."))
				.setCancelable(false)
				.setPositiveButton("Bắt đầu", (d, w) -> {
					showing = false;
					sp.edit().putBoolean("welcome_shown", true).apply();
					next(a);
				})
				.create();
		dlg.show();
		style(dlg);
		return true;
	}

	private static void ask(final Activity a, final SharedPreferences sp, String title, String msg,
							final Runnable action) {
		showing = true;
		AlertDialog dlg = new AlertDialog.Builder(a)
				.setView(card(a, "Cho phép " + title.toLowerCase() + "?", msg))
				.setCancelable(false)
				.setPositiveButton("Cấp quyền", (d, w) -> {
					showing = false;
					sp.edit().putInt(KEY, sp.getInt(KEY, STEP_OVERLAY) + 1).apply();
					action.run();
				})
				.setNegativeButton("Để sau", (d, w) -> {
					showing = false;
					advance(sp, a);
				})
				.create();
		dlg.show();
		style(dlg);
	}
}
