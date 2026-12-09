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

	private static void show(final Activity a, final String url, String cur, String tag, String prefix) {
		String status;
		if (tag == null) {
			status = "Không kiểm tra được (không có mạng hoặc GitHub không phản hồi). Bạn vẫn có thể mở trang tải để tự xem.";
		} else {
			int c = compare(parse(cur, ""), parse(tag, prefix));
			String latest = versionText(parse(tag, prefix));
			if (c < 0) {
				status = "Có bản mới: " + latest + ". Tải về và cài đè lên bản cũ (dữ liệu được giữ nguyên).";
			} else if (c == 0) {
				status = "Bạn đang dùng bản mới nhất (" + latest + ").";
			} else {
				status = "Bản đang dùng (" + cur + ") mới hơn bản đã phát hành (" + latest + "). Không nên cài bản cũ hơn.";
			}
		}
		new AlertDialog.Builder(a)
				.setTitle("Cập nhật")
				.setMessage("Bản đang dùng: " + cur + "\n\n" + status)
				.setPositiveButton("Mở trang tải", (d, w) -> {
					try {
						a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
					} catch (Exception e) {
						Toast.makeText(a, "Không mở được trình duyệt, hãy sao chép đường dẫn", Toast.LENGTH_LONG).show();
					}
				})
				.setNeutralButton("Sao chép đường dẫn", (d, w) -> {
					ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
					if (cm != null) {
						cm.setPrimaryClip(ClipData.newPlainText("Che779", url));
						Toast.makeText(a, "Đã sao chép", Toast.LENGTH_SHORT).show();
					}
				})
				.setNegativeButton("Đóng", null)
				.show();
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
