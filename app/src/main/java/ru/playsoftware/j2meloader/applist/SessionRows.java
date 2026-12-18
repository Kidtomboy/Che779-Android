/*
 *  Che779 Android - dựng các thẻ dùng chung cho Thư viện, Phiên, Công cụ và Khác.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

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

	static ImageView icon(Context c, @DrawableRes int res, @ColorRes int tint, int sizeDp) {
		ImageView v = new ImageView(c);
		v.setImageResource(res);
		ImageViewCompat.setImageTintList(v, android.content.res.ColorStateList.valueOf(color(c, tint)));
		v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
		return v;
	}

	static LinearLayout.LayoutParams margins(Context c, int start, int top, int end, int bottom) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMargins(dp(c, start), dp(c, top), dp(c, end), dp(c, bottom));
		return lp;
	}

	/** Viên thuốc nhỏ: chấm màu và chữ. */
	static TextView pill(Context c, String t, @ColorRes int color) {
		TextView v = text(c, t, 11, color, false);
		v.setBackgroundResource(R.drawable.tk_pill);
		v.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
		return v;
	}

	/** Nút gồm biểu tượng và chữ; chữ để trống thì chỉ còn biểu tượng. */
	static LinearLayout button(Context c, @DrawableRes int iconRes, String label, @DrawableRes int bg,
							   @ColorRes int color) {
		LinearLayout b = new LinearLayout(c);
		b.setOrientation(LinearLayout.HORIZONTAL);
		b.setGravity(Gravity.CENTER);
		b.setBackgroundResource(bg);
		b.setMinimumHeight(dp(c, 48));
		b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
		if (iconRes != 0) {
			b.addView(icon(c, iconRes, color, 18));
		}
		if (label != null && !label.isEmpty()) {
			TextView t = text(c, label, 14, color, false);
			t.setPadding(iconRes != 0 ? dp(c, 8) : 0, 0, 0, 0);
			b.addView(t);
		}
		return b;
	}

	static String stateText(RunningTasks.Task t) {
		switch (t.state) {
			case RUNNING:
				return "Đang chạy";
			case BACKGROUND:
				return "Đang chạy nền";
			case TREO:
				return "Treo · tiết kiệm pin";
			case SLEEPING:
				return "Đang ngủ (tạm dừng giờ game)";
			default:
				return t.state.label;
		}
	}

	static String title(RunningTasks.Task t) {
		return t.name == null || t.name.isEmpty() ? "Tab " + t.id : t.name;
	}

	private static TextView initialsTile(Context c, String name, int wDp, int hDp, int radiusDp, int sp) {
		TextView v = new TextView(c);
		v.setText(TileStyle.initialsOf(name));
		v.setTextSize(sp);
		v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		v.setTextColor(0xFFE6EAEC);
		v.setGravity(Gravity.CENTER);
		v.setBackground(TileStyle.tileFor(c, name, radiusDp));
		v.setLayoutParams(new LinearLayout.LayoutParams(wDp == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(c, wDp),
				dp(c, hDp)));
		return v;
	}

	/** Thẻ nhỏ trên kệ "Đang chạy" của Thư viện: ô màu phía trên, tên và trạng thái phía dưới. */
	static View shelfCard(Context c, RunningTasks.Task t, Runnable open) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackgroundResource(R.drawable.tk_card);
		card.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 8));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 152), ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMarginEnd(dp(c, 10));
		card.setLayoutParams(lp);
		card.addView(initialsTile(c, title(t), 0, 84, 12, 24));
		TextView name = text(c, title(t), 13, R.color.tk_text, true);
		name.setSingleLine(true);
		name.setEllipsize(android.text.TextUtils.TruncateAt.END);
		name.setPadding(dp(c, 6), dp(c, 8), dp(c, 6), 0);
		card.addView(name);
		String shortState = t.state == SessionState.SLEEPING ? "Ngủ" : t.state == SessionState.BACKGROUND ? "Nền"
				: t.state.label;
		TextView st = text(c, "● " + shortState + " · " + RunningTasks.formatElapsed(t.elapsedMs()), 11,
				stateColor(t.state), false);
		st.setSingleLine(true);
		st.setPadding(dp(c, 6), dp(c, 3), dp(c, 6), 0);
		card.addView(st);
		card.setOnClickListener(v -> open.run());
		return card;
	}

	/** Bộ xử lý cho một thẻ phiên ở trang Phiên. */
	interface SessionActions {
		void open();

		void pauseOrResume();

		void close();

		void toggleLock();
	}

	/** Một thẻ ở trang Phiên: tên, tab, trạng thái, nhãn Online và ba nút Mở, Tạm dừng, Đóng. */
	static View sessionRow(Context c, RunningTasks.Task t, int tabNo, SessionActions act) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackgroundResource(R.drawable.tk_card);
		card.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
		card.setLayoutParams(margins(c, 0, 0, 0, 10));

		LinearLayout top = new LinearLayout(c);
		top.setOrientation(LinearLayout.HORIZONTAL);
		LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(c, 76), dp(c, 64));
		TextView thumb = initialsTile(c, title(t), 76, 64, 12, 20);
		thumb.setLayoutParams(tl);
		top.addView(thumb);

		LinearLayout col = new LinearLayout(c);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(c, 12), 0, 0, 0);
		LinearLayout nameRow = new LinearLayout(c);
		nameRow.setOrientation(LinearLayout.HORIZONTAL);
		nameRow.setGravity(Gravity.CENTER_VERTICAL);
		TextView name = text(c, title(t), 16, R.color.tk_text, true);
		name.setSingleLine(true);
		name.setEllipsize(android.text.TextUtils.TruncateAt.END);
		nameRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		ImageView lock = icon(c, R.drawable.tki_lock, t.locked ? R.color.tk_accent : R.color.tk_dim, 20);
		lock.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
		lock.setAlpha(t.locked ? 1f : 0.55f);
		lock.setContentDescription(t.locked ? "Mở khoá tab" : "Khoá tab");
		lock.setOnClickListener(v -> act.toggleLock());
		nameRow.addView(lock);
		col.addView(nameRow);
		TextView sub = text(c, "Tab " + tabNo + " · " + RunningTasks.formatElapsed(t.elapsedMs()), 12, R.color.tk_dim, false);
		sub.setPadding(0, dp(c, 2), 0, dp(c, 6));
		col.addView(sub);

		LinearLayout tags = new LinearLayout(c);
		tags.setOrientation(LinearLayout.HORIZONTAL);
		TextView st = pill(c, "●  " + stateText(t), stateColor(t.state));
		tags.addView(st);
		if (t.online) {
			TextView on = pill(c, "Online", R.color.tk_sky);
			LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
					ViewGroup.LayoutParams.WRAP_CONTENT);
			ol.setMarginStart(dp(c, 6));
			tags.addView(on, ol);
		}
		col.addView(tags);
		top.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		card.addView(top);

		LinearLayout actions = new LinearLayout(c);
		actions.setOrientation(LinearLayout.HORIZONTAL);
		actions.setPadding(0, dp(c, 12), 0, 0);
		LinearLayout openBtn = button(c, R.drawable.tki_play, "Mở", R.drawable.tk_btn_accent, R.color.tk_on_accent);
		openBtn.setOnClickListener(v -> act.open());
		actions.addView(openBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));

		boolean asleep = t.state == SessionState.SLEEPING;
		boolean canPause = !t.online && (t.state == SessionState.RUNNING || t.state == SessionState.BACKGROUND);
		if (asleep || canPause) {
			LinearLayout pauseBtn = button(c, asleep ? R.drawable.tki_play : R.drawable.tki_pause,
					asleep ? "Tiếp tục" : "Tạm dừng", R.drawable.tk_btn, R.color.tk_text);
			pauseBtn.setOnClickListener(v -> act.pauseOrResume());
			LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f);
			pl.setMarginStart(dp(c, 8));
			actions.addView(pauseBtn, pl);
		}
		LinearLayout closeBtn = button(c, R.drawable.tki_close, "",
				t.locked ? R.drawable.tk_btn : R.drawable.tk_btn_danger, t.locked ? R.color.tk_dim : R.color.tk_rose);
		closeBtn.setContentDescription("Đóng tab");
		closeBtn.setOnClickListener(v -> act.close());
		LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(c, 52), ViewGroup.LayoutParams.WRAP_CONTENT);
		cl.setMarginStart(dp(c, 8));
		actions.addView(closeBtn, cl);
		card.addView(actions);
		return card;
	}

	/** Nhãn nhóm viết hoa nhỏ ở đầu một cụm thẻ. */
	static TextView sectionLabel(Context c, String t) {
		TextView v = text(c, t, 11, R.color.tk_dim, true);
		v.setLetterSpacing(0.08f);
		v.setPadding(dp(c, 6), dp(c, 14), 0, dp(c, 8));
		return v;
	}

	/** Thẻ vuông ở trang Công cụ: biểu tượng, tên, mô tả, nhãn điều kiện. */
	static View toolCard(Context c, @DrawableRes int iconRes, String title, String desc, String tag,
						 @ColorRes int tagColor, Runnable action) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackgroundResource(R.drawable.tk_card);
		card.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
		card.addView(icon(c, iconRes, R.color.tk_accent, 24));
		TextView t = text(c, title, 16, R.color.tk_text, true);
		t.setPadding(0, dp(c, 12), 0, dp(c, 4));
		card.addView(t);
		card.addView(text(c, desc, 12, R.color.tk_dim, false));
		if (tag != null) {
			TextView p = pill(c, tag, tagColor);
			LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
					ViewGroup.LayoutParams.WRAP_CONTENT);
			pl.topMargin = dp(c, 10);
			card.addView(p, pl);
		}
		card.setOnClickListener(v -> action.run());
		return card;
	}

	/** Hai thẻ cạnh nhau, cao bằng nhau. */
	static View pair(Context c, View left, View right) {
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setLayoutParams(margins(c, 0, 0, 0, 10));
		LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
		a.setMarginEnd(dp(c, 5));
		LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
		b.setMarginStart(dp(c, 5));
		row.addView(left, a);
		if (right != null) {
			row.addView(right, b);
		} else {
			row.addView(new FrameLayout(c), b);
		}
		return row;
	}

	/** Thẻ chứa nhiều hàng, các hàng ngăn nhau bằng đường kẻ mảnh. */
	static LinearLayout group(Context c) {
		LinearLayout g = new LinearLayout(c);
		g.setOrientation(LinearLayout.VERTICAL);
		g.setBackgroundResource(R.drawable.tk_card);
		g.setPadding(dp(c, 14), dp(c, 4), dp(c, 14), dp(c, 4));
		g.setLayoutParams(margins(c, 0, 0, 0, 6));
		return g;
	}

	private static void divider(Context c, LinearLayout g) {
		if (g.getChildCount() > 0) {
			View d = new View(c);
			d.setBackgroundColor(color(c, R.color.tk_line));
			g.addView(d, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
		}
	}

	/** Một hàng cài đặt: biểu tượng, tên, mô tả một dòng, giá trị hiện tại ở bên phải. */
	static void settingRow(Context c, LinearLayout g, @DrawableRes int iconRes, String title, String sub,
						   String value, Runnable action) {
		divider(c, g);
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setMinimumHeight(dp(c, 60));
		row.addView(icon(c, iconRes, R.color.tk_dim, 22));
		LinearLayout col = new LinearLayout(c);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(c, 14), dp(c, 8), dp(c, 8), dp(c, 8));
		col.addView(text(c, title, 16, R.color.tk_text, false));
		if (sub != null) {
			col.addView(text(c, sub, 12, R.color.tk_dim, false));
		}
		row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		if (value != null) {
			row.addView(text(c, value, 13, R.color.tk_accent, false));
		}
		if (action != null) {
			row.setOnClickListener(v -> action.run());
		}
		g.addView(row);
	}

	/** Hàng cài đặt có công tắc. */
	static android.widget.Switch switchRow(Context c, LinearLayout g, @DrawableRes int iconRes, String title,
										   String sub, boolean on, android.widget.CompoundButton.OnCheckedChangeListener l) {
		divider(c, g);
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setMinimumHeight(dp(c, 60));
		row.addView(icon(c, iconRes, R.color.tk_dim, 22));
		LinearLayout col = new LinearLayout(c);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(c, 14), dp(c, 8), dp(c, 8), dp(c, 8));
		col.addView(text(c, title, 16, R.color.tk_text, false));
		if (sub != null) {
			col.addView(text(c, sub, 12, R.color.tk_dim, false));
		}
		row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		android.widget.Switch sw = new android.widget.Switch(c);
		sw.setChecked(on);
		sw.setOnCheckedChangeListener(l);
		row.addView(sw);
		row.setOnClickListener(v -> sw.toggle());
		g.addView(row);
		return sw;
	}
}
