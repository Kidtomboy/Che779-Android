/*
 *  Che779 Android - thanh công cụ nổi trong game: Macro, Bộ nhớ, Tốc độ luôn nằm sẵn, kéo đi nơi khác được.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import ru.playsoftware.j2meloader.R;

/** Thanh nhỏ nằm trên màn hình game. Đóng macro hay bộ nhớ không làm nó biến mất, bấm lại là mở lại. */
final class ToolDock extends LinearLayout {
	static final String PREF_ON = "pref_tool_dock";
	private static final String K_X = "dock_x", K_Y = "dock_y", K_OPEN = "dock_open";

	interface Host {
		void macro();

		void memory();

		void speed();
	}

	private final SharedPreferences sp;
	private final LinearLayout tools;
	private final ImageView handle;
	private boolean open;

	@SuppressLint("ClickableViewAccessibility")
	ToolDock(Context c, SharedPreferences sp, final Host host) {
		super(c);
		this.sp = sp;
		setOrientation(VERTICAL);
		setGravity(Gravity.CENTER_HORIZONTAL);
		int pad = dp(4);
		setPadding(pad, pad, pad, pad);
		GradientDrawable bg = new GradientDrawable();
		bg.setCornerRadius(dp(20));
		bg.setColor(ContextCompat.getColor(c, R.color.tk_card) & 0x00FFFFFF | 0xE6000000);
		bg.setStroke(dp(1), ContextCompat.getColor(c, R.color.tk_line));
		setBackground(bg);
		setElevation(dp(6));

		handle = icon(R.drawable.tki_layers, R.color.tk_accent);
		addView(handle, new LayoutParams(dp(36), dp(36)));
		tools = new LinearLayout(c);
		tools.setOrientation(VERTICAL);
		tools.addView(tool(R.drawable.tki_record, R.color.tk_rose, host::macro));
		tools.addView(tool(R.drawable.tki_chip, R.color.tk_sky, host::memory));
		tools.addView(tool(R.drawable.tki_speed, R.color.tk_sand, host::speed));
		addView(tools, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		open = sp.getBoolean(K_OPEN, true);
		tools.setVisibility(open ? VISIBLE : GONE);

		final float[] st = new float[4];
		final boolean[] moved = new boolean[1];
		handle.setOnTouchListener((v, e) -> {
			FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
			switch (e.getActionMasked()) {
				case MotionEvent.ACTION_DOWN:
					st[0] = e.getRawX();
					st[1] = e.getRawY();
					st[2] = lp.leftMargin;
					st[3] = lp.topMargin;
					moved[0] = false;
					return true;
				case MotionEvent.ACTION_MOVE:
					float dx = e.getRawX() - st[0];
					float dy = e.getRawY() - st[1];
					if (Math.abs(dx) + Math.abs(dy) > dp(6)) {
						moved[0] = true;
					}
					if (moved[0]) {
						ViewGroup p = (ViewGroup) getParent();
						lp.gravity = Gravity.TOP | Gravity.START;
						lp.leftMargin = clamp((int) (st[2] + dx), 0, Math.max(0, p.getWidth() - getWidth()));
						lp.topMargin = clamp((int) (st[3] + dy), 0, Math.max(0, p.getHeight() - getHeight()));
						setLayoutParams(lp);
					}
					return true;
				case MotionEvent.ACTION_UP:
					if (moved[0]) {
						ToolDock.this.sp.edit().putInt(K_X, lp.leftMargin).putInt(K_Y, lp.topMargin).apply();
					} else {
						open = !open;
						tools.setVisibility(open ? VISIBLE : GONE);
						ToolDock.this.sp.edit().putBoolean(K_OPEN, open).apply();
					}
					return true;
				default:
					return true;
			}
		});
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private int dp(int v) {
		return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
	}

	private ImageView icon(@DrawableRes int res, int colorRes) {
		ImageView i = new ImageView(getContext());
		i.setImageResource(res);
		i.setColorFilter(ContextCompat.getColor(getContext(), colorRes));
		i.setPadding(dp(8), dp(8), dp(8), dp(8));
		return i;
	}

	private ImageView tool(@DrawableRes int res, int colorRes, final Runnable r) {
		ImageView i = icon(res, colorRes);
		i.setOnClickListener(v -> r.run());
		i.setLayoutParams(new LayoutParams(dp(36), dp(36)));
		return i;
	}

	/** Đặt thanh vào vùng game, đúng vị trí đã nhớ (mặc định mép phải, hơi thấp hơn giữa). */
	void attachTo(ViewGroup root) {
		if (getParent() != null) {
			return;
		}
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		if (sp.contains(K_X)) {
			lp.gravity = Gravity.TOP | Gravity.START;
			lp.leftMargin = sp.getInt(K_X, 0);
			lp.topMargin = sp.getInt(K_Y, 0);
		} else {
			lp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
			lp.rightMargin = dp(6);
		}
		root.addView(this, lp);
	}

	void detach() {
		if (getParent() instanceof ViewGroup) {
			((ViewGroup) getParent()).removeView(this);
		}
	}
}
