/*
 *  Che779 Emulator - bảng trượt từ dưới lên cho màn hình chính (menu game, bản chụp, thêm game).
 *  Licensed under the Apache License 2.0 (same as J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

import ru.playsoftware.j2meloader.R;

final class HomeSheet {
	private final Context ctx;
	private final BottomSheetDialog dialog;
	private final LinearLayout box;
	private final List<View> tiles = new ArrayList<>();
	private LinearLayout tileHost;

	HomeSheet(Context ctx, String title, String subtitle) {
		this.ctx = ctx;
		dialog = new BottomSheetDialog(ctx);
		box = new LinearLayout(ctx);
		box.setOrientation(LinearLayout.VERTICAL);
		int p = dp(20);
		box.setPadding(p, dp(10), p, dp(24));
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(SessionRows.color(ctx, R.color.tk_card));
		float r = dp(26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		box.setBackground(bg);
		View handle = new View(ctx);
		GradientDrawable hb = new GradientDrawable();
		hb.setColor(SessionRows.color(ctx, R.color.tk_line));
		hb.setCornerRadius(dp(3));
		handle.setBackground(hb);
		LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(40), dp(5));
		hl.gravity = Gravity.CENTER_HORIZONTAL;
		hl.bottomMargin = dp(12);
		box.addView(handle, hl);
		if (title != null) {
			box.addView(SessionRows.text(ctx, title, 18, R.color.tk_text, true));
		}
		if (subtitle != null) {
			TextView s = SessionRows.text(ctx, subtitle, 13, R.color.tk_dim, false);
			s.setPadding(0, dp(2), 0, dp(8));
			box.addView(s);
		}
		dialog.setContentView(box);
	}

	int dp(int v) {
		return SessionRows.dp(ctx, v);
	}

	/** Đầu bảng của một game: ô màu viết tắt, tên và một dòng mô tả. */
	HomeSheet gameHeader(String title, String subtitle) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		TextView tile = new TextView(ctx);
		tile.setText(TileStyle.initialsOf(title));
		tile.setTextSize(20);
		tile.setTypeface(tile.getTypeface(), android.graphics.Typeface.BOLD);
		tile.setTextColor(0xFFE6EAEC);
		tile.setGravity(Gravity.CENTER);
		tile.setBackground(TileStyle.tileFor(ctx, title, 16));
		row.addView(tile, new LinearLayout.LayoutParams(dp(56), dp(56)));
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(14), 0, 0, 0);
		col.addView(SessionRows.text(ctx, title, 18, R.color.tk_text, true));
		if (subtitle != null) {
			col.addView(SessionRows.text(ctx, subtitle, 13, R.color.tk_dim, false));
		}
		row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.bottomMargin = dp(14);
		box.addView(row, lp);
		return this;
	}

	/** Một ô thao tác trong lưới 4 cột. Ô nổi bật có viền màu chủ đạo. */
	HomeSheet tile(@DrawableRes int icon, String label, boolean highlight, boolean danger, final Runnable action) {
		LinearLayout t = new LinearLayout(ctx);
		t.setOrientation(LinearLayout.VERTICAL);
		t.setGravity(Gravity.CENTER);
		t.setBackgroundResource(highlight ? R.drawable.tk_card_on : R.drawable.tk_tile);
		t.setPadding(dp(4), dp(12), dp(4), dp(10));
		@ColorRes int col = danger ? R.color.tk_rose : highlight ? R.color.tk_accent : R.color.tk_text;
		t.addView(SessionRows.icon(ctx, icon, col, 24));
		TextView l = SessionRows.text(ctx, label, 12, col, false);
		// Bảo đảm ô thao tác có tên truy cập ổn định cho TalkBack.
		t.setContentDescription(label);
		t.setFocusable(true);
		l.setGravity(Gravity.CENTER);
		l.setPadding(0, dp(6), 0, 0);
		l.setSingleLine(true);
		t.addView(l);
		t.setOnClickListener(v -> {
			dialog.dismiss();
			if (action != null) {
				action.run();
			}
		});
		tiles.add(t);
		return this;
	}

	private void flushTiles() {
		if (tiles.isEmpty()) {
			return;
		}
		if (tileHost == null) {
			tileHost = new LinearLayout(ctx);
			tileHost.setOrientation(LinearLayout.VERTICAL);
			box.addView(tileHost);
		}
		tileHost.removeAllViews();
		for (int i = 0; i < tiles.size(); i += 4) {
			LinearLayout row = new LinearLayout(ctx);
			row.setOrientation(LinearLayout.HORIZONTAL);
			for (int j = 0; j < 4; j++) {
				LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(78), 1f);
				lp.setMargins(dp(4), dp(4), dp(4), dp(4));
				if (i + j < tiles.size()) {
					row.addView(tiles.get(i + j), lp);
				} else {
					row.addView(new View(ctx), lp);
				}
			}
			tileHost.addView(row);
		}
	}

	/** Một dòng chức năng: biểu tượng và nhãn. */
	HomeSheet item(@DrawableRes int icon, String label, @ColorRes int color, final Runnable action) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(dp(4), dp(13), dp(4), dp(13));
		row.addView(SessionRows.icon(ctx, icon, color, 22));
		TextView lb = SessionRows.text(ctx, label, 16, color, false);
		lb.setPadding(dp(14), 0, 0, 0);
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

	/** Dòng có nút bên phải (ví dụ Khôi phục). */
	HomeSheet itemWithButton(String label, String detail, String buttonText, final Runnable onButton) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(10), 0, dp(10));
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		col.addView(SessionRows.text(ctx, label, 16, R.color.tk_text, false));
		col.addView(SessionRows.text(ctx, detail, 12, R.color.tk_dim, false));
		row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		TextView btn = SessionRows.text(ctx, buttonText, 13, R.color.tk_accent, false);
		btn.setPadding(dp(14), dp(8), dp(14), dp(8));
		btn.setBackgroundResource(R.drawable.tk_btn);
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
		TextView v = SessionRows.text(ctx, t, 13, R.color.tk_dim, false);
		v.setPadding(0, dp(6), 0, dp(6));
		box.addView(v);
		return this;
	}

	void show() {
		flushTiles();
		dialog.show();
	}

	void dismiss() {
		dialog.dismiss();
	}

	View view() {
		return box;
	}
}
