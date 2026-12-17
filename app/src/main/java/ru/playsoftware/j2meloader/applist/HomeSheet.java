/*
 *  Che779 Emulator - bảng trượt từ dưới lên cho màn hình chính (menu game, tác vụ, thêm game).
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

final class HomeSheet {
	/** Cùng giá trị với c779_tokens.xml (tk_card, tk_text, tk_dim, tk_accent, tk_rose, tk_line). */
	static final int BG = 0xFF1B1F23, TEXT = 0xFFD8DDE2, DIM = 0xFF8B949C, ACCENT = 0xFF9CC5B5, DANGER = 0xFFD49A9A,
			LINE = 0xFF2D343B;

	private final Context ctx;
	private final BottomSheetDialog dialog;
	private final LinearLayout box;
	private final float d;

	HomeSheet(Context ctx, String title, String subtitle) {
		this.ctx = ctx;
		this.d = ctx.getResources().getDisplayMetrics().density;
		dialog = new BottomSheetDialog(ctx);
		box = new LinearLayout(ctx);
		box.setOrientation(LinearLayout.VERTICAL);
		int p = dp(20);
		box.setPadding(p, dp(16), p, dp(24));
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(BG);
		float r = dp(26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		box.setBackground(bg);
		if (title != null) {
			box.addView(text(title, 18, TEXT, true));
		}
		if (subtitle != null) {
			TextView s = text(subtitle, 13, DIM, false);
			s.setPadding(0, dp(2), 0, dp(8));
			box.addView(s);
		}
		dialog.setContentView(box);
	}

	int dp(int v) {
		return (int) (v * d + 0.5f);
	}

	TextView text(String t, int sp, int color, boolean bold) {
		TextView v = new TextView(ctx);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(color);
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	/** Một dòng chức năng: biểu tượng chữ + nhãn. */
	HomeSheet item(String icon, String label, int color, final Runnable action) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(dp(4), dp(13), dp(4), dp(13));
		TextView ic = text(icon, 18, color == TEXT ? ACCENT : color, false);
		ic.setGravity(Gravity.CENTER);
		row.addView(ic, new LinearLayout.LayoutParams(dp(30), LinearLayout.LayoutParams.WRAP_CONTENT));
		TextView lb = text(label, 16, color, false);
		lb.setPadding(dp(10), 0, 0, 0);
		row.addView(lb);
		row.setOnClickListener(v -> {
			dialog.dismiss();
			if (action != null) {
				action.run();
			}
		});
		box.addView(row);
		return this;
	}

	/** Dòng có nút bên phải (ví dụ Đóng tác vụ). */
	HomeSheet itemWithButton(String label, String detail, String buttonText, final Runnable onButton) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(10), 0, dp(10));
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		col.addView(text(label, 16, TEXT, false));
		col.addView(text(detail, 12, DIM, false));
		row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
		TextView btn = text(buttonText, 13, DANGER, false);
		btn.setPadding(dp(14), dp(8), dp(14), dp(8));
		GradientDrawable b = new GradientDrawable();
		b.setStroke(dp(1), DANGER);
		b.setCornerRadius(dp(10));
		b.setColor(Color.TRANSPARENT);
		btn.setBackground(b);
		btn.setOnClickListener(v -> {
			dialog.dismiss();
			if (onButton != null) {
				onButton.run();
			}
		});
		row.addView(btn);
		box.addView(row);
		return this;
	}

	HomeSheet note(String t) {
		TextView v = text(t, 13, DIM, false);
		v.setPadding(0, dp(6), 0, dp(6));
		box.addView(v);
		return this;
	}

	void show() {
		dialog.show();
	}

	void dismiss() {
		dialog.dismiss();
	}

	View view() {
		return box;
	}
}
