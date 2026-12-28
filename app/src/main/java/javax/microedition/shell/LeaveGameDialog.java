/*
 *  Che779 Emulator - hộp "Rời khỏi game": về menu, tạm dừng, đóng tab hoặc thoát hết.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;

final class LeaveGameDialog {
	private final MicroActivity a;

	LeaveGameDialog(MicroActivity activity) {
		a = activity;
	}

	/** Hộp "Rời khỏi game": về menu (game chạy nền), tạm dừng (chỉ game offline), đóng tab, hoặc thoát hết. */
	void show() {
		final Session cur = Session.active();
		final boolean many = a.sessions().size() > 1;
		final java.util.ArrayList<String[]> rows = new java.util.ArrayList<>();
		final java.util.ArrayList<Runnable> acts = new java.util.ArrayList<>();
		final java.util.ArrayList<Boolean> danger = new java.util.ArrayList<>();
		rows.add(new String[]{"Về menu, game vẫn chạy", "Giữ phiên ở nền. Quay lại bằng chip Phiên hoặc thông báo."});
		acts.add(() -> RunningTasks.goHome(a));
		danger.add(false);
		com.che779.core.SessionInfo info = cur == null ? null : TaskCore.STORE.get(cur.id);
		if (info != null && !info.online && (info.state == com.che779.core.SessionState.RUNNING
				|| info.state == com.che779.core.SessionState.BACKGROUND)) {
			rows.add(new String[]{"Tạm dừng rồi về menu", "Dừng giờ game (chỉ offline). Online không dừng được nên mục này bị ẩn."});
			acts.add(() -> {
				TaskCore.BUS.send(com.che779.core.CommandType.PAUSE, cur.id);
				RunningTasks.goHome(a);
			});
			danger.add(false);
		}
		rows.add(new String[]{many ? "Đóng tab này" : "Đóng game này",
				"Game được lưu dữ liệu rồi thoát." + (many ? " Các tab khác vẫn chạy." : "")});
		acts.add(() -> {
			if (!many) {
				a.showExitConfirmationSingle();
			} else if (cur != null && !a.isBlockedByLock(cur)) {
				a.userClose(cur);
			}
		});
		danger.add(true);
		if (many) {
			rows.add(new String[]{"Thoát hết " + a.sessions().size() + " tab", "Đóng toàn bộ game trong tiến trình này."});
			acts.add(a::exitAll);
			danger.add(true);
		}
		float d = a.getResources().getDisplayMetrics().density;
		LinearLayout box = new LinearLayout(a);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding((int) (18 * d), (int) (18 * d), (int) (18 * d), (int) (8 * d));
		android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
		bg.setColor(0xFF1B1F23);
		bg.setCornerRadius(22 * d);
		box.setBackground(bg);
		android.widget.TextView title = new android.widget.TextView(a);
		title.setText("Rời khỏi " + (cur == null ? "game" : TaskCore.displayName(cur)) + "?");
		title.setTextColor(0xFFD8DDE2);
		title.setTextSize(20);
		title.setTypeface(null, android.graphics.Typeface.BOLD);
		box.addView(title);
		android.widget.TextView sub = new android.widget.TextView(a);
		sub.setText(info == null ? "" : "Tab " + a.slotOfSession(cur) + " · " + (info.online ? "Online" : "Offline"));
		sub.setTextColor(0xFF8B949C);
		sub.setTextSize(13);
		sub.setPadding(0, (int) (2 * d), 0, (int) (10 * d));
		box.addView(sub);
		final AlertDialog[] dlg = new AlertDialog[1];
		for (int k = 0; k < rows.size(); k++) {
			final int idx = k;
			LinearLayout card = new LinearLayout(a);
			card.setOrientation(LinearLayout.VERTICAL);
			card.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
			android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
			cb.setColor(danger.get(k) ? 0xFF3B2A2B : 0xFF22272C);
			cb.setCornerRadius(16 * d);
			card.setBackground(cb);
			android.widget.TextView t1 = new android.widget.TextView(a);
			t1.setText(rows.get(k)[0]);
			t1.setTextColor(danger.get(k) ? 0xFFD49A9A : 0xFFD8DDE2);
			t1.setTextSize(16);
			t1.setTypeface(null, android.graphics.Typeface.BOLD);
			android.widget.TextView t2 = new android.widget.TextView(a);
			t2.setText(rows.get(k)[1]);
			t2.setTextColor(0xFF8B949C);
			t2.setTextSize(13);
			card.addView(t1);
			card.addView(t2);
			card.setOnClickListener(v -> {
				if (dlg[0] != null) {
					dlg[0].dismiss();
				}
				acts.get(idx).run();
			});
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.bottomMargin = (int) (8 * d);
			box.addView(card, lp);
		}
		android.widget.TextView cancel = new android.widget.TextView(a);
		cancel.setText("Huỷ");
		cancel.setTextColor(0xFF8B949C);
		cancel.setTextSize(15);
		cancel.setGravity(android.view.Gravity.CENTER);
		cancel.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
		cancel.setOnClickListener(v -> {
			if (dlg[0] != null) {
				dlg[0].dismiss();
			}
		});
		box.addView(cancel);
		dlg[0] = new DialogGate.Builder(a).setView(box).show();
		if (dlg[0] != null && dlg[0].getWindow() != null) {
			dlg[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
		}
	}
}
