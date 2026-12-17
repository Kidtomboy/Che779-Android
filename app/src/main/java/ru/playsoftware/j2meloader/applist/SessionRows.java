/*
 *  Che779 Android - dựng các dòng/thẻ cho trang Thư viện, Phiên và Công cụ.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import com.che779.core.SessionState;

import javax.microedition.shell.RunningTasks;

import ru.playsoftware.j2meloader.R;

/** Chỉ dựng giao diện từ dữ liệu đã có; không giữ trạng thái và không gọi vào tiến trình game. */
final class SessionRows {
	private SessionRows() {
	}

	static int dp(Context c, int v) {
		return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
	}

	static int color(Context c, @ColorRes int id) {
		return ContextCompat.getColor(c, id);
	}

	@ColorRes
	static int stateColor(SessionState s) {
		switch (s) {
			case RUNNING:
				return R.color.tk_state_running;
			case BACKGROUND:
				return R.color.tk_state_background;
			case SLEEPING:
				return R.color.tk_state_sleeping;
			case ERROR:
				return R.color.tk_state_error;
			default:
				return R.color.tk_state_warning;
		}
	}

	static TextView text(Context c, String t, int sp, @ColorRes int color, boolean bold) {
		TextView v = new TextView(c);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(color(c, color));
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	static TextView pill(Context c, String t, @ColorRes int color) {
		TextView v = text(c, t, 11, color, false);
		v.setBackgroundResource(R.drawable.tk_pill);
		v.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
		return v;
	}

	static TextView button(Context c, String t, @DrawableRes int bg, @ColorRes int color) {
		TextView v = text(c, t, 13, color, false);
		v.setBackgroundResource(bg);
		v.setGravity(Gravity.CENTER);
		v.setMinHeight(dp(c, 44));
		v.setPadding(dp(c, 16), 0, dp(c, 16), 0);
		return v;
	}

	static String stateText(RunningTasks.Task t) {
		return t.state.label;
	}

	static String title(RunningTasks.Task t) {
		return t.name == null || t.name.isEmpty() ? "Tab " + t.id : t.name;
	}

	/** Thẻ nhỏ trên kệ "Đang chạy" của Thư viện. */
	static View shelfCard(Context c, RunningTasks.Task t, Runnable open) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackgroundResource(R.drawable.tk_card);
		card.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 150), ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMarginEnd(dp(c, 10));
		card.setLayoutParams(lp);
		TextView name = text(c, title(t), 13, R.color.tk_text, true);
		name.setSingleLine(true);
		name.setEllipsize(android.text.TextUtils.TruncateAt.END);
		card.addView(name);
		TextView st = text(c, "● " + stateText(t) + " · " + RunningTasks.formatElapsed(t.elapsedMs()), 11,
				stateColor(t.state), false);
		st.setSingleLine(true);
		st.setPadding(0, dp(c, 4), 0, 0);
		card.addView(st);
		card.setOnClickListener(v -> open.run());
		return card;
	}

	/** Một dòng ở trang Phiên: tên, trạng thái, khoá/online và hai nút Mở, Đóng. */
	static View sessionRow(Context c, RunningTasks.Task t, Runnable open, Runnable close) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackgroundResource(R.drawable.tk_card);
		card.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.bottomMargin = dp(c, 10);
		card.setLayoutParams(lp);

		TextView name = text(c, title(t), 15, R.color.tk_text, true);
		card.addView(name);
		TextView st = text(c, "● " + stateText(t) + " · đã chạy " + RunningTasks.formatElapsed(t.elapsedMs()), 12,
				stateColor(t.state), false);
		st.setPadding(0, dp(c, 3), 0, dp(c, 8));
		card.addView(st);

		LinearLayout tags = new LinearLayout(c);
		tags.setOrientation(LinearLayout.HORIZONTAL);
		if (t.locked) {
			tags.addView(tagWithGap(c, pill(c, "Đã khoá", R.color.tk_sand)));
		}
		tags.addView(tagWithGap(c, pill(c, t.online ? "Online" : "Offline", t.online ? R.color.tk_sky : R.color.tk_dim)));
		card.addView(tags);

		LinearLayout actions = new LinearLayout(c);
		actions.setOrientation(LinearLayout.HORIZONTAL);
		actions.setPadding(0, dp(c, 12), 0, 0);
		TextView openBtn = button(c, "Mở", R.drawable.tk_btn_accent, R.color.tk_on_accent);
		openBtn.setOnClickListener(v -> open.run());
		actions.addView(openBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
		TextView closeBtn = button(c, t.locked ? "Khoá" : "Đóng", t.locked ? R.drawable.tk_btn : R.drawable.tk_btn_danger,
				t.locked ? R.color.tk_dim : R.color.tk_rose);
		LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
		cl.setMarginStart(dp(c, 10));
		closeBtn.setOnClickListener(v -> close.run());
		actions.addView(closeBtn, cl);
		card.addView(actions);
		return card;
	}

	private static View tagWithGap(Context c, View v) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMarginEnd(dp(c, 8));
		v.setLayoutParams(lp);
		return v;
	}

	/** Một dòng ở trang Công cụ. */
	static View toolRow(Context c, String icon, String title, String sub, Runnable action) {
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setBackgroundResource(R.drawable.tk_card);
		row.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.bottomMargin = dp(c, 10);
		row.setLayoutParams(lp);
		TextView ic = text(c, icon, 20, R.color.tk_accent, false);
		ic.setGravity(Gravity.CENTER);
		row.addView(ic, new LinearLayout.LayoutParams(dp(c, 36), ViewGroup.LayoutParams.WRAP_CONTENT));
		LinearLayout col = new LinearLayout(c);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(c, 8), 0, 0, 0);
		col.addView(text(c, title, 15, R.color.tk_text, false));
		TextView s = text(c, sub, 12, R.color.tk_dim, false);
		s.setPadding(0, dp(c, 2), 0, 0);
		col.addView(s);
		row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		row.setOnClickListener(v -> action.run());
		return row;
	}
}
