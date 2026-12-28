package javax.microedition.shell;

import android.content.Intent;
import android.os.Build;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import java.util.Objects;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Displayable;

import javax.microedition.lcdui.ViewHandler;

import ru.playsoftware.j2meloader.R;

/**
 * Chế độ lưới, nhiều cửa sổ nổi và bong bóng của màn hình game.
 * Giữ trạng thái các ô lưới; trạng thái chung (tabs, gridMode, floating) vẫn ở MicroActivity.
 */
final class GridController {
	private final MicroActivity a;

	final java.util.ArrayList<GridPanel> panels = new java.util.ArrayList<>();
	final java.util.HashMap<GridPanel, ViewGroup> panelHost = new java.util.HashMap<>();
	final java.util.HashMap<GridPanel, java.util.List<Session>> panelSessions = new java.util.HashMap<>();
	boolean multiWin;
	boolean preGrid;
	boolean gridVkOn = false;

	GridController(MicroActivity a) {
		this.a = a;
	}

	void promptGrid() {
		if (a.tabs.isEmpty()) {
			return;
		}
		final EditText input = new EditText(a);
		input.setInputType(InputType.TYPE_CLASS_NUMBER);
		input.setText(String.valueOf(Math.max(2, a.tabs.size())));
		input.setSelectAllOnFocus(true);
		new DialogGate.Builder(a)
				.setTitle("Chế độ lưới: nhập số ô (N)")
				.setMessage("Thiếu ô nào sẽ tự mở thêm bản sao game của tab 1. Mỗi ô tốn thêm RAM.")
				.setView(input)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					int n = a.tabs.size();
					try {
						n = Integer.parseInt(input.getText().toString().trim());
					} catch (NumberFormatException ignored) {
					}
					startGrid(Math.max(1, Math.min(n, 36)));
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	void startGrid(int n) {
		Session keep = Session.active();
		while (a.tabs.size() < n) {
			int before = a.tabs.size();
			a.cloneFirstTab();
			if (a.tabs.size() == before) {
				break;
			}
		}
		if (keep != null && keep != Session.active() && a.tabs.contains(keep)) {
			a.detachSession(Session.active());
			Session.setActive(keep);
		}
		enterGrid();
	}

	void enterGrid() {
		a.gridMode = true;
		Session.grid = true;
		host().removeAllViews();
		GridPanel gp = new GridPanel(a, this::focusGrid);
		panels.clear();
		panelHost.clear();
		panelSessions.clear();
		panels.add(gp);
		panelHost.put(gp, host());
		panelSessions.put(gp, a.tabs);
		a.bottomBar.setGridMode(true, Session.syncKeys);
		if (gridLayoutL != null) {
			host().removeOnLayoutChangeListener(gridLayoutL);
		}
		gridLayoutL = (v, l, t, r, b, ol, ot, or2, ob) -> {
			if (!multiWin && !panels.isEmpty() && panels.get(0).sizeChanged(r - l, b - t)) {
				rebuildGrid(); // khung đổi cỡ (cửa sổ nổi, xoay màn hình): xếp lại ô
			}
		};
		host().addOnLayoutChangeListener(gridLayoutL);
		host().addView(gp, new android.widget.FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) a.binding.toolbar.getLayoutParams();
		lp.height = 0;
		a.binding.toolbar.setLayoutParams(lp);
		Objects.requireNonNull(a.getSupportActionBar()).hide();
		a.hideSystemUI();
		a.binding.overlayView.setLocation(0, a.tabBarHeight());
		Session act = Session.active();
		if (act != null) {
			a.attachVk(act);
		}
		a.refreshTabBar();
		rebuildGrid();
		MidletThread.resumeApp();
	}

	/** Tùy chọn do màn hình cài đặt ghi (tiến trình khác): nạp lại tệp khi nó thay đổi. */
	@SuppressWarnings("deprecation")
	boolean boolPref(String key, int defRes) {
		return a.getSharedPreferences(a.getPackageName() + "_preferences", android.content.Context.MODE_MULTI_PROCESS)
				.getBoolean(key, a.getResources().getBoolean(defRes));
	}

	/** Rộng / cao của tab đầu tiên có màn hình game (0.75 khi chưa biết). */
	float aspectOf() {
		for (Session t : a.tabs) {
			try {
				javax.microedition.lcdui.Displayable d = t.current;
				if (d instanceof javax.microedition.lcdui.Canvas) {
					int cw = d.getWidth(), ch = d.getHeight();
					if (cw > 0 && ch > 0) {
						return cw / (float) ch;
					}
				}
				if (t.dc.virtualWidth > 0 && t.dc.virtualHeight > 0) {
					return t.dc.virtualWidth / (float) t.dc.virtualHeight;
				}
			} catch (Exception ignored) {
			}
		}
		return 0.75f;
	}

	View.OnLayoutChangeListener gridLayoutL;

	void rebuildGrid() {
		host().post(() -> {
			if (!a.gridMode || panels.isEmpty()) {
				return;
			}
			for (GridPanel p : new java.util.ArrayList<>(panels)) {
				ViewGroup h = panelHost.get(p);
				if (h == null) {
					continue;
				}
				if (multiWin) {
					p.setFill(true, aspectOf());
					p.setFit(false);
				} else {
					p.setFill(boolPref("pref_fill_grid", R.bool.default_fill_grid), aspectOf());
					p.setFit(a.floating);
				}
				p.rebuild(panelSessions.get(p), Session.active(), h.getWidth(), h.getHeight());
			}
		});
	}

	void focusGrid(Session s) {
		Session prev = Session.active();
		if (s == null || prev == s || !a.tabs.contains(s)) {
			return;
		}
		if (prev != null) {
			a.detachSession(prev);
		}
		Session.setActive(s);
		if (s.microLoader != null) {
			s.microLoader.applyDisplayConfiguration();
		}
		a.attachVk(s);
		for (GridPanel p : panels) {
			p.setActive(s);
		}
		Displayable d = s.current;
		if (d != null) {
			d.getDisplayableView().requestFocus();
		}
		a.refreshTabBar();
	}

	void exitGrid() {
		if (!a.gridMode) {
			return;
		}
		a.keypadCtl.hide();
		a.gridMode = false;
		Session.grid = false;
		if (Session.syncKeys) {
			// rời lưới: tắt đồng bộ để thao tác ở một tab không lan sang tab khác (vd. mua hàng)
			Session.syncKeys = false;
			Toast.makeText(a, "Đã tắt đồng bộ tab khi rời dạng lưới", Toast.LENGTH_SHORT).show();
		}
		Session act = Session.active();
		for (GridPanel p : panels) {
			p.detachAll();
		}
		host().removeAllViews();
		panels.clear();
		panelHost.clear();
		panelSessions.clear();
		a.bottomBar.setGridMode(false, false);
		for (Session o : a.tabs) {
			if (o != act) {
				if (o.current != null) {
					o.current.clearDisplayableView();
				}
				a.detachSession(o);
			}
		}
		if (act != null) {
			a.attachVk(act);
			// view cũ còn nằm trong ô lưới: xóa đi để dựng cái mới (sửa lỗi màn hình trắng)
			a.postSetCurrent(act.current, act.current);
			a.keypadCtl.showList();
		}
		a.refreshTabBar();
		MidletThread.resumeApp();
	}

	boolean bubbleAllowed() {
		return !a.isFinishing() && !a.tabs.isEmpty()
				&& PreferenceManager.getDefaultSharedPreferences(a).getBoolean("pref_bubble_enabled", true)
				&& FloatingController.canDraw(a);
	}

	ViewGroup host() {
		return a.floating ? FloatingController.get(a).host() : a.binding.displayableContainer;
	}

	boolean multiWanted() {
		return a.tabs.size() >= 2 && PreferenceManager.getDefaultSharedPreferences(a).getBoolean("pref_multi_float", true);
	}

	/** Mỗi game một cửa sổ nổi riêng (tối đa 3; game thừa gộp lưới vào cửa sổ cuối). */
	void enterMulti() {
		if (multiWin || a.tabs.size() < 2) {
			return;
		}
		multiWin = true;
		FloatingController.setMulti(true);
		preGrid = a.gridMode;
		if (!a.gridMode) {
			a.gridMode = true;
			Session.grid = true;
		}
		buildMultiWindows();
	}

	void buildMultiWindows() {
		FloatingController main = FloatingController.get(a);
		for (GridPanel p : panels) {
			p.detachAll();
		}
		for (ViewGroup h : panelHost.values()) {
			h.removeAllViews();
		}
		main.host().removeAllViews();
		panels.clear();
		panelHost.clear();
		panelSessions.clear();
		int n = a.tabs.size();
		int cap = 3;
		try {
			cap = Math.max(2, Math.min(4, Integer.parseInt(
					PreferenceManager.getDefaultSharedPreferences(a).getString("pref_multi_float_max", "3"))));
		} catch (Exception ignored) {
		}
		int wins = Math.min(n, cap);
		if (n > cap) {
			android.widget.Toast.makeText(a, "Đã đủ " + cap + " cửa sổ nổi; " + (n - cap)
					+ " tab còn lại chạy nền, mở từ bong bóng hoặc thanh tab", android.widget.Toast.LENGTH_LONG).show();
		}
		java.util.LinkedHashMap<Integer, FloatingController.Callbacks> extras = new java.util.LinkedHashMap<>();
		for (int i = 0; i < wins; i++) {
			java.util.List<Session> sub = java.util.Collections.singletonList(a.tabs.get(i));
			FloatingController fc = i == 0 ? main : FloatingController.window(a, i);
			ViewGroup h = fc.host();
			GridPanel gp = new GridPanel(a, this::focusGrid);
			h.removeAllViews();
			h.addView(gp, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
			panels.add(gp);
			panelHost.put(gp, h);
			panelSessions.put(gp, sub);
			FloatingController.Callbacks cb = floatCallbacksFor(a.tabs.get(i));
			if (i == 0) {
				main.setCallbacks(cb);
			} else {
				extras.put(i, cb);
			}
			fc.setLabel(TaskCore.displayName(a.tabs.get(i)) + " · Tab " + a.slotOf(a.tabs.get(i)));
		}
		FloatingController.setExtras(extras);
		rebuildGrid();
	}

	/** Khi tab thêm hoặc bớt lúc đang nhiều cửa sổ: dựng lại các cửa sổ. */
	void resyncMulti() {
		if (multiWin) {
			buildMultiWindows();
		}
	}

	/** Rời nhiều cửa sổ về một cửa sổ/màn hình: trả trạng thái lưới như trước khi vào. */
	void leaveMultiState() {
		FloatingController.setExtras(new java.util.HashMap<>());
		Session act = Session.active();
		if (preGrid) {
			a.gridMode = false;
			enterGrid();
			return;
		}
		a.gridMode = false;
		Session.grid = false;
		for (Session o : a.tabs) {
			if (o != act) {
				if (o.current != null) {
					o.current.clearDisplayableView();
				}
				a.detachSession(o);
			}
		}
		if (act != null) {
			a.attachVk(act);
			a.postSetCurrent(act.current, act.current);
		}
		a.refreshTabBar();
	}

	FloatingController.Callbacks floatCallbacksFor(final Session s) {
		final FloatingController.Callbacks base = floatCallbacks();
		return (FloatingController.Callbacks) java.lang.reflect.Proxy.newProxyInstance(
				FloatingController.Callbacks.class.getClassLoader(),
				new Class<?>[]{FloatingController.Callbacks.class},
				(proxy, m, args) -> {
					if (a.tabs.contains(s) && Session.active() != s) {
						focusGrid(s);
					}
					try {
						return m.invoke(base, args);
					} catch (java.lang.reflect.InvocationTargetException e) {
						throw e.getCause();
					}
				});
	}

	void updateFloatLabel() {
		if (multiWin) {
			return;
		}
		if (a.floating) {
			Session act = Session.active();
			FloatingController.get(a).setLabel(
					act == null ? "" : TaskCore.displayName(act) + " · Tab " + a.slotOf(act));
		}
	}

	FloatingController.Callbacks floatCallbacks() {
		return new FloatingController.Callbacks() {
				@Override
				public void onCloseSession() {
					Session cur = Session.active();
					if (cur != null && !a.blockedByLock(cur)) {
						a.userClose(cur);
					}
				}

				@Override
				public void onDock() {
					Intent i = new Intent(a.getApplicationContext(), IsoSlots.activity(IsoSlots.current()));
					i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
					a.startActivity(i);
				}
	
				@Override
				public boolean isSync() {
					return Session.syncKeys;
				}
	
				@Override
				public boolean onToggleSync() {
					if (Session.syncKeys) {
						Session.syncKeys = false;
						return false;
					}
					Session act = Session.active();
					int n = 0;
					for (Session t : a.tabs) {
						if (t.sync) {
							n++;
						}
					}
					if (n < 2 && act != null) {
						n = 0;
						Session.autoGroup(a.tabs);
						for (Session t : a.tabs) {
							t.sync = t.syncGroup == act.syncGroup;
							if (!t.sync) {
								t.syncGroup = 0;
							}
							if (t.sync) {
								n++;
							}
						}
					}
					Session.syncKeys = n >= 2;
					return Session.syncKeys;
				}
	
				@Override
				public void onKeys(int[] codes, boolean down) {
					a.sendKeys(codes, down);
				}
	
				@Override
				public void onStar() {
					Session act = Session.active();
					if (act != null && act.current instanceof Canvas) {
						final Canvas c = (Canvas) act.current;
						c.postKeyPressed(Canvas.KEY_STAR);
						ViewHandler.postDelayed(() -> c.postKeyReleased(Canvas.KEY_STAR), 80);
					}
				}
	
				@Override
				public void onHideLevel(int level) {
					try {
						android.app.ActivityManager am =
								(android.app.ActivityManager) a.getSystemService(android.content.Context.ACTIVITY_SERVICE);
						for (android.app.ActivityManager.AppTask t : am.getAppTasks()) {
							t.setExcludeFromRecents(level >= 1);
						}
					} catch (Exception ignored) {
					}
				}
	
				@Override
				public void onCycle(int delta) {
					if (a.tabs.size() < 2) {
						return;
					}
					int idx = a.tabs.indexOf(Session.active());
					Session next = a.tabs.get((idx + delta + a.tabs.size()) % a.tabs.size());
					if (a.gridMode) {
						focusGrid(next);
					} else {
						a.activate(next);
					}
					updateFloatLabel();
				}

				@Override
				public float aspect() {
					return aspectOf();
				}

				@Override
				public boolean fillFloat() {
					return boolPref("pref_fill_float", R.bool.default_fill_float);
				}

				@Override
				public void onSyncDialog() {
					a.showSyncDialog();
				}

				@Override
				public void onProxy() {
					a.net.showProxyDialog();
				}

				@Override
				public void onRestart() {
					a.showRestartDialog();
				}

				@Override
				public void onPickTab() {
					a.quick.tasks();
				}

				@Override
				public void onMinimize() {
					startFloating(true);
					if (a.floating) {
						a.moveTaskToBack(true);
					}
				}
			};
	}

	/** Bong bóng hiện khi game đang trên màn hình (chạm để chuyển game vào cửa sổ nổi). */
	void showInAppBubble() {
		if (a.binding == null || a.floating || a.tabs.isEmpty() || a.isFinishing()) {
			return;
		}
		a.power.applyPrefs();
		android.content.SharedPreferences bp = PreferenceManager.getDefaultSharedPreferences(a);
		if (!bp.getBoolean("pref_bubble_enabled", true) || bp.getBoolean("pref_bubble_only_hang", false)) {
			return;
		}
		if (!FloatingController.canDraw(a)) {
			if (!bubblePermissionHinted) {
				bubblePermissionHinted = true;
				Toast.makeText(a, "Cấp quyền \"Hiển thị trên ứng dụng khác\" để hiện bong bóng khi vào game",
						Toast.LENGTH_LONG).show();
			}
			return;
		}
		FloatingController fc = FloatingController.get(a);
		if (!fc.isShowing()) {
			fc.showInApp(floatCallbacks());
		}
	}

	boolean bubblePermissionHinted;

	/** Activity rời màn hình: game vẫn chạy trong bong bóng. */
	void startFloating(boolean force) {
		boolean ok = force ? !a.isFinishing() && !a.tabs.isEmpty() && FloatingController.canDraw(a)
				: bubbleAllowed();
		if (a.floating || !ok || a.binding == null) {
			return;
		}
		a.floating = true;
		try {
			Intent svc = new Intent(a, IsoSlots.service(IsoSlots.current()));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				a.startForegroundService(svc);
			} else {
				a.startService(svc);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		FloatingController fc = FloatingController.get(a);
		android.view.View content = a.binding.displayableContainer.getChildCount() > 0
				? a.binding.displayableContainer.getChildAt(0) : null;
		a.binding.displayableContainer.removeAllViews();
		if (content != null) {
			fc.host().removeAllViews();
			fc.host().addView(content, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		}
		fc.show(floatCallbacks());
		if (a.gridMode && !multiWin && !panels.isEmpty()) {
			// đang ở dạng lưới: giữ nguyên lưới trong một cửa sổ nổi, không tách mỗi game một cửa sổ
			moveGridHost(fc.host());
			rebuildGrid();
			MidletThread.resumeApp();
		} else if (multiWanted()) {
			enterMulti();
			MidletThread.resumeApp();
		} else {
			// một game trong cửa sổ nổi: phải chạy tiếp, không để ở trạng thái "Tạm dừng"
			MidletThread.resumeApp();
		}
		updateFloatLabel();
	}

	/** Quay lại màn hình: đặt lại view game và ẩn bong bóng. */
	boolean stopFloating() {
		if (!a.floating) {
			return false;
		}
		FloatingController fc = FloatingController.get(a);
		boolean wasMulti = multiWin;
		if (wasMulti) {
			for (GridPanel p : panels) {
				p.detachAll();
			}
			for (ViewGroup h : panelHost.values()) {
				h.removeAllViews();
			}
			panels.clear();
			panelHost.clear();
			panelSessions.clear();
			multiWin = false;
			FloatingController.setMulti(false);
		}
		android.view.View content = fc.host().getChildCount() > 0 ? fc.host().getChildAt(0) : null;
		fc.host().removeAllViews();
		fc.hide();
		a.floating = false;
		a.binding.displayableContainer.removeAllViews();
		if (wasMulti) {
			content = null;
			leaveMultiState();
		}
		if (content != null) {
			a.binding.displayableContainer.addView(content, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		}
		if (a.gridMode) {
			if (!wasMulti) {
				moveGridHost(a.binding.displayableContainer);
			}
			rebuildGrid();
		}
		return true;
	}

	/** Lưới được chuyển giữa màn hình và cửa sổ nổi: ô lưới và bộ nghe đổi cỡ phải theo khung mới. */
	void moveGridHost(ViewGroup to) {
		ViewGroup from = panels.isEmpty() ? null : panelHost.get(panels.get(0));
		if (from == to) {
			return;
		}
		if (gridLayoutL != null) {
			if (from != null) {
				from.removeOnLayoutChangeListener(gridLayoutL);
			}
			to.addOnLayoutChangeListener(gridLayoutL);
		}
		for (GridPanel p : panels) {
			panelHost.put(p, to);
		}
	}

}
