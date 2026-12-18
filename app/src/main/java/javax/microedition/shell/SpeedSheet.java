/*
 *  Che779 Android - bảng chọn tốc độ game: 7 mức, cảnh báo riêng khi game đã mở mạng.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;

import ru.playsoftware.j2meloader.R;

final class SpeedSheet {
	static final int[] LEVELS = {25, 50, 75, 100, 150, 200, 300};

	interface Apply {
		void apply(int percent);
	}

	private final Context ctx;
	private final float d;
	private int chosen;
	private final TextView[] cells = new TextView[LEVELS.length];

	SpeedSheet(Context ctx) {
		this.ctx = ctx;
		this.d = ctx.getResources().getDisplayMetrics().density;
	}

	private int dp(int v) {
		return (int) (v * d + 0.5f);
	}

	private int col(@ColorRes int id) {
		return ContextCompat.getColor(ctx, id);
	}

	private GradientDrawable shape(@ColorRes int fill, int radiusDp, @ColorRes int stroke) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(col(fill));
		g.setCornerRadius(dp(radiusDp));
		if (stroke != 0) {
			g.setStroke(dp(1), col(stroke));
		}
		return g;
	}

	private TextView text(String t, int sp, @ColorRes int color, boolean bold) {
		TextView v = new TextView(ctx);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(col(color));
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	private void paint() {
		for (int i = 0; i < cells.length; i++) {
			boolean on = LEVELS[i] == chosen;
			cells[i].setBackground(on ? shape(R.color.tk_accent_bg, 12, 0) : null);
			cells[i].setTextColor(col(on ? R.color.tk_accent : R.color.tk_dim));
		}
	}

	void show(int current, boolean online, boolean overlay, final Apply apply) {
		chosen = current;
		LinearLayout root = new LinearLayout(ctx);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(20), dp(10), dp(20), dp(22));
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(col(R.color.tk_card));
		float r = dp(26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		root.setBackground(bg);

		View handle = new View(ctx);
		handle.setBackground(shape(R.color.tk_line, 3, 0));
		LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(40), dp(5));
		hl.gravity = Gravity.CENTER_HORIZONTAL;
		hl.bottomMargin = dp(14);
		root.addView(handle, hl);

		root.addView(text("Tốc độ game", 18, R.color.tk_text, true));
		TextView desc = text("Đồng hồ ảo chỉ áp cho game này. Game mạng sẽ cảnh báo trước khi đổi.", 13, R.color.tk_dim, false);
		desc.setPadding(0, dp(4), 0, dp(12));
		root.addView(desc);

		LinearLayout grid = new LinearLayout(ctx);
		grid.setOrientation(LinearLayout.VERTICAL);
		grid.setBackground(shape(R.color.tk_card2, 16, R.color.tk_line));
		grid.setPadding(dp(4), dp(4), dp(4), dp(4));
		for (int i = 0; i < LEVELS.length; i += 4) {
			LinearLayout row = new LinearLayout(ctx);
			row.setOrientation(LinearLayout.HORIZONTAL);
			for (int j = 0; j < 4; j++) {
				LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
				if (i + j < LEVELS.length) {
					final int idx = i + j;
					TextView t = text(LEVELS[idx] + "%", 14, R.color.tk_dim, false);
					t.setGravity(Gravity.CENTER);
					t.setOnClickListener(v -> {
						chosen = LEVELS[idx];
						paint();
					});
					cells[idx] = t;
					row.addView(t, lp);
				} else {
					row.addView(new View(ctx), lp);
				}
			}
			grid.addView(row);
		}
		root.addView(grid);
		paint();

		if (online) {
			TextView warn = text("Game này đã mở mạng. Tăng tốc có thể bị server từ chối hoặc lệch giờ. "
					+ "Chỉ nên dùng ở game offline.", 13, R.color.tk_sand, false);
			warn.setBackground(shape(R.color.tk_sand_bg, 14, 0));
			warn.setPadding(dp(14), dp(12), dp(14), dp(12));
			LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
					ViewGroup.LayoutParams.WRAP_CONTENT);
			wl.topMargin = dp(12);
			root.addView(warn, wl);
		}

		LinearLayout buttons = new LinearLayout(ctx);
		buttons.setOrientation(LinearLayout.HORIZONTAL);
		buttons.setPadding(0, dp(14), 0, 0);
		final Dialog dialog = new Dialog(ctx);
		TextView close = text("Đóng", 14, R.color.tk_text, false);
		close.setGravity(Gravity.CENTER);
		close.setBackground(shape(R.color.tk_card2, 16, R.color.tk_line));
		close.setOnClickListener(v -> dialog.dismiss());
		LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(52), 1f);
		cl.setMarginEnd(dp(6));
		buttons.addView(close, cl);
		TextView ok = text("Áp dụng", 14, R.color.tk_on_accent, true);
		ok.setGravity(Gravity.CENTER);
		ok.setBackground(shape(R.color.tk_accent, 16, 0));
		ok.setOnClickListener(v -> {
			dialog.dismiss();
			apply.apply(chosen);
		});
		LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(0, dp(52), 1f);
		ol.setMarginStart(dp(6));
		buttons.addView(ok, ol);
		root.addView(buttons);

		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
		dialog.setContentView(root);
		Window w = dialog.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
			w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			w.setGravity(Gravity.BOTTOM);
			if (overlay) {
				w.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2003);
			}
		}
		DialogGate.present(dialog);
	}
}
