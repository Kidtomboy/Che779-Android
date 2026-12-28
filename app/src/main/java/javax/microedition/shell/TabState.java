package javax.microedition.shell;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/** Số tab (slot), lưu và khôi phục danh sách tab giữa các lần chạy. */
final class TabState {
	private final MicroActivity a;

	/** Giá trị chờ áp cho tab sắp tạo (từ khôi phục, khởi động lại, mở từ cửa sổ nổi). */
	int pendingSlot;
	String pendingLabel;
	boolean pendingLock;

	TabState(MicroActivity a) {
		this.a = a;
	}

	boolean slotUsed(int n) {
		for (Session t : a.tabs) {
			if (t.slot == n) {
				return true;
			}
		}
		return false;
	}

	/** Số mong muốn nếu còn trống, nếu không thì số trống nhỏ nhất. */
	int allocSlot(int wanted) {
		if (wanted > 0 && !slotUsed(wanted)) {
			return wanted;
		}
		int n = 1;
		while (slotUsed(n)) {
			n++;
		}
		return n;
	}

	void insertSorted(Session s) {
		int i = 0;
		while (i < a.tabs.size() && a.tabs.get(i).slot < s.slot) {
			i++;
		}
		a.tabs.add(i, s);
	}

	boolean restoring;

	void saveTabs() {
		if (a.tabs.isEmpty() || restoring || a.exiting) {
			return;
		}
		org.json.JSONArray arr = new org.json.JSONArray();
		try {
			for (Session t : a.tabs) {
				org.json.JSONObject o = new org.json.JSONObject();
				o.put("n", t.appName == null ? "" : t.appName);
				o.put("p", t.appPath);
				o.put("s", a.slotOf(t));
				o.put("l", t.label == null ? "" : t.label);
				o.put("k", t.isLocked());
				arr.put(o);
			}
		} catch (org.json.JSONException ignored) {
		}
		PreferenceManager.getDefaultSharedPreferences(a).edit().putString("che779_tabs", arr.toString()).apply();
	}

	/** Sau khi game đầu của lần chạy đã khởi động: mở lại các tab khác của lần chạy trước. */
	void restoreTabs(String firstPath) {
		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(a);
		if (!sp.getBoolean("pref_restore_tabs", true)) {
			return;
		}
		final java.util.List<String[]> rest = new java.util.ArrayList<>();
		try {
			org.json.JSONArray arr = new org.json.JSONArray(sp.getString("che779_tabs", "[]"));
			if (arr.length() < 1 || !firstPath.equals(arr.getJSONObject(0).getString("p"))) {
				return;
			}
			// tab đầu nhận lại số và tên cũ
			org.json.JSONObject f0 = arr.getJSONObject(0);
			Session f = a.tabs.get(0);
			int sl = f0.optInt("s", 1);
			if (sl > 0 && sl != f.slot) {
				f.slot = sl;
				a.net.load(f, sl);
			}
			String lb = f0.optString("l", "");
			if (!lb.isEmpty()) {
				f.label = lb;
			}
			f.setLocked(f0.optBoolean("k", false));
			a.refreshTabBar();
			for (int i = 1; i < arr.length(); i++) {
				org.json.JSONObject o = arr.getJSONObject(i);
				rest.add(new String[]{o.getString("n"), o.getString("p"),
						String.valueOf(o.optInt("s", 0)), o.optString("l", ""),
						String.valueOf(o.optBoolean("k", false))});
			}
		} catch (org.json.JSONException e) {
			return;
		}
		if (rest.isEmpty()) {
			return;
		}
		restoring = true;
		final Session first = Session.active();
		final int[] k = {0};
		a.uiHandler.postDelayed(new Runnable() {
			@Override
			public void run() {
				if (a.isFinishing() || k[0] >= rest.size()) {
					restoring = false;
					saveTabs();
					if (first != null && a.tabs.contains(first) && !a.gridMode) {
						a.activate(first);
					}
					return;
				}
				String[] g = rest.get(k[0]++);
				pendingSlot = Integer.parseInt(g[2]);
				pendingLabel = g[3];
				pendingLock = "true".equals(g[4]);
				a.addSession(g[0], g[1], null);
				a.uiHandler.postDelayed(this, 2500);
			}
		}, 2500);
	}
}
