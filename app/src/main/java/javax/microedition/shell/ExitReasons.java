/*
 *  Che779 Android - hỏi hệ thống vì sao tiến trình game hoặc app lần trước bị tắt (Android 11 trở lên).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.preference.PreferenceManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class ExitReasons {
	private static final String K_LAST = "che779_last_exit_ts";

	private ExitReasons() {
	}

	private static String label(int r) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
			return String.valueOf(r);
		}
		switch (r) {
			case ApplicationExitInfo.REASON_LOW_MEMORY:
				return "Hết RAM, hệ thống tắt để lấy bộ nhớ";
			case ApplicationExitInfo.REASON_CRASH:
				return "Lỗi chương trình (crash Java)";
			case ApplicationExitInfo.REASON_CRASH_NATIVE:
				return "Lỗi chương trình (crash native)";
			case ApplicationExitInfo.REASON_ANR:
				return "Treo, không phản hồi";
			case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE:
				return "Dùng quá nhiều tài nguyên";
			case ApplicationExitInfo.REASON_DEPENDENCY_DIED:
				return "Tiến trình phụ thuộc đã chết";
			case ApplicationExitInfo.REASON_SIGNALED:
				return "Bị tắt bằng tín hiệu (kill)";
			case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE:
				return "Khởi tạo thất bại";
			case ApplicationExitInfo.REASON_OTHER:
				return "Lý do khác (thường do hệ thống hoặc trình tối ưu pin)";
			default:
				return "Mã " + r;
		}
	}

	private static boolean interesting(int r) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
			return false;
		}
		// chỉ những lần tắt do lỗi thật; "lý do khác" là do trình dọn dẹp hoặc hệ thống, không phải sự cố của ứng dụng
		return r == ApplicationExitInfo.REASON_CRASH || r == ApplicationExitInfo.REASON_CRASH_NATIVE
				|| r == ApplicationExitInfo.REASON_ANR || r == ApplicationExitInfo.REASON_LOW_MEMORY
				|| r == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE
				|| r == ApplicationExitInfo.REASON_INITIALIZATION_FAILURE;
	}

	/** Người dùng bật hoặc tắt hộp báo tiến trình bị tắt (trang Khác). */
	public static final String PREF_REPORT = "pref_exit_report";

	private static final String SELF_FILE = "self_quit.mark";

	/** Ghi lại rằng chính ứng dụng sắp tắt tiến trình, để không báo đó là sự cố. */
	public static void markSelfQuit(Context c) {
		try {
			if (c != null) {
				java.io.File f = new java.io.File(c.getFilesDir(), SELF_FILE);
				try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) {
					o.write(1);
				}
				f.setLastModified(System.currentTimeMillis());
			}
		} catch (Throwable ignored) {
		}
	}

	/** Mô tả những lần tắt bất thường chưa báo (từ lần hỏi trước), hoặc null nếu không có. Mỗi lần tắt chỉ báo một lần. */
	public static String pending(Context c) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
			return null;
		}
		try {
			ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
			if (am == null) {
				return null;
			}
			SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(c);
			if (!sp.getBoolean(PREF_REPORT, true)) {
				sp.edit().putLong(K_LAST, System.currentTimeMillis()).apply(); // bật lại sau này thì không báo dồn
				return null;
			}
			long last = sp.getLong(K_LAST, 0L);
			List<ApplicationExitInfo> l = am.getHistoricalProcessExitReasons(c.getPackageName(), 0, 10);
			long newest = last;
			java.io.File sf = new java.io.File(c.getFilesDir(), SELF_FILE);
			long selfTs = sf.isFile() ? sf.lastModified() : 0L;
			StringBuilder b = new StringBuilder();
			SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault());
			for (ApplicationExitInfo i : l) {
				newest = Math.max(newest, i.getTimestamp());
				long ts = i.getTimestamp();
				if (selfTs > 0 && ts >= selfTs - 3000 && ts <= selfTs + 30000) {
					continue;
				}
				if (i.getTimestamp() <= last) {
					continue;
				}
				String p = i.getProcessName() == null ? "?" : i.getProcessName();
				p = p.contains(":") ? p.substring(p.indexOf(':')) : "(chính)";
				if (p.startsWith(":midlet")) {
					// ghi vết mọi lần tiến trình game bị tắt (kể cả lý do "khác") để biết ai tắt
					Breadcrumbs.note(c, "thoát " + p + " lý do=" + i.getReason() + " " + i.getDescription());
				}
				// tiến trình chính bị hệ thống thu hồi RAM khi chạy nền là bình thường, không báo
				if (!interesting(i.getReason())
						|| (p.equals("(chính)") && i.getReason() == ApplicationExitInfo.REASON_LOW_MEMORY)) {
					continue;
				}
				b.append("• ").append(f.format(new Date(i.getTimestamp()))).append(" · tiến trình ").append(p)
						.append("\n  ").append(label(i.getReason()));
				String d = i.getDescription();
				if (d != null && !d.isEmpty()) {
					b.append("\n  ").append(d);
				}
				b.append('\n');
			}
			sp.edit().putLong(K_LAST, newest).apply();
			if (b.length() == 0) {
				return null;
			}
			String trail = Breadcrumbs.tail(c, 14);
			if (!trail.isEmpty()) {
				b.append("\nVết gần nhất:\n").append(trail);
			}
			return b.toString();
		} catch (Throwable e) {
			return null;
		}
	}
}
