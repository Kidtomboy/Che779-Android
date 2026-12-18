/*
 *  Che779 Emulator - cập nhật thủ công: mở trang tải bản mới nhất trong trình duyệt để người dùng tự tải và cài đè.
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package ru.playsoftware.j2meloader.update;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

import androidx.appcompat.app.AlertDialog;

import ru.playsoftware.j2meloader.R;

public final class UpdateManager {
	private static final String LATEST = "https://github.com/Kidtomboy/Che779-Android/releases/latest";
	private static final String ALL = "https://github.com/Kidtomboy/Che779-Android/releases";

	private UpdateManager() {
	}

	/** Bản V2 (tag "dev-") không nằm ở "latest" nên mở danh sách Releases; bản chính mở thẳng bản mới nhất. */
	private static String pageUrl(Activity a) {
		return "dev-".equals(a.getString(R.string.update_tag_prefix)) ? ALL : LATEST;
	}

	public static void check(final Activity a, boolean manual) {
		final String url = pageUrl(a);
		final String cur = currentVersion(a);
		final String prefix = a.getString(R.string.update_tag_prefix);
		final AlertDialog wait = new AlertDialog.Builder(a)
				.setTitle("Cập nhật")
				.setMessage("Đang kiểm tra bản mới nhất...")
				.setNegativeButton("Đóng", null)
				.show();
		new Thread(() -> {
			final String tag = fetchLatestTag(prefix);
			a.runOnUiThread(() -> {
				if (a.isFinishing()) {
					return;
				}
				wait.dismiss();
				show(a, url, cur, tag, prefix);
			});
		}, "che779-update").start();
	}

	private static int dp(Activity a, int v) {
		return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
	}

	private static android.graphics.drawable.GradientDrawable shape(Activity a, int color, int radiusDp, int stroke) {
		android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(dp(a, radiusDp));
		if (stroke != 0) {
			g.setStroke(dp(a, 1), stroke);
		}
		return g;
	}

	private static android.widget.TextView text(Activity a, String t, int sp, int color, boolean bold) {
		android.widget.TextView v = new android.widget.TextView(a);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(color);
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	private static android.widget.TextView button(Activity a, String label, boolean primary) {
		android.widget.TextView b = text(a, label, 14, primary ? 0xFF10201B : 0xFFD8DDE2, primary);
		b.setGravity(android.view.Gravity.CENTER);
		b.setBackground(shape(a, primary ? 0xFF9CC5B5 : 0xFF22272C, 16, primary ? 0 : 0xFF2D343B));
		return b;
	}

	private static void show(final Activity a, final String url, String cur, String tag, String prefix) {
		String title;
		String status;
		boolean newer = false;
		if (tag == null) {
			title = "Không kiểm tra được";
			status = "Không có mạng hoặc GitHub không phản hồi. Bạn vẫn có thể mở trang tải để tự xem.";
		} else {
			int c = compare(parse(cur, ""), parse(tag, prefix));
			String latest = versionText(parse(tag, prefix));
			if (c < 0) {
				newer = true;
				title = "Có bản mới " + latest;
				status = "Tải về và cài đè lên bản cũ. Dữ liệu game được giữ nguyên. Hãy kiểm tra nội dung thay đổi ở trang tải trước khi cài.";
			} else if (c == 0) {
				title = "Bạn đang dùng bản mới nhất";
				status = "Phiên bản " + latest + ".";
			} else {
				title = "Bản đang dùng mới hơn bản đã phát hành";
				status = "Bản đang dùng " + cur + " mới hơn bản phát hành " + latest + ". Không nên cài bản cũ hơn.";
			}
		}
		android.widget.LinearLayout root = new android.widget.LinearLayout(a);
		root.setOrientation(android.widget.LinearLayout.VERTICAL);
		root.setPadding(dp(a, 20), dp(a, 14), dp(a, 20), dp(a, 20));
		android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
		bg.setColor(0xFF1B1F23);
		float r = dp(a, 26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		root.setBackground(bg);
		android.widget.LinearLayout head = new android.widget.LinearLayout(a);
		head.setOrientation(android.widget.LinearLayout.HORIZONTAL);
		head.setGravity(android.view.Gravity.CENTER_VERTICAL);
		head.addView(text(a, title, 18, 0xFFD8DDE2, true),
				new android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		android.widget.TextView pill = text(a, "Bạn đang dùng " + cur, 11, 0xFF9CC5B5, false);
		pill.setBackground(shape(a, 0xFF243630, 12, 0));
		pill.setPadding(dp(a, 10), dp(a, 4), dp(a, 10), dp(a, 4));
		head.addView(pill);
		root.addView(head);
		android.widget.TextView st = text(a, status, 14, 0xFF8B949C, false);
		st.setPadding(0, dp(a, 12), 0, dp(a, 14));
		root.addView(st);
		android.widget.LinearLayout btns = new android.widget.LinearLayout(a);
		btns.setOrientation(android.widget.LinearLayout.HORIZONTAL);
		final android.app.Dialog dialog = new android.app.Dialog(a);
		android.widget.TextView later = button(a, "Để sau", false);
		later.setOnClickListener(v -> dialog.dismiss());
		android.widget.LinearLayout.LayoutParams ll = new android.widget.LinearLayout.LayoutParams(0, dp(a, 52), 1f);
		ll.setMarginEnd(dp(a, 6));
		btns.addView(later, ll);
		android.widget.TextView open = button(a, newer ? "Mở trang tải" : "Xem trang tải", true);
		open.setOnClickListener(v -> {
			dialog.dismiss();
			try {
				a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
			} catch (Exception e) {
				Toast.makeText(a, "Không mở được trình duyệt, hãy sao chép đường dẫn", Toast.LENGTH_LONG).show();
			}
		});
		android.widget.LinearLayout.LayoutParams ol = new android.widget.LinearLayout.LayoutParams(0, dp(a, 52), 1.4f);
		ol.setMarginStart(dp(a, 6));
		btns.addView(open, ol);
		root.addView(btns);
		android.widget.TextView copy = text(a, "Sao chép đường dẫn", 12, 0xFF8B949C, false);
		copy.setGravity(android.view.Gravity.CENTER);
		copy.setPadding(0, dp(a, 12), 0, 0);
		copy.setOnClickListener(v -> {
			ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
			if (cm != null) {
				cm.setPrimaryClip(ClipData.newPlainText("Che779", url));
				Toast.makeText(a, "Đã sao chép", Toast.LENGTH_SHORT).show();
			}
		});
		root.addView(copy);
		dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
		dialog.setContentView(root);
		android.view.Window w = dialog.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
			w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
			w.setGravity(android.view.Gravity.BOTTOM);
		}
		dialog.show();
	}

	/** Lấy tên thẻ của bản phát hành mới nhất; null nếu lỗi mạng hoặc dữ liệu lạ. */
	private static String fetchLatestTag(String prefix) {
		HttpURLConnection c = null;
		try {
			boolean dev = "dev-".equals(prefix);
			URL u = new URL(dev ? "https://api.github.com/repos/Kidtomboy/Che779-Android/releases?per_page=30"
					: "https://api.github.com/repos/Kidtomboy/Che779-Android/releases/latest");
			c = (HttpURLConnection) u.openConnection();
			c.setConnectTimeout(8000);
			c.setReadTimeout(8000);
			c.setRequestProperty("Accept", "application/vnd.github+json");
			if (c.getResponseCode() != 200) {
				return null;
			}
			StringBuilder sb = new StringBuilder();
			try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
				char[] buf = new char[4096];
				int n;
				while ((n = r.read(buf)) > 0 && sb.length() < 400000) {
					sb.append(buf, 0, n);
				}
			}
			if (!dev) {
				return new JSONObject(sb.toString()).optString("tag_name", null);
			}
			JSONArray arr = new JSONArray(sb.toString());
			int[] best = null;
			String bestTag = null;
			for (int i = 0; i < arr.length(); i++) {
				String t = arr.getJSONObject(i).optString("tag_name", "");
				if (!t.startsWith(prefix)) {
					continue;
				}
				int[] v = parse(t, prefix);
				if (best == null || compare(best, v) < 0) {
					best = v;
					bestTag = t;
				}
			}
			return bestTag;
		} catch (Exception e) {
			return null;
		} finally {
			if (c != null) {
				c.disconnect();
			}
		}
	}

	/** Tách "v1.4.0", "dev-2.0.1", "1.3.6.1234" thành 4 số; phần thiếu là 0, ký tự lạ bị bỏ. */
	static int[] parse(String s, String prefix) {
		if (s == null) {
			s = "";
		}
		if (!prefix.isEmpty() && s.startsWith(prefix)) {
			s = s.substring(prefix.length());
		}
		int dash = s.indexOf('-');
		if (dash > 0) {
			s = s.substring(0, dash);
		}
		int[] v = new int[4];
		String[] parts = s.replaceAll("[^0-9.]", "").split("\\.");
		for (int i = 0, k = 0; i < parts.length && k < 4; i++) {
			if (parts[i].isEmpty()) {
				continue;
			}
			try {
				v[k++] = Math.min(Integer.parseInt(parts[i]), 99999);
			} catch (NumberFormatException e) {
				k++;
			}
		}
		return v;
	}

	/** Âm nếu a nhỏ hơn b, 0 nếu bằng, dương nếu a lớn hơn b (so từng số, không so chữ). */
	static int compare(int[] a, int[] b) {
		for (int i = 0; i < 4; i++) {
			if (a[i] != b[i]) {
				return a[i] < b[i] ? -1 : 1;
			}
		}
		return 0;
	}

	private static String versionText(int[] v) {
		return v[0] + "." + v[1] + "." + v[2] + "." + v[3];
	}

	/** Số phiên bản đang chạy, bỏ hậu tố "-dev-N" của bản dựng thử. */
	public static String currentVersion(Activity a) {
		try {
			String v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
			int i = v.indexOf('-');
			return i > 0 ? v.substring(0, i) : v;
		} catch (Exception e) {
			return "0";
		}
	}
}
