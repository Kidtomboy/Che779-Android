/*
 *  Che779 Emulator - hộp "Đồng bộ phím": gán màu nhóm cho từng tab, tab cùng màu nhận chung thao tác phím.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.widget.LinearLayout;
import android.widget.Toast;

final class SyncKeysDialog {
	private final MicroActivity a;

	SyncKeysDialog(MicroActivity activity) {
		a = activity;
	}

	void show() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final java.util.List<Session> list = new java.util.ArrayList<>(a.sessions());
		if (list.isEmpty()) {
			return;
		}
		boolean any = false;
		for (Session t : list) {
			any |= t.syncGroup > 0;
		}
		if (!any) {
			Session.autoGroup(list);
		}
		final int[] grp = new int[list.size()];
		LinearLayout box = new LinearLayout(a.dialogContext());
		box.setOrientation(LinearLayout.VERTICAL);
		int pad = (int) (16 * a.getResources().getDisplayMetrics().density);
		box.setPadding(pad, pad / 2, pad, 0);
		for (int i = 0; i < list.size(); i++) {
			final int idx = i;
			Session t = list.get(i);
			grp[i] = t.syncGroup;
			String nm = t.label != null && !t.label.isEmpty() ? " · " + t.label : "";
			final android.widget.TextView row = new android.widget.TextView(a.dialogContext());
			row.setTextSize(16);
			row.setPadding(0, pad / 2, 0, pad / 2);
			row.setText("Tab " + (i + 1) + nm + " — " + (t.appName == null ? "" : t.appName));
			final android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
			dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
			int sz = (int) (22 * a.getResources().getDisplayMetrics().density);
			dot.setSize(sz, sz);
			dot.setColor(Session.GROUP_COLORS[grp[i]]);
			row.setCompoundDrawablesWithIntrinsicBounds(null, null, dot, null);
			row.setCompoundDrawablePadding(pad);
			row.setOnClickListener(v -> {
				grp[idx] = (grp[idx] + 1) % Session.GROUP_COLORS.length;
				dot.setColor(Session.GROUP_COLORS[grp[idx]]);
				row.invalidate();
			});
			box.addView(row);
		}
		a.showBuilder(new DialogGate.Builder(a.dialogContext())
				.setTitle("Đồng bộ phím: chạm số tab để đổi màu nhóm")
				.setView(box)
				.setPositiveButton("Áp dụng", (d, w) -> {
					int[] cnt = new int[Session.GROUP_COLORS.length];
					for (int i = 0; i < list.size(); i++) {
						Session t = list.get(i);
						t.syncGroup = grp[i];
						t.sync = grp[i] > 0;
						cnt[grp[i]]++;
					}
					boolean ok = false;
					for (int g = 1; g < cnt.length; g++) {
						ok |= cnt[g] >= 2;
					}
					Session.syncKeys = ok;
					a.refreshSyncUi();
					if (!ok) {
						Toast.makeText(a, "Cần ít nhất 2 tab cùng một màu để đồng bộ", Toast.LENGTH_SHORT).show();
					}
				})
				.setNeutralButton("Tắt đồng bộ", (d, w) -> {
					Session.syncKeys = false;
					for (Session t : list) {
						t.sync = false;
						t.syncGroup = 0;
					}
					a.refreshSyncUi();
				})
				.setNegativeButton(android.R.string.cancel, null)
				);
	}
}
