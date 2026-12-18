/*
 *  Che779 Android - thanh trên trong game: nút về menu, tên game, chấm báo tab đang mở và thời gian chạy,
 *  nút danh sách phiên và nút bảng nhanh. Từ hai tab trở lên (chế độ danh sách) có thêm dải chip tab.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.core.widget.ImageViewCompat;

import java.util.List;

import ru.playsoftware.j2meloader.R;

final class TabBar extends LinearLayout {
	interface Listener {
		void onSelect(Session s);

		void onRename(Session s);

		void onTasks();

		void onMenu();

		void onAdd();
	}

	private static final int HEADER_DP = 48;
	private static final int CHIPS_DP = 44;

	private final Listener listener;
	private final float density;
	private final TextView title;
	private final LinearLayout dots;
	private final TextView elapsed;
	private final LinearLayout chips;
	private final HorizontalScrollView chipScroll;
	private final int cCard, cAccent, cAccentBg, cDim, cText, cLine, cButton;
	private boolean grid;

	TabBar(Context context, Listener listener) {
		super(context);
		this.listener = listener;
		density = context.getResources().getDisplayMetrics().density;
		android.content.res.Resources res = context.getResources();
		cCard = res.getColor(R.color.tk_card);
		cAccent = res.getColor(R.color.tk_accent);
		cAccentBg = res.getColor(R.color.tk_accent_bg);
		cDim = res.getColor(R.color.tk_dim);
		cText = res.getColor(R.color.tk_text);
		cLine = res.getColor(R.color.tk_line);
		cButton = res.getColor(R.color.tk_card2);
		setOrientation(VERTICAL);
		setBackgroundColor(cCard);

		LinearLayout header = new LinearLayout(context);
		header.setOrientation(HORIZONTAL);
		header.setGravity(Gravity.CENTER_VERTICAL);
		header.setPadding(dp(8), 0, dp(8), 0);
		header.addView(iconButton(context, R.drawable.tki_home, "Về menu, game vẫn chạy",
				v -> RunningTasks.goHome(getContext())));

		LinearLayout col = new LinearLayout(context);
		col.setOrientation(VERTICAL);
		col.setPadding(dp(10), 0, dp(6), 0);
		title = new TextView(context);
		title.setTextColor(cText);
		title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
		title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
		title.setSingleLine(true);
		title.setEllipsize(android.text.TextUtils.TruncateAt.END);
		col.addView(title);
		LinearLayout sub = new LinearLayout(context);
		sub.setOrientation(HORIZONTAL);
		sub.setGravity(Gravity.CENTER_VERTICAL);
		dots = new LinearLayout(context);
		dots.setOrientation(HORIZONTAL);
		dots.setGravity(Gravity.CENTER_VERTICAL);
		sub.addView(dots);
		elapsed = new TextView(context);
		elapsed.setTextColor(cDim);
		elapsed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
		elapsed.setPadding(dp(8), 0, 0, 0);
		sub.addView(elapsed);
		col.addView(sub);
		header.addView(col, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

		header.addView(iconButton(context, R.drawable.tki_layers, "Danh sách phiên", v -> listener.onTasks()));
		View more = iconButton(context, R.drawable.tki_more, "Bảng nhanh", v -> listener.onMenu());
		((LayoutParams) more.getLayoutParams()).setMarginStart(dp(8));
		header.addView(more);
		addView(header, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HEADER_DP)));

		chipScroll = new HorizontalScrollView(context);
		chipScroll.setHorizontalScrollBarEnabled(false);
		chips = new LinearLayout(context);
		chips.setOrientation(HORIZONTAL);
		chips.setGravity(Gravity.CENTER_VERTICAL);
		chips.setPadding(dp(8), 0, dp(8), 0);
		chipScroll.addView(chips, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(CHIPS_DP)));
		addView(chipScroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(CHIPS_DP)));
		chipScroll.setVisibility(GONE);
	}

	private int dp(int v) {
		return (int) (v * density + 0.5f);
	}

	private View iconButton(Context c, @DrawableRes int icon, String desc, OnClickListener l) {
		ImageView b = new ImageView(c);
		b.setImageResource(icon);
		ImageViewCompat.setImageTintList(b, ColorStateList.valueOf(cText));
		b.setPadding(dp(9), dp(9), dp(9), dp(9));
		b.setBackground(rounded(cButton, 12));
		b.setContentDescription(desc);
		b.setOnClickListener(l);
		b.setLayoutParams(new LayoutParams(dp(36), dp(36)));
		return b;
	}

	private GradientDrawable rounded(int color, int radiusDp) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(dp(radiusDp));
		return g;
	}

	/** Chiều cao thật của thanh ở trạng thái hiện tại, để lớp phủ phía dưới tính đúng vị trí. */
	int heightPx() {
		return dp(HEADER_DP) + (chipScroll.getVisibility() == VISIBLE ? dp(CHIPS_DP) : 0);
	}

	void setGrid(boolean grid) {
		this.grid = grid;
	}

	void update(List<Session> order, Session active) {
		int n = order.size();
		title.setText(grid ? n + " tab · lưới" : active == null ? "" : TaskCore.displayName(active));
		elapsed.setText(!grid && active != null
				? RunningTasks.formatElapsed(Math.max(0, android.os.SystemClock.elapsedRealtime() - active.startedAt)) : "");

		dots.removeAllViews();
		for (int i = 0; i < Math.min(n, 8); i++) {
			boolean on = order.get(i) == active;
			View d = new View(getContext());
			d.setBackground(rounded(on ? cAccent : cLine, 4));
			LayoutParams lp = new LayoutParams(dp(on ? 18 : 6), dp(6));
			lp.setMarginEnd(dp(4));
			dots.addView(d, lp);
		}

		chips.removeAllViews();
		boolean showChips = !grid && n > 1;
		chipScroll.setVisibility(showChips ? VISIBLE : GONE);
		if (!showChips) {
			return;
		}
		int activeIndex = -1;
		for (int i = 0; i < n; i++) {
			final Session s = order.get(i);
			boolean on = s == active;
			if (on) {
				activeIndex = i;
			}
			TextView t = new TextView(getContext());
			String name = TaskCore.displayName(s);
			String caption = s.slot + (name.isEmpty() ? "" : " " + name);
			t.setText(s.isLocked() ? caption + " ·" : caption);
			t.setSingleLine(true);
			t.setEllipsize(android.text.TextUtils.TruncateAt.END);
			t.setGravity(Gravity.CENTER);
			t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
			t.setTextColor(on ? cAccent : cDim);
			t.setPadding(dp(14), 0, dp(14), 0);
			GradientDrawable bg = rounded(on ? cAccentBg : cButton, 18);
			if (s.sync && s.syncGroup > 0 && s.syncGroup < Session.GROUP_COLORS.length) {
				bg.setStroke(dp(2), Session.GROUP_COLORS[s.syncGroup]);
			}
			t.setBackground(bg);
			t.setOnClickListener((View v) -> listener.onSelect(s));
			t.setOnLongClickListener(v -> {
				listener.onRename(s);
				return true;
			});
			LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
			lp.setMarginEnd(dp(8));
			t.setMaxWidth(dp(160));
			chips.addView(t, lp);
		}
		TextView add = new TextView(getContext());
		add.setText("+");
		add.setGravity(Gravity.CENTER);
		add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
		add.setTextColor(cDim);
		add.setBackground(rounded(cButton, 18));
		add.setContentDescription("Tab mới");
		add.setOnClickListener(v -> listener.onAdd());
		chips.addView(add, new LayoutParams(dp(40), dp(36)));
		final int idx = activeIndex;
		if (idx >= 0) {
			chipScroll.post(() -> chipScroll.smoothScrollTo(Math.max(0, idx * dp(96) - dp(96)), 0));
		}
	}
}
