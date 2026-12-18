/*
 *  Che779 Android - ô màu và chữ viết tắt cho game; màu lấy từ tên nên mỗi game luôn có cùng một màu.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

public final class TileStyle {
	private static final int[] COLORS = {0xFF3F5F55, 0xFF6B5A3E, 0xFF3E4B6B, 0xFF5E3F4B,
			0xFF4B5B34, 0xFF4E4268, 0xFF3A5566, 0xFF5B4A3A};

	private TileStyle() {
	}

	private static int darker(int c) {
		int r = (int) (((c >> 16) & 0xFF) * 0.55f);
		int g = (int) (((c >> 8) & 0xFF) * 0.55f);
		int b = (int) ((c & 0xFF) * 0.55f);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	/** Ô màu bo góc, chuyển sắc chéo từ màu gốc sang bản tối hơn. */
	public static GradientDrawable tileFor(Context ctx, String title, float radiusDp) {
		int base = COLORS[((title == null ? 0 : title.hashCode()) & 0x7FFFFFFF) % COLORS.length];
		GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{base, darker(base)});
		g.setCornerRadius(ctx.getResources().getDisplayMetrics().density * radiusDp);
		return g;
	}

	/** Một đến hai chữ cái đầu của tên game, viết hoa. */
	public static String initialsOf(String title) {
		if (title == null) {
			return "?";
		}
		StringBuilder sb = new StringBuilder();
		for (String w : title.trim().split("\\s+")) {
			if (!w.isEmpty() && Character.isLetterOrDigit(w.codePointAt(0))) {
				sb.appendCodePoint(Character.toUpperCase(w.codePointAt(0)));
				if (sb.length() >= 2) {
					break;
				}
			}
		}
		return sb.length() == 0 ? "?" : sb.toString();
	}
}
