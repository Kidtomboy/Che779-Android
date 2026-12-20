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

	private static final class Release {
		String tag;
		String body = "";
		String apkName;
		String apkUrl;
		long apkSize;
		String sumsUrl;
		String sha;
	}

	private static String httpText(String url, int limit) throws Exception {
		HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
		try {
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
				while ((n = r.read(buf)) > 0 && sb.length() < limit) {
					sb.append(buf, 0, n);
				}
			}
			return sb.toString();
		} finally {
			c.disconnect();
		}
	}

	/** Đọc chi tiết một bản phát hành: ghi chú, tệp APK, kích thước và mã SHA-256 nếu có. */
	private static Release readRelease(JSONObject j) {
		Release r = new Release();
		r.tag = j.optString("tag_name", null);
		r.body = j.optString("body", "");
		JSONArray as = j.optJSONArray("assets");
		for (int i = 0; as != null && i < as.length(); i++) {
			JSONObject a = as.optJSONObject(i);
			if (a == null) {
				continue;
			}
			String n = a.optString("name", "");
			if (n.endsWith(".apk") && (r.apkUrl == null || (r.apkName.contains("Clone") && !n.contains("Clone")))) {
				r.apkName = n;
				r.apkUrl = a.optString("browser_download_url", null);
				r.apkSize = a.optLong("size", 0);
			} else if (n.equals("SHA256SUMS.txt")) {
				r.sumsUrl = a.optString("browser_download_url", null);
			}
		}
		if (r.sumsUrl != null && r.apkName != null) {
			try {
				String t = httpText(r.sumsUrl, 20000);
				if (t != null) {
					for (String line : t.split("\n")) {
						String[] f = line.trim().split("\\s+");
						if (f.length >= 2 && f[1].replace("*", "").equals(r.apkName) && f[0].length() == 64) {
							r.sha = f[0].toLowerCase(java.util.Locale.ROOT);
						}
					}
				}
			} catch (Exception ignored) {
			}
		}
		return r;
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
			final Release tag = fetchLatest(prefix);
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

	private static void show(final Activity a, final String url, String cur, final Release rel, String prefix) {
		String tag = rel == null ? null : rel.tag;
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
		if (newer && rel != null) {
			String note = rel.body == null ? "" : rel.body.trim();
			if (note.length() > 600) {
				note = note.substring(0, 600) + "...";
			}
			StringBuilder info = new StringBuilder();
			if (rel.apkName != null) {
				info.append(rel.apkName).append(" · ").append(String.format(java.util.Locale.US, "%.1f MB",
						rel.apkSize / 1048576.0)).append('\n');
				info.append(rel.sha != null ? "SHA-256: " + rel.sha.substring(0, 16) + "..." : "Không có mã SHA-256 để đối chiếu");
			}
			if (info.length() > 0) {
				android.widget.TextView t1 = text(a, info.toString(), 12, 0xFF9DB7D5, false);
				t1.setPadding(0, 0, 0, dp(a, 10));
				root.addView(t1);
			}
			if (!note.isEmpty()) {
				android.widget.TextView t2 = text(a, note, 12, 0xFF8B949C, false);
				t2.setMaxLines(8);
				t2.setPadding(0, 0, 0, dp(a, 12));
				root.addView(t2);
			}
		}
		android.widget.LinearLayout btns = new android.widget.LinearLayout(a);
		btns.setOrientation(android.widget.LinearLayout.HORIZONTAL);
		final android.app.Dialog dialog = new android.app.Dialog(a);
		android.widget.TextView later = button(a, "Để sau", false);
		later.setOnClickListener(v -> dialog.dismiss());
		android.widget.LinearLayout.LayoutParams ll = new android.widget.LinearLayout.LayoutParams(0, dp(a, 52), 1f);
		ll.setMarginEnd(dp(a, 6));
		btns.addView(later, ll);
		final boolean canInstall = newer && rel != null && rel.apkUrl != null;
		android.widget.TextView open = button(a, newer && rel != null && rel.apkUrl != null ? "Tải và cài"
				: newer ? "Mở trang tải" : "Xem trang tải", true);
		open.setOnClickListener(v -> {
			dialog.dismiss();
			if (canInstall) {
				downloadAndInstall(a, rel);
				return;
			}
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

	/** Lấy bản phát hành mới nhất; null nếu lỗi mạng hoặc dữ liệu lạ. */
	private static Release fetchLatest(String prefix) {
		try {
			boolean dev = "dev-".equals(prefix);
			String t = httpText(dev ? "https://api.github.com/repos/Kidtomboy/Che779-Android/releases?per_page=30"
					: "https://api.github.com/repos/Kidtomboy/Che779-Android/releases/latest", 600000);
			if (t == null) {
				return null;
			}
			if (!dev) {
				Release r = readRelease(new JSONObject(t));
				return r.tag == null ? null : r;
			}
			JSONArray arr = new JSONArray(t);
			int[] best = null;
			JSONObject bestObj = null;
			for (int i = 0; i < arr.length(); i++) {
				String tg = arr.getJSONObject(i).optString("tag_name", "");
				if (!tg.startsWith(prefix)) {
					continue;
				}
				int[] v = parse(tg, prefix);
				if (best == null || compare(best, v) < 0) {
					best = v;
					bestObj = arr.getJSONObject(i);
				}
			}
			return bestObj == null ? null : readRelease(bestObj);
		} catch (Exception e) {
			return null;
		}
	}

	/** Tải APK vào bộ nhớ đệm, đối chiếu SHA-256 (nếu có) rồi mở trình cài đặt. */
	private static void downloadAndInstall(final Activity a, final Release rel) {
		final android.widget.ProgressBar bar = new android.widget.ProgressBar(a, null,
				android.R.attr.progressBarStyleHorizontal);
		bar.setMax(100);
		final AlertDialog dlg = new AlertDialog.Builder(a).setTitle("Đang tải " + rel.tag).setView(bar)
				.setCancelable(false).setNegativeButton("Hủy", null).create();
		final boolean[] cancel = {false};
		dlg.show();
		dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
			cancel[0] = true;
			dlg.dismiss();
		});
		new Thread(() -> {
			String err = null;
			java.io.File out = null;
			HttpURLConnection c = null;
			try {
				java.io.File dir = new java.io.File(a.getCacheDir(), "updates");
				if (!dir.isDirectory() && !dir.mkdirs()) {
					throw new java.io.IOException("không tạo được thư mục tạm");
				}
				java.io.File[] old = dir.listFiles();
				for (int i = 0; old != null && i < old.length; i++) {
					old[i].delete();
				}
				out = new java.io.File(dir, "update.apk");
				c = (HttpURLConnection) new URL(rel.apkUrl).openConnection();
				c.setConnectTimeout(15000);
				c.setReadTimeout(20000);
				java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
				long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : rel.apkSize;
				long got = 0;
				int last = -1;
				try (java.io.InputStream in = c.getInputStream(); java.io.FileOutputStream os = new java.io.FileOutputStream(out)) {
					byte[] buf = new byte[32768];
					int n;
					while (!cancel[0] && (n = in.read(buf)) > 0) {
						os.write(buf, 0, n);
						md.update(buf, 0, n);
						got += n;
						final int pct = total > 0 ? (int) (got * 100 / total) : 0;
						if (pct != last) {
							last = pct;
							a.runOnUiThread(() -> bar.setProgress(pct));
						}
					}
				}
				if (cancel[0]) {
					out.delete();
					return;
				}
				if (rel.sha != null) {
					StringBuilder hex = new StringBuilder();
					for (byte b : md.digest()) {
						hex.append(String.format("%02x", b));
					}
					if (!hex.toString().equals(rel.sha)) {
						out.delete();
						err = "Mã SHA-256 không khớp, tệp tải về bị hỏng hoặc bị đổi. Đã huỷ cài.";
					}
				}
			} catch (Exception e) {
				err = "Không tải được: " + e.getMessage();
			} finally {
				if (c != null) {
					c.disconnect();
				}
			}
			final String fe = err;
			final java.io.File fo = out;
			a.runOnUiThread(() -> {
				dlg.dismiss();
				if (a.isFinishing()) {
					return;
				}
				if (fe != null) {
					new AlertDialog.Builder(a).setTitle("Cập nhật").setMessage(fe)
							.setPositiveButton(android.R.string.ok, null).show();
					return;
				}
				try {
					Uri u = androidx.core.content.FileProvider.getUriForFile(a, a.getPackageName() + ".updates", fo);
					Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
							.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
					a.startActivity(i);
				} catch (Exception e) {
					Toast.makeText(a, "Không mở được trình cài đặt: " + e.getMessage(), Toast.LENGTH_LONG).show();
				}
			});
		}, "che779-update-dl").start();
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
			v = i > 0 ? v.substring(0, i) : v;
			// versionName có thể là bốn phần (1.4.2.0): chỉ hiện ba phần khi phần thứ tư là 0
			String[] p = v.split("\\.");
			return p.length == 4 && "0".equals(p[3]) ? p[0] + "." + p[1] + "." + p[2] : v;
		} catch (Exception e) {
			return "0";
		}
	}
}
