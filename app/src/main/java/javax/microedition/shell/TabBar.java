/*
 *  Che779 Emulator - thanh tab (chỉ gồm các tab đánh số; các biểu tượng chức năng nằm ở thanh dưới BottomBar).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Thanh trên: chỉ có số tab [1][2][3]. Chạm để chọn, nhấn giữ để đổi tên. */
final class TabBar extends LinearLayout {
	interface Listener {
		void onSelect(Session s);

		void onRename(Session s);

		void onTasks();
	}


	private final LinearLayout tabs;
	private final HorizontalScrollView scroll;
	private final Listener listener;
	private final float density;
	private final TextView chip;
	private final int cBg, cSelected, cAccent, cDim, cButton, rail;

	TabBar(Context context, Listener listener) {
		super(context);
		this.listener = listener;
		density = context.getResources().getDisplayMetrics().density;
		android.content.res.Resources res = context.getResources();
		cBg = res.getColor(ru.playsoftware.j2meloader.R.color.tk_card);
		cSelected = res.getColor(ru.playsoftware.j2meloader.R.color.tk_accent_bg);
		cAccent = res.getColor(ru.playsoftware.j2meloader.R.color.tk_accent);
		cDim = res.getColor(ru.playsoftware.j2meloader.R.color.tk_dim);
		cButton = res.getColor(ru.playsoftware.j2meloader.R.color.tk_card2);
		rail = res.getDimensionPixelSize(ru.playsoftware.j2meloader.R.dimen.tk_game_rail);
		setOrientation(HORIZONTAL);
		setBackgroundColor(cBg);
		setGravity(Gravity.CENTER_VERTICAL);
		scroll = new HorizontalScrollView(context);
		scroll.setHorizontalScrollBarEnabled(false);
		tabs = new LinearLayout(context);
		tabs.setOrientation(HORIZONTAL);
		scroll.addView(tabs);
		addView(scroll, new LayoutParams(0, rail, 1f));
		TextView home = new TextView(context);
		home.setGravity(Gravity.CENTER);
		home.setText("\u2302 Menu");
		home.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
		home.setTextColor(cAccent);
		home.setBackgroundColor(cButton);
		home.setPadding(dp(10), 0, dp(10), 0);
		home.setContentDescription("Về menu, game vẫn chạy");
		home.setOnClickListener(v -> RunningTasks.goHome(getContext()));
		addView(home, 0, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, rail));
		chip = new TextView(context);
		chip.setGravity(Gravity.CENTER);
		chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
		chip.setTextColor(cAccent);
		chip.setBackgroundColor(cButton);
		chip.setPadding(dp(10), 0, dp(10), 0);
		chip.setOnClickListener(v -> listener.onTasks());
		addView(chip, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, rail));
	}

	private int dp(int v) {
		return (int) (v * density + 0.5f);
	}

	void update(List<Session> order, Session active) {
		tabs.removeAllViews();
		chip.setText("\u25A4 " + order.size());
		for (int i = 0; i < order.size(); i++) {
			final Session s = order.get(i);
			TextView t = new TextView(getContext());
			String caption = s.label != null && !s.label.isEmpty() ? s.slot + "·" + s.label : String.valueOf(s.slot);
			t.setText(s.isLocked() ? "\uD83D\uDD12" + caption : caption);
			t.setSingleLine(true);
			t.setEllipsize(android.text.TextUtils.TruncateAt.END);
			t.setPadding(dp(6), 0, dp(6), 0);
			t.setOnLongClickListener(v -> {
				listener.onRename(s);
				return true;
			});
			t.setGravity(Gravity.CENTER);
			t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
			t.setTextColor(s == active ? cAccent : cDim);
			int base = s == active ? cSelected : 0x00000000;
			if (s.sync && s.syncGroup > 0 && s.syncGroup < Session.GROUP_COLORS.length) {
				// dải màu nhóm đồng bộ ở cạnh dưới của tab
				android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(
						new android.graphics.drawable.Drawable[]{
								new android.graphics.drawable.ColorDrawable(base),
								new android.graphics.drawable.ColorDrawable(Session.GROUP_COLORS[s.syncGroup])});
				ld.setLayerInset(1, 0, rail - dp(5), 0, 0);
				t.setBackground(ld);
			} else {
				t.setBackgroundColor(base);
			}
			t.setOnClickListener((View v) -> listener.onSelect(s));
			tabs.addView(t, new LayoutParams(s.label != null && !s.label.isEmpty() ? dp(88) : dp(44), rail));
		}
		int idx = order.indexOf(active);
		if (idx >= 0) {
			final int x = idx * dp(60);
			scroll.post(() -> scroll.smoothScrollTo(Math.max(0, x - dp(88)), 0));
		}
	}
}
