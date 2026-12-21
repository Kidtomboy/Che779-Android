/*
 * Copyright 2015-2016 Nickolay Savchenko
 * Copyright 2017-2018 Nikita Shakarun
 * Copyright 2019-2022 Yury Kharchenko
 * Copyright 2022-2024 Arman Jussupgaliyev
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package javax.microedition.shell;

import static ru.playsoftware.j2meloader.util.Constants.*;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.DigitsKeyListener;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView.AdapterContextMenuInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.preference.PreferenceManager;

import org.acra.ACRA;
import org.acra.ErrorReporter;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Objects;

import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Form;
import javax.microedition.lcdui.List;
import javax.microedition.lcdui.ViewHandler;
import javax.microedition.lcdui.event.SimpleEvent;
import javax.microedition.lcdui.keyboard.VirtualKeyboard;
import javax.microedition.location.LocationProviderImpl;
import javax.microedition.util.ContextHolder;

import io.reactivex.SingleObserver;
import io.reactivex.disposables.Disposable;
import ru.playsoftware.j2meloader.BuildConfig;
import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.databinding.ActivityMicroBinding;
import ru.playsoftware.j2meloader.util.Constants;
import ru.playsoftware.j2meloader.util.LogUtils;

public class MicroActivity extends AppCompatActivity {
	private static final int ORIENTATION_DEFAULT = 0;
	private static final int ORIENTATION_AUTO = 1;
	private static final int ORIENTATION_PORTRAIT = 2;
	private static final int ORIENTATION_LANDSCAPE = 3;

	private boolean visible;
	private boolean actionBarEnabled;
	private boolean statusBarEnabled;
	private InputMethodManager inputMethodManager;
	/** Các tab theo thứ tự tạo (số tab hiện trên thanh). */
	private final java.util.ArrayList<Session> tabs = new java.util.ArrayList<>();
	private TabBar tabBar;
	private boolean gridMode;
	private final java.util.ArrayList<GridPanel> panels = new java.util.ArrayList<>();
	private final java.util.HashMap<GridPanel, ViewGroup> panelHost = new java.util.HashMap<>();
	private final java.util.HashMap<GridPanel, java.util.List<Session>> panelSessions = new java.util.HashMap<>();
	private boolean multiWin;
	private boolean preGrid;
	private BottomBar bottomBar;
	private boolean gridVkOn = false;
	private boolean floating;
	private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
	private android.widget.TextView sleepView;
	private boolean sleeping;
	private int treoBeforeSleep;
	private final Runnable sleepRunnable = this::enterSleep;
	private MemoryGuard memoryGuard;

	public ActivityMicroBinding binding;

	private Displayable cur() {
		Session s = Session.current();
		return s == null ? null : s.current;
	}

	private MicroLoader loader() {
		return Session.active().microLoader;
	}

	private String name() {
		Session s = Session.active();
		return s == null || s.appName == null ? "" : s.appName;
	}

	/** Thanh tab đã ghi tên game, nên thanh trên chỉ hiện tiêu đề khi nó khác tên đó. */
	private String barTitle(String title) {
		String n = name();
		if (title == null || title.equals(n)) {
			return tabBar != null && tabBarHeight() > 0 ? "" : n;
		}
		return title;
	}

	private int menuKey() {
		Session s = Session.active();
		return s == null ? KeyEvent.KEYCODE_BACK : s.menuKey;
	}

	@Override
	public void onCreate(Bundle savedInstanceState) {
		lockNightMode();
		super.onCreate(savedInstanceState);
		ContextHolder.setCurrentActivity(this);
		Che779Diag.install();

		binding = ActivityMicroBinding.inflate(getLayoutInflater());
		View view = binding.getRoot();
		setContentView(view);
		setSupportActionBar(binding.toolbar);

		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
		actionBarEnabled = sp.getBoolean(PREF_TOOLBAR, false);
		statusBarEnabled = sp.getBoolean(PREF_STATUSBAR, false);
		if (sp.getBoolean(PREF_ADD_CUTOUT_AREA, true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
			getWindow().getAttributes().layoutInDisplayCutoutMode =
					WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
		}
		if (sp.getBoolean(PREF_KEEP_SCREEN, false)) {
			getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		}
		ContextHolder.setVibration(sp.getBoolean(PREF_VIBRATION, true));
		Canvas.setScreenshotRawMode(sp.getBoolean(PREF_SCREENSHOT_SWITCH, false));
		setupTabBar();
		memoryGuard = new MemoryGuard(this);
		memoryGuard.start();
		Breadcrumbs.note(this, "MicroActivity onCreate");
		// Dịch vụ nền giữ tiến trình game sống khi thoát ra menu; không phụ thuộc quyền bong bóng.
		{
			try {
				Intent svc = new Intent(this, IsoSlots.service(IsoSlots.current()));
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
					startForegroundService(svc);
				} else {
					startService(svc);
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		handleLaunchIntent(getIntent(), false);
	}

	@Override
	protected void onNewIntent(Intent intent) {
		super.onNewIntent(intent);
		setIntent(intent);
		int openTab = intent.getIntExtra(RunningTasks.EXTRA_OPEN_TAB, 0);
		if (openTab > 0 && binding != null) {
			Session target = Session.get(openTab);
			if (target != null && tabs.contains(target)) {
				if (gridMode) {
					focusGrid(target);
				} else {
					activate(target);
				}
			}
		}
		if (binding != null && intent.getData() != null) {
			handleLaunchIntent(intent, true);
		}
	}

	private void setupTabBar() {
		tabBar = new TabBar(this, new TabBar.Listener() {
			@Override
			public void onSelect(Session s) {
				if (gridMode) {
					focusGrid(s);
				} else {
					activate(s);
				}
			}

			@Override
			public void onTasks() {
				showTasksDialog();
			}

			@Override
			public void onMenu() {
				showQuickPanel();
			}

			@Override
			public void onAdd() {
				cloneFirstTab();
			}

			@Override
			public void onRename(Session s) {
				final EditText input = new EditText(MicroActivity.this);
				input.setSingleLine(true);
				input.setText(s.label == null ? "" : s.label);
				new DialogGate.Builder(MicroActivity.this)
						.setTitle("Tên tab " + slotOf(s))
						.setView(input)
						.setPositiveButton(android.R.string.ok, (d, w) -> {
							s.label = input.getText().toString().trim();
							refreshTabBar();
							saveTabs();
						})
						.setNegativeButton(android.R.string.cancel, null)
						.show();
			}
		});
		binding.virtualDisplay.addView(tabBar, 1);
		bottomBar = new BottomBar(this, new BottomBar.Listener() {
			@Override
			public void onBubble() {
				goFloating();
			}

			@Override
			public void onClose() {
				confirmCloseActive();
			}

			@Override
			public void onClone() {
				cloneFirstTab();
			}

			@Override
			public void onPickGame() {
				pickGameForNewTab();
			}

			@Override
			public void onGrid() {
				if (gridMode) {
					exitGrid();
				} else {
					promptGrid();
				}
			}

			@Override
			public void onNokia() {
				openKeypad(KeypadFactory.NOKIA);
			}

			@Override
			public void onAndroid() {
				openKeypad(KeypadFactory.ANDROID);
			}

			@Override
			public void onSync() {
				showSyncDialog();
			}

			@Override
			public void onProxy() {
				showProxyDialog();
			}

			@Override
			public void onMenu() {
				openOptionsMenu();
			}
		});
		binding.virtualDisplay.addView(bottomBar);
	}

	/**
	 * Ứng dụng bị xóa khỏi danh sách gần đây nhưng game vẫn chạy nền:
	 * hiện lại các tab đó thay vì lỗi do intent khởi chạy rỗng.
	 */
	private boolean reattachRunningSessions() {
		if (Session.count() == 0 || !tabs.isEmpty()) {
			return false;
		}
		java.util.ArrayList<Session> list = new java.util.ArrayList<>(Session.all());
		java.util.Collections.sort(list, (a, b) -> Integer.compare(a.slot, b.slot));
		Session want = Session.active() != null && list.contains(Session.active()) ? Session.active() : list.get(0);
		tabs.addAll(list);
		// các view dựng cho activity cũ / ô lưới / vùng nổi: bỏ đi để tạo cái mới
		Session.grid = false;
		for (Session o : list) {
			if (o.current != null) {
				o.current.clearDisplayableView();
			}
		}
		Session.setActive(null);
		activate(want);
		return true;
	}

	/** Chạy game mô tả trong intent: lần đầu, hoặc thêm tab mới khi đã chạy. */
	private void handleLaunchIntent(Intent intent, boolean additional) {
		String appName;
		String appPath;
		if (BuildConfig.FULL_EMULATOR) {
			appName = intent.getStringExtra(KEY_MIDLET_NAME);
			Uri data = intent.getData();
			if (data == null) {
				if (reattachRunningSessions()) {
					return;
				}
				showErrorDialog("Invalid intent: app path is null");
				return;
			}
			appPath = data.toString();
		} else {
			appName = getTitle().toString();
			appPath = getApplicationInfo().dataDir + "/files/converted/midlet";
			File dir = new File(appPath);
			if (!dir.exists() && !dir.mkdirs()) {
				throw new RuntimeException("Can't access file system");
			}
		}
		String arguments = intent.getStringExtra(KEY_START_ARGUMENTS);
		if (arguments != null) {
			MidletSystem.setProperty("com.nokia.mid.cmdline", arguments);
			String[] arr = arguments.split(";");
			for (String s : arr) {
				if (s.length() == 0) {
					continue;
				}
				if (s.contains("=")) {
					int i = s.indexOf('=');
					MidletSystem.setProperty(s.substring(0, i), s.substring(i + 1));
				} else {
					MidletSystem.setProperty(s, "");
				}
			}
		}
		MidletSystem.setProperty("com.nokia.mid.cmdline.instance", "1");
		addSession(appName, appPath, arguments);
	}

	/**
	 * Hậu tố thư mục dữ liệu của tab mới. Mỗi ô nhớ dữ liệu tài khoản đã dùng cho game, nên
	 * mở lại tab 3 sẽ trả đúng tài khoản của tab 3, không bao giờ lấy tài khoản của tab khác đang mở.
	 */
	private String nextDataSuffix(String appPath, int slot) {
		java.util.Set<String> used = new java.util.HashSet<>();
		for (Session t : tabs) {
			if (appPath.equals(t.appPath)) {
				used.add(t.dataSuffix == null ? "" : t.dataSuffix);
			}
		}
		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
		String saved = sp.getString("che779_slot_data_" + slot, "");
		int bar = saved.indexOf('|');
		String suffix = null;
		if (bar > 0 && saved.substring(0, bar).equals(appPath)) {
			String cand = saved.substring(bar + 1);
			if (!used.contains(cand)) {
				suffix = cand;
			}
		}
		if (suffix == null) {
			int n = 1;
			while (used.contains(n == 1 ? "" : "-t" + n)) {
				n++;
			}
			suffix = n == 1 ? "" : "-t" + n;
		}
		sp.edit().putString("che779_slot_data_" + slot, appPath + "|" + suffix).apply();
		return suffix;
	}

	private int pendingSlot;
	private String pendingLabel;
	private boolean pendingLock;
	/** Số lần tự khởi động lại liên tiếp theo số tab (tối đa LIMIT_AUTO). */
	private final android.util.SparseIntArray autoCount = new android.util.SparseIntArray();
	private static final int LIMIT_AUTO = 5;
	/** Tab bị coi là treo khi một sự kiện chạy quá lâu như vậy. */
	private static final long HANG_MS = 45000;
	/** Sau bao lâu một sự kiện chạy chưa xong thì tab được đánh dấu "Không phản hồi". */
	private static final long NOT_RESPONDING_MS = 8000;
	/** Tab chạy ổn định quá thời gian này thì đếm lại số lần tự khởi động lại. */
	private static final long STABLE_MS = 5 * 60 * 1000;
	/** Bước kế tiếp của đợt khởi động lại hàng loạt. */
	private Runnable batchNext;
	private boolean watchdogOn;

	private boolean autoRestartOn() {
		return getSharedPreferences(getPackageName() + "_preferences", MODE_MULTI_PROCESS).getBoolean("pref_auto_restart", false);
	}

	/** Tab này có được tự khởi động lại không (chưa tiêu hạn mức). */
	boolean canAutoRestart(Session s) {
		if (s == null || exiting || s.userClosing || s.restartAfter != null || !autoRestartOn()) {
			return false;
		}
		int n = autoCount.get(slotOf(s), 0);
		if (android.os.SystemClock.elapsedRealtime() - s.startedAt > STABLE_MS) {
			n = 0;
		}
		return n < LIMIT_AUTO;
	}

	/** Tiêu một lần tự khởi động lại; false nếu đã hết hạn mức (tránh vòng lặp vô tận). */
	private boolean useAutoBudget(Session s) {
		int no = slotOf(s);
		int n = autoCount.get(no, 0);
		if (android.os.SystemClock.elapsedRealtime() - s.startedAt > STABLE_MS) {
			n = 0;
		}
		if (n >= LIMIT_AUTO) {
			Toast.makeText(this, "Tab " + no + " lỗi lặp lại " + LIMIT_AUTO + " lần: không tự khởi động lại nữa", Toast.LENGTH_LONG).show();
			return false;
		}
		autoCount.put(no, n + 1);
		return true;
	}

	/** Mỗi 5 giây tìm tab bị treo (một sự kiện chạy quá lâu) để tự khởi động lại. */
	private void startWatchdog() {
		if (watchdogOn) {
			return;
		}
		watchdogOn = true;
		new Thread(() -> scanGames(new java.util.ArrayList<>(), new java.util.ArrayList<>()), "che779-games").start(); // quét sẵn danh sách game
		uiHandler.postDelayed(new Runnable() {
			@Override
			public void run() {
				if (isFinishing() || exiting) {
					watchdogOn = false;
					return;
				}
				long nowState = android.os.SystemClock.elapsedRealtime();
				for (Session t : new java.util.ArrayList<>(tabs)) {
					javax.microedition.lcdui.event.EventQueue q = t.queue;
					com.che779.core.SessionInfo info = TaskCore.STORE.get(t.id);
					if (q == null || info == null) {
						continue;
					}
					long busy = q.busySince;
					boolean hung = busy > 0 && nowState - busy > NOT_RESPONDING_MS;
					if (hung && info.state == com.che779.core.SessionState.RUNNING) {
						TaskCore.STORE.transition(t.id, com.che779.core.SessionState.NOT_RESPONDING);
					} else if (!hung && info.state == com.che779.core.SessionState.NOT_RESPONDING) {
						TaskCore.STORE.transition(t.id, com.che779.core.SessionState.RUNNING);
					}
				}
				if (autoRestartOn()) {
					long now = android.os.SystemClock.elapsedRealtime();
					for (Session t : new java.util.ArrayList<>(tabs)) {
						javax.microedition.lcdui.event.EventQueue q = t.queue;
						if (q == null || t.restartAfter != null || t.userClosing) {
							continue;
						}
						long b = q.busySince;
						if (b > 0 && now - b > HANG_MS && useAutoBudget(t)) {
							Toast.makeText(MicroActivity.this, "Tab " + slotOf(t) + " bị treo: đang khởi động lại", Toast.LENGTH_SHORT).show();
							restartSession(t, true);
						}
					}
				}
				uiHandler.postDelayed(this, 5000);
			}
		}, 5000);
	}

	private void toggleLock() {
		Session a = Session.active();
		if (a == null) {
			return;
		}
		TaskCore.BUS.send(a.isLocked() ? com.che779.core.CommandType.UNLOCK : com.che779.core.CommandType.LOCK, a.id);
		Toast.makeText(this, "Tab " + slotOf(a) + (a.isLocked() ? " đã khóa: không đóng/khởi động lại nhầm" : " đã mở khóa"), Toast.LENGTH_SHORT).show();
		refreshTabBar();
		saveTabs();
	}

	/** Tab đang khóa thì chặn thao tác đóng; có báo cho người dùng. */
	private boolean blockedByLock(Session s) {
		if (s != null && s.isLocked()) {
			Toast.makeText(this, "Tab " + slotOf(s) + " đang khóa. Mở khóa trong menu trước", Toast.LENGTH_SHORT).show();
			return true;
		}
		return false;
	}

	/** Đọc "3", "1-6", "1,3,5", "1-3,7" thành danh sách số tab (không trùng); null nếu sai cú pháp. */
	static java.util.ArrayList<Integer> parseSlots(String text) {
		java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
		try {
			for (String part : text.split("[,;\\s]+")) {
				if (part.isEmpty()) {
					continue;
				}
				int dash = part.indexOf('-');
				int a = Integer.parseInt(dash < 0 ? part : part.substring(0, dash).trim());
				int b = dash < 0 ? a : Integer.parseInt(part.substring(dash + 1).trim());
				if (a > b) {
					int x = a;
					a = b;
					b = x;
				}
				if (b - a > 99) {
					return null;
				}
				for (int i = a; i <= b; i++) {
					if (i > 0 && !out.contains(i)) {
						out.add(i);
					}
				}
			}
		} catch (NumberFormatException e) {
			return null;
		}
		return out.isEmpty() ? null : out;
	}

	/** Khởi động lại lần lượt từng tab trong danh sách; bỏ qua tab không có hoặc đang khóa. */
	private void restartBatch(final java.util.ArrayList<Integer> nos) {
		while (!nos.isEmpty()) {
			int no = nos.remove(0);
			Session target = null;
			for (Session x : tabs) {
				if (slotOf(x) == no) {
					target = x;
				}
			}
			if (target == null || target.isLocked()) {
				continue;
			}
			batchNext = () -> restartBatch(nos);
			if (restartSession(target, false)) {
				return;
			}
			batchNext = null;
		}
		batchNext = null;
		Toast.makeText(this, "Đã khởi động lại xong", Toast.LENGTH_SHORT).show();
	}

	private int slotOf(Session s) {
		return s.slot > 0 ? s.slot : tabs.indexOf(s) + 1;
	}

	private boolean slotUsed(int n) {
		for (Session t : tabs) {
			if (t.slot == n) {
				return true;
			}
		}
		return false;
	}

	/** Số mong muốn nếu còn trống, nếu không thì số trống nhỏ nhất. */
	private int allocSlot(int wanted) {
		if (wanted > 0 && !slotUsed(wanted)) {
			return wanted;
		}
		int n = 1;
		while (slotUsed(n)) {
			n++;
		}
		return n;
	}

	private void insertSorted(Session s) {
		int i = 0;
		while (i < tabs.size() && tabs.get(i).slot < s.slot) {
			i++;
		}
		tabs.add(i, s);
	}

	private void addSession(String appName, String appPath, String arguments) {
		warnIfLowRam();
		int slotNo = allocSlot(pendingSlot);
		Session session = Session.create(appPath, nextDataSuffix(appPath, slotNo));
		session.appName = appName;
		session.slot = slotNo;
		if (pendingLabel != null && !pendingLabel.isEmpty()) {
			session.label = pendingLabel;
		}
		// Ghi tên sau khi áp dụng nhãn tùy chỉnh để snapshot hiển thị đúng tên tab.
		TaskCore.STORE.setName(session.id, TaskCore.displayName(session));
		RunningTasks.publish(getApplicationContext());
		session.setLocked(pendingLock);
		pendingLock = false;
		pendingSlot = 0;
		pendingLabel = null;
		loadNet(session, session.slot);
		Session prev = Session.active();
		if (prev != null && prev != session) {
			detachSession(prev);
			if (prev.current != null && !gridMode) {
				prev.current.clearDisplayableView();
			}
		}
		Session.setActive(session);
		MicroLoader microLoader = new MicroLoader(this, appPath);
		session.microLoader = microLoader;
		if (!microLoader.init()) {
			session.remove();
			if (prev != null) {
				Session.setActive(prev);
			}
			Config.startApp(this, appName, appPath, true, arguments);
			if (tabs.isEmpty()) {
				finish();
			}
			return;
		}
		insertSorted(session);
		microLoader.applyConfiguration();
		VirtualKeyboard vk = ContextHolder.getVk();
		int orientation = microLoader.getOrientation();
		if (vk != null) {
			vk.setView(binding.overlayView);
			binding.overlayView.addLayer(vk);
			if (vk.isPhone()) {
				orientation = ORIENTATION_PORTRAIT;
			}
		}
		setOrientation(orientation);
		session.menuKey = microLoader.getMenuKeyCode();
		inputMethodManager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
		refreshTabBar();
		saveTabs();
		if (multiWin) {
			resyncMulti();
		} else if (gridMode) {
			rebuildGrid();
		}
		showInAppBubble();
		startWatchdog();
		try {
			loadMIDlet();
		} catch (Exception e) {
			e.printStackTrace();
			showErrorDialog(e.toString());
		}
	}

	// ------------------------------------------------------------ khôi phục tab

	private boolean restoring;

	private void saveTabs() {
		if (tabs.isEmpty() || restoring || exiting) {
			return;
		}
		org.json.JSONArray arr = new org.json.JSONArray();
		try {
			for (Session t : tabs) {
				org.json.JSONObject o = new org.json.JSONObject();
				o.put("n", t.appName == null ? "" : t.appName);
				o.put("p", t.appPath);
				o.put("s", slotOf(t));
				o.put("l", t.label == null ? "" : t.label);
				o.put("k", t.isLocked());
				arr.put(o);
			}
		} catch (org.json.JSONException ignored) {
		}
		PreferenceManager.getDefaultSharedPreferences(this).edit().putString("che779_tabs", arr.toString()).apply();
	}

	/** Sau khi game đầu của lần chạy đã khởi động: mở lại các tab khác của lần chạy trước. */
	private void restoreTabs(String firstPath) {
		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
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
			Session f = tabs.get(0);
			int sl = f0.optInt("s", 1);
			if (sl > 0 && sl != f.slot) {
				f.slot = sl;
				loadNet(f, sl);
			}
			String lb = f0.optString("l", "");
			if (!lb.isEmpty()) {
				f.label = lb;
			}
			f.setLocked(f0.optBoolean("k", false));
			refreshTabBar();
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
		uiHandler.postDelayed(new Runnable() {
			@Override
			public void run() {
				if (isFinishing() || k[0] >= rest.size()) {
					restoring = false;
					saveTabs();
					if (first != null && tabs.contains(first) && !gridMode) {
						activate(first);
					}
					return;
				}
				String[] g = rest.get(k[0]++);
				pendingSlot = Integer.parseInt(g[2]);
				pendingLabel = g[3];
				pendingLock = "true".equals(g[4]);
				addSession(g[0], g[1], null);
				uiHandler.postDelayed(this, 2500);
			}
		}, 2500);
	}

	// ------------------------------------------------------------ power modes

	private int powerMode;
	static final String[] POWER_NAMES = {"Bình thường", "Tiết kiệm pin", "Siêu tiết kiệm", "Headless (chạy ngầm, không vẽ)"};

	public int powerMode() {
		return powerMode;
	}

	private boolean prefPowerApplied;
	private boolean relayoutPending;

	/** Áp dụng chế độ pin / headless chọn trong Cài đặt, một lần cho mỗi activity. */
	private void applyPowerPrefs() {
		if (prefPowerApplied || Session.count() == 0) {
			return;
		}
		prefPowerApplied = true;
		MidletClock.setSpeedPercent(PreferenceManager.getDefaultSharedPreferences(this).getInt("game_speed_pct", 100));
		android.content.SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(this);
		int m = 0;
		try {
			m = Integer.parseInt(p.getString("pref_power_mode", "0"));
		} catch (NumberFormatException ignored) {
		}
		if (p.getBoolean("pref_headless", false)) {
			m = 3;
		}
		if (m > 0) {
			skipBack = true;
			applyPowerMode(m);
			skipBack = false;
		}
	}

	private boolean skipBack;

	public void applyPowerMode(int mode) {
		powerMode = mode;
		if (mode == 0) {
			for (Session t : Session.all()) {
				if (t.fpsBackup >= 0) {
					t.dc.fpsLimit = t.fpsBackup;
					t.fpsBackup = -1;
				}
			}
			Session.setTreo(0);
		} else {
			int fps = mode == 1 ? 20 : 8;
			for (Session t : Session.all()) {
				if (t.fpsBackup < 0) {
					t.fpsBackup = t.dc.fpsLimit;
				}
				if (mode != 3) {
					t.dc.fpsLimit = fps;
				}
			}
			Session.setTreo(mode == 3 ? 2 : 1);
		}
		if (mode == 3) {
			getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			if (!skipBack) {
				moveTaskToBack(true);
			}
		}
		BubbleService.refresh(getApplicationContext());
	}

	/** Dùng cho ô Cài đặt nhanh. */
	public void cyclePowerMode() {
		uiHandler.post(() -> applyPowerMode((powerMode + 1) % POWER_NAMES.length));
	}

	private void showPowerDialog() {
		new DialogGate.Builder(this)
				.setTitle("Chế độ pin")
				.setSingleChoiceItems(POWER_NAMES, powerMode, (d, w) -> {
					d.dismiss();
					applyPowerMode(w);
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	/** Gỡ các phần đang hiện của tab sắp xuống nền. */
	private void detachSession(Session s) {
		VirtualKeyboard vk = s.vk;
		if (vk != null) {
			binding.overlayView.removeLayer(vk);
		}
	}

	private void activate(Session next) {
		Session prev = Session.active();
		if (next == null || prev == next || !tabs.contains(next)) {
			return;
		}
		if (prev != null) {
			detachSession(prev);
		}
		Session.setActive(next);
		if (next.microLoader != null) {
			next.microLoader.applyDisplayConfiguration();
		}
		VirtualKeyboard vk = next.vk;
		int orientation = next.microLoader != null ? next.microLoader.getOrientation() : ORIENTATION_DEFAULT;
		if (vk != null) {
			vk.setView(binding.overlayView);
			binding.overlayView.addLayer(vk);
			if (vk.isPhone()) {
				orientation = ORIENTATION_PORTRAIT;
			}
		}
		setOrientation(orientation);
		ViewHandler.postEvent(new SetCurrentEvent(prev != null ? prev.current : null, next.current));
		refreshTabBar();
		MidletThread.resumeApp();
	}

	/** Chiều cao thanh tab; lớp phủ (bàn phím ảo) cũng phải dịch xuống theo. */
	private int tabBarHeight() {
		return tabBar == null ? 0 : tabBar.heightPx();
	}

	private void refreshTabBar() {
		if (tabBar != null) {
			tabBar.setGrid(gridMode);
			tabBar.update(tabs, Session.active());
		}
	}

	private void cloneFirstTab() {
		if (tabs.isEmpty()) {
			return;
		}
		Session first = tabs.get(0);
		addSession(first.appName, first.appPath, null);
	}

	private java.util.ArrayList<String> gameNames;
	private java.util.ArrayList<String> gamePaths;
	private long gameStamp = -1;
	private int gameCount = -1;

	/** Danh sách game để thêm tab. Có nhớ lại: chỉ quét lại khi thư mục game đổi (bấm + không phải đọc lại hết). */
	private synchronized void scanGames(java.util.List<String> names, java.util.List<String> paths) {
		File appsDir = new File(Config.getAppDir());
		long stamp = appsDir.lastModified();
		String[] list = appsDir.list();
		int count = list == null ? 0 : list.length;
		if (gameNames == null || stamp != gameStamp || count != gameCount) {
			java.util.ArrayList<String> n = new java.util.ArrayList<>();
			java.util.ArrayList<String> p = new java.util.ArrayList<>();
			if (list != null) {
				java.util.Arrays.sort(list);
				for (String folder : list) {
					File dir = new File(appsDir, folder);
					if (!new File(dir, Config.MIDLET_DEX_FILE).isFile()) {
						continue;
					}
					String title = folder;
					try {
						title = new ru.woesss.j2me.jar.Descriptor(
								new File(dir, Config.MIDLET_MANIFEST_FILE), false).getName();
					} catch (Exception ignored) {
					}
					n.add(title);
					p.add(dir.getAbsolutePath());
				}
			}
			gameNames = n;
			gamePaths = p;
			gameStamp = stamp;
			gameCount = count;
		}
		names.addAll(gameNames);
		paths.addAll(gamePaths);
	}

	private void pickGameForNewTab() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final java.util.ArrayList<String> names = new java.util.ArrayList<>();
		final java.util.ArrayList<String> paths = new java.util.ArrayList<>();
		scanGames(names, paths);
		new DialogGate.Builder(this)
				.setTitle("Chọn game mở ở tab mới")
				.setItems(names.toArray(new String[0]), (d, which) ->
						addSession(names.get(which), paths.get(which), null))
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void confirmCloseActive() {
		final Session s = Session.active();
		if (s == null) {
			return;
		}
		if (blockedByLock(s)) {
			return;
		}
		final int no = slotOf(s);
		new DialogGate.Builder(this)
				.setTitle(R.string.CONFIRMATION_REQUIRED)
				.setMessage("Đóng tab " + no + "?")
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					if (tabs.size() <= 1) {
						MidletThread.destroyApp();
					} else {
						userClose(s);
					}
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private android.content.Context dctx() {
		return floating ? new androidx.appcompat.view.ContextThemeWrapper(getApplicationContext(),
				androidx.appcompat.R.style.Theme_AppCompat_Light_Dialog_Alert) : this;
	}

	/** Hiện hộp thoại; đè lên ứng dụng khác (cửa sổ lớp phủ) khi game chạy trong cửa sổ nổi. */
	private void showDlg(AlertDialog.Builder b) {
		try {
			AlertDialog d = b.create();
			if (floating && d.getWindow() != null) {
				d.getWindow().setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2003);
			}
			DialogGate.present(d);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void showRestartDialog() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final Session act = Session.active();
		if (act == null || tabs.isEmpty()) {
			return;
		}
		final EditText input = new EditText(this);
		input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
		input.setHint("Số tab, vd 3 hoặc 1-6 hoặc 1,3,5 (trống = tab " + slotOf(act) + ")");
		showDlg(new DialogGate.Builder(dctx())
				.setTitle("Khởi động lại tab")
				.setMessage("Tab cũ thoát hẳn và ngắt mọi kết nối cũ, rồi mới mở lại game ở cùng số tab.")
				.setView(input)
				.setPositiveButton("Khởi động lại", (d, w) -> {
					String t = input.getText().toString().trim();
					java.util.ArrayList<Integer> nos = new java.util.ArrayList<>();
					if (t.isEmpty()) {
						nos.add(slotOf(act));
					} else {
						nos = parseSlots(t);
						if (nos == null) {
							Toast.makeText(this, "Nhập sai. Ví dụ: 3 hoặc 1-6 hoặc 1,3,5", Toast.LENGTH_SHORT).show();
							return;
						}
					}
					int found = 0;
					for (Session x : tabs) {
						if (nos.contains(slotOf(x))) {
							found++;
						}
					}
					if (found == 0) {
						Toast.makeText(this, "Không có tab " + t, Toast.LENGTH_SHORT).show();
						return;
					}
					restartBatch(nos);
				})
				.setNeutralButton("Đổi proxy", (d, w) -> showProxyDialog())
				.setNegativeButton(android.R.string.cancel, null)
				);
	}

	/**
	 * Kết thúc hẳn một tab rồi mở lại cùng game ở cùng số. Thứ tự: bỏ các
	 * kết nối cũ, yêu cầu game thoát, gỡ tab (dừng hàng đợi sự kiện và luồng), và chỉ
	 * sau đó mới khởi động phiên mới.
	 */
	private boolean restartSession(final Session s, boolean auto) {
		if (!tabs.contains(s) || s.restartAfter != null) {
			return false;
		}
		if (!auto && blockedByLock(s)) {
			return false;
		}
		final String name = s.appName;
		final String path = s.appPath;
		final int slotNo = slotOf(s);
		final String lbl = s.label;
		final boolean lk = s.isLocked();
		s.closeNet();
		s.restartAfter = () -> {
			pendingSlot = slotNo;
			pendingLabel = lbl;
			pendingLock = lk;
			addSession(name, path, null);
			Runnable n = batchNext;
			batchNext = null;
			if (n != null) {
				uiHandler.postDelayed(n, 1500); // đợt hàng loạt: chờ tab mới lên rồi mới sang tab kế
			}
		};
		Toast.makeText(this, "Đang khởi động lại tab " + slotNo + "…", Toast.LENGTH_SHORT).show();
		closeSession(s);
		// game phớt lờ yêu cầu thoát vẫn bị gỡ
		uiHandler.postDelayed(() -> {
			if (tabs.contains(s)) {
				removeSession(s);
			}
		}, 3500);
		return true;
	}

	/** Đóng tab theo yêu cầu người dùng: đi qua cổng lệnh để áp dụng khoá tab và chống đóng hai lần. */
	void userClose(Session s) {
		if (s == null) {
			return;
		}
		com.che779.core.CommandBus.Result r = TaskCore.BUS.send(com.che779.core.CommandType.CLOSE, s.id);
		if (r.denied()) {
			Toast.makeText(this, r.reason, Toast.LENGTH_SHORT).show();
		}
	}

	/** Yêu cầu game của tab thoát; tab biến mất khi game thoát. */
	void closeSession(Session s) {
		s.userClosing = true;
		MidletThread t = s.thread;
		if (t != null) {
			t.requestDestroy();
		} else {
			removeSession(s);
		}
	}

	/** Được gọi (từ bất kỳ luồng nào) khi game của một tab đã kết thúc. */
	public void removeSession(final Session s) {
		runOnUiThread(() -> {
			if (!tabs.contains(s)) {
				return;
			}
			int idx = tabs.indexOf(s);
			boolean wasActive = Session.active() == s;
			Session neighbour = null;
			if (tabs.size() > 1) {
				neighbour = tabs.get(idx > 0 ? idx - 1 : 1);
			}
			if (wasActive) {
				detachSession(s);
				Displayable old = s.current;
				if (old != null) {
					old.clearDisplayableView();
				}
				Session.setActive(null);
			}
			tabs.remove(s);
			s.remove();
			if (s.queue != null) {
				s.queue.stopProcessing();
			}
			if (s.thread != null) {
				s.thread.quitSession();
			}
			final Session dead = s;
			Runnable again0 = s.restartAfter;
			s.restartAfter = null;
			if (again0 == null && canAutoRestart(s) && useAutoBudget(s)) {
				// tab thoát ngoài ý muốn (game tự thoát/lỗi): tự mở lại, tối đa LIMIT_AUTO lần liên tiếp
				final String an = s.appName;
				final String ap = s.appPath;
				final String lb = s.label;
				final int sn = slotOf(s);
				final boolean lk = s.isLocked();
				again0 = () -> {
					pendingSlot = sn;
					pendingLabel = lb;
					pendingLock = lk;
					Toast.makeText(MicroActivity.this, "Tab " + sn + " thoát ngoài ý muốn: tự khởi động lại", Toast.LENGTH_SHORT).show();
					addSession(an, ap, null);
				};
			}
			final Runnable again = again0;
			new Thread(() -> {
				try {
					Thread.sleep(800);
				} catch (InterruptedException ignored) {
				}
				dead.killThreads();
				dead.release();
			}, "Che779-Cleanup").start();
			if (again != null) {
				// tab cũ đã hết hẳn (luồng đã ngắt, kết nối đã đóng): mở tab mới
				uiHandler.postDelayed(again, 1200);
			}
			saveTabs();
			if (tabs.isEmpty() && again == null) {
				// tab cuối bị đóng qua đường nhiều tab: không còn tab kề để hiện, nên thoát gọn
				// thay vì để khung trống trên màn hình
				hideKeypad();
				host().removeAllViews();
				MidletThread.finishApp();
				return;
			}
			if (gridMode) {
				if (!wasActive && s.current != null) {
					s.current.clearDisplayableView();
				}
				if (wasActive && neighbour != null) {
					Session.setActive(neighbour);
					attachVk(neighbour);
				}
				if (multiWin) {
					resyncMulti();
				} else {
					rebuildGrid();
				}
				refreshTabBar();
				return;
			}
			if (wasActive && neighbour != null) {
				Session.setActive(neighbour);
				neighbour.microLoader.applyDisplayConfiguration();
				VirtualKeyboard vk = neighbour.vk;
				if (vk != null) {
					vk.setView(binding.overlayView);
					binding.overlayView.addLayer(vk);
				}
				host().removeAllViews();
				ViewHandler.postEvent(new SetCurrentEvent(null, neighbour.current));
				MidletThread.resumeApp();
			}
			refreshTabBar();
		});
	}

	// ------------------------------------------------------------ proxy / IP redirect

	private SharedPreferences netPrefs() {
		// tiến trình game đọc cài đặt do tiến trình chính ghi (quản lý proxy ở Thiết lập)
		return getSharedPreferences(getPackageName() + "_preferences", MODE_MULTI_PROCESS);
	}

	private void loadNet(Session s, int tabNo) {
		SharedPreferences sp = netPrefs();
		ProxyStore.applyTo(sp, tabNo, s);
		s.net.redirects = sp.getString("che779_redirects", "");
	}

	private EditText multiLine(String text, String hint) {
		EditText e = new EditText(this);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
		e.setMinLines(5);
		e.setGravity(android.view.Gravity.TOP);
		e.setHint(hint);
		e.setText(text);
		return e;
	}

	private static final int REQ_PROXY_FILE = 7791;
	private java.util.function.Consumer<String> proxyFileCb;

	private ProxyUi.Host proxyHost() {
		return new ProxyUi.Host() {
			@Override
			public android.content.Context ctx() {
				return dctx();
			}

			@Override
			public AlertDialog show(AlertDialog.Builder b) {
				try {
					AlertDialog d = b.create();
					if (floating && d.getWindow() != null) {
						d.getWindow().setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2003);
					}
					DialogGate.present(d);
					return d;
				} catch (Exception e) {
					e.printStackTrace();
					return null;
				}
			}

			@Override
			public void pickFile(java.util.function.Consumer<String> onText) {
				proxyFileCb = onText;
				try {
					Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
					i.addCategory(Intent.CATEGORY_OPENABLE);
					i.setType("*/*");
					i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/*", "application/json", "text/csv",
							"application/csv", "application/octet-stream"});
					startActivityForResult(i, REQ_PROXY_FILE);
				} catch (Exception e) {
					Toast.makeText(MicroActivity.this,
							"Không mở được trình chọn file ở chế độ này, hãy dùng \"Dán văn bản\"",
							Toast.LENGTH_LONG).show();
				}
			}

			@Override
			public java.util.List<Session> tabs() {
				return tabs;
			}

			@Override
			public int slotOf(Session s) {
				return MicroActivity.this.slotOf(s);
			}

			@Override
			public Session active() {
				return Session.active();
			}

			@Override
			public SharedPreferences prefs() {
				return netPrefs();
			}

			@Override
			public void toast(String msg) {
				Toast.makeText(MicroActivity.this, msg, Toast.LENGTH_SHORT).show();
			}

			@Override
			public void redirect() {
				editRedirects();
			}
		};
	}

	/** Proxy: form đơn ở chế độ danh sách; bảng theo tab ở chế độ lưới và trong cửa sổ nổi. */
	private void showProxyDialog() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final Session cur = Session.active();
		if (cur == null) {
			return;
		}
		if (gridMode || floating) {
			ProxyUi.showTable(proxyHost());
		} else {
			ProxyUi.showForm(proxyHost(), cur, null);
		}
	}

	private void editRedirects() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final EditText input = multiLine(netPrefs().getString("che779_redirects", ""),
				"Mỗi dòng một luật: ip_cu[:port]=ip_moi[:port]\nVí dụ: game.example.com:19129=10.0.0.5:19129");
		showDlg(new DialogGate.Builder(dctx())
				.setTitle("Chuyển hướng IP")
				.setView(input)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					String text = input.getText().toString();
					netPrefs().edit().putString("che779_redirects", text).apply();
					for (Session t : tabs) {
						t.net.redirects = text;
					}
				})
				.setNegativeButton(android.R.string.cancel, null)
				);
	}

	/** Mở thêm game tốn RAM: báo cho người dùng còn bao nhiêu trước khi máy bị đuối. */
	private void warnIfLowRam() {
		if (tabs.isEmpty()) {
			return;
		}
		try {
			android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
			android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
			am.getMemoryInfo(mi);
			long mb = mi.availMem / (1024 * 1024);
			if (mb < 600 || mi.lowMemory) {
				Toast.makeText(this, "RAM trống còn " + mb + " MB, mở thêm tab có thể làm máy chậm hoặc văng game",
						Toast.LENGTH_LONG).show();
			}
		} catch (Exception ignored) {
		}
	}

	private void attachVk(Session s) {
		VirtualKeyboard vk = s.vk;
		if (vk != null && (!gridMode || gridVkOn)) {
			vk.setView(binding.overlayView);
			binding.overlayView.addLayer(vk);
		}
		binding.overlayView.setVisibility(true);
	}

	private void promptGrid() {
		if (tabs.isEmpty()) {
			return;
		}
		final EditText input = new EditText(this);
		input.setInputType(InputType.TYPE_CLASS_NUMBER);
		input.setText(String.valueOf(Math.max(2, tabs.size())));
		input.setSelectAllOnFocus(true);
		new DialogGate.Builder(this)
				.setTitle("Chế độ lưới: nhập số ô (N)")
				.setMessage("Thiếu ô nào sẽ tự mở thêm bản sao game của tab 1. Mỗi ô tốn thêm RAM.")
				.setView(input)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					int n = tabs.size();
					try {
						n = Integer.parseInt(input.getText().toString().trim());
					} catch (NumberFormatException ignored) {
					}
					startGrid(Math.max(1, Math.min(n, 36)));
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void startGrid(int n) {
		Session keep = Session.active();
		while (tabs.size() < n) {
			int before = tabs.size();
			cloneFirstTab();
			if (tabs.size() == before) {
				break;
			}
		}
		if (keep != null && keep != Session.active() && tabs.contains(keep)) {
			detachSession(Session.active());
			Session.setActive(keep);
		}
		enterGrid();
	}

	private void enterGrid() {
		gridMode = true;
		Session.grid = true;
		host().removeAllViews();
		GridPanel gp = new GridPanel(this, this::focusGrid);
		panels.clear();
		panelHost.clear();
		panelSessions.clear();
		panels.add(gp);
		panelHost.put(gp, host());
		panelSessions.put(gp, tabs);
		bottomBar.setGridMode(true, Session.syncKeys);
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
		LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) binding.toolbar.getLayoutParams();
		lp.height = 0;
		binding.toolbar.setLayoutParams(lp);
		Objects.requireNonNull(getSupportActionBar()).hide();
		hideSystemUI();
		binding.overlayView.setLocation(0, tabBarHeight());
		Session a = Session.active();
		if (a != null) {
			attachVk(a);
		}
		refreshTabBar();
		rebuildGrid();
		MidletThread.resumeApp();
	}

	/** Tùy chọn do màn hình cài đặt ghi (tiến trình khác): nạp lại tệp khi nó thay đổi. */
	@SuppressWarnings("deprecation")
	private boolean boolPref(String key, int defRes) {
		return getSharedPreferences(getPackageName() + "_preferences", MODE_MULTI_PROCESS)
				.getBoolean(key, getResources().getBoolean(defRes));
	}

	/** Rộng / cao của tab đầu tiên có màn hình game (0.75 khi chưa biết). */
	private float aspectOf() {
		for (Session t : tabs) {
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

	private View.OnLayoutChangeListener gridLayoutL;

	private void rebuildGrid() {
		host().post(() -> {
			if (!gridMode || panels.isEmpty()) {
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
					p.setFit(floating);
				}
				p.rebuild(panelSessions.get(p), Session.active(), h.getWidth(), h.getHeight());
			}
		});
	}

	private void focusGrid(Session s) {
		Session prev = Session.active();
		if (s == null || prev == s || !tabs.contains(s)) {
			return;
		}
		if (prev != null) {
			detachSession(prev);
		}
		Session.setActive(s);
		if (s.microLoader != null) {
			s.microLoader.applyDisplayConfiguration();
		}
		attachVk(s);
		for (GridPanel p : panels) {
			p.setActive(s);
		}
		Displayable d = s.current;
		if (d != null) {
			d.getDisplayableView().requestFocus();
		}
		refreshTabBar();
	}

	private void exitGrid() {
		if (!gridMode) {
			return;
		}
		hideKeypad();
		gridMode = false;
		Session.grid = false;
		if (Session.syncKeys) {
			// rời lưới: tắt đồng bộ để thao tác ở một tab không lan sang tab khác (vd. mua hàng)
			Session.syncKeys = false;
			Toast.makeText(this, "Đã tắt đồng bộ tab khi rời dạng lưới", Toast.LENGTH_SHORT).show();
		}
		Session act = Session.active();
		for (GridPanel p : panels) {
			p.detachAll();
		}
		host().removeAllViews();
		panels.clear();
		panelHost.clear();
		panelSessions.clear();
		bottomBar.setGridMode(false, false);
		for (Session o : tabs) {
			if (o != act) {
				if (o.current != null) {
					o.current.clearDisplayableView();
				}
				detachSession(o);
			}
		}
		if (act != null) {
			attachVk(act);
			// view cũ còn nằm trong ô lưới: xóa đi để dựng cái mới (sửa lỗi màn hình trắng)
			ViewHandler.postEvent(new SetCurrentEvent(act.current, act.current));
			showListKeypad();
		}
		refreshTabBar();
		MidletThread.resumeApp();
	}

	public void lockNightMode() {
		int current = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
		if (current == Configuration.UI_MODE_NIGHT_YES) {
			AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
		} else {
			AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
		}
	}

	private int sleepDelayMs() {
		try {
			String v = PreferenceManager.getDefaultSharedPreferences(this).getString("pref_auto_sleep_sec", "0");
			return Integer.parseInt(v.trim()) * 1000;
		} catch (Exception e) {
			return 0;
		}
	}

	private void resetSleepTimer() {
		uiHandler.removeCallbacks(sleepRunnable);
		int delay = sleepDelayMs();
		if (!sleeping && delay > 0 && visible && !floating) {
			uiHandler.postDelayed(sleepRunnable, delay);
		}
	}

	/** Màn hình đen, không vẽ: game vẫn chạy nhưng máy gần như không phải làm gì. */
	private void enterSleep() {
		if (sleeping || binding == null) {
			return;
		}
		sleeping = true;
		treoBeforeSleep = Session.treo;
		Session.setTreo(2);
		WindowManager.LayoutParams lp = getWindow().getAttributes();
		lp.screenBrightness = 0.01f;
		getWindow().setAttributes(lp);
		sleepView = new android.widget.TextView(this);
		sleepView.setBackgroundColor(0xFF000000);
		sleepView.setTextColor(0xFF6B7380);
		sleepView.setGravity(android.view.Gravity.CENTER);
		sleepView.setText("Ấn vào đây để trở lại game");
		sleepView.setOnClickListener(v -> wake());
		binding.midletFrame.addView(sleepView, new android.widget.FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
	}

	private void wake() {
		if (!sleeping) {
			return;
		}
		sleeping = false;
		if (sleepView != null && binding != null) {
			binding.midletFrame.removeView(sleepView);
		}
		sleepView = null;
		Session.setTreo(treoBeforeSleep);
		WindowManager.LayoutParams lp = getWindow().getAttributes();
		lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
		getWindow().setAttributes(lp);
		resetSleepTimer();
	}

	@Override
	public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
		if (!sleeping) {
			resetSleepTimer();
		}
		if (macro.isRecording()) {
			recordTouch(ev);
		}
		return super.dispatchTouchEvent(ev);
	}

	/** Ghi thao tác chạm trong khung game vào macro; bỏ qua chạm lên chính bảng macro. */
	private void recordTouch(android.view.MotionEvent ev) {
		try {
			if (ev.getPointerCount() != 1) {
				return;
			}
			int[] loc = new int[2];
			if (macroPanel != null && macroPanel.getParent() != null) {
				macroPanel.getLocationOnScreen(loc);
				if (ev.getRawX() >= loc[0] && ev.getRawX() <= loc[0] + macroPanel.getWidth()
						&& ev.getRawY() >= loc[1] && ev.getRawY() <= loc[1] + macroPanel.getHeight()) {
					return;
				}
			}
			Displayable d = cur();
			View v = d instanceof Canvas ? d.getDisplayableView() : null;
			if (v == null || v.getWidth() == 0 || v.getHeight() == 0) {
				return;
			}
			v.getLocationOnScreen(loc);
			float fx = (ev.getRawX() - loc[0]) / v.getWidth();
			float fy = (ev.getRawY() - loc[1]) / v.getHeight();
			if (fx < 0 || fx > 1 || fy < 0 || fy > 1) {
				return;
			}
			int a = ev.getActionMasked();
			macro.onTouch(a == android.view.MotionEvent.ACTION_DOWN ? 0
					: a == android.view.MotionEvent.ACTION_MOVE ? 2
					: a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL ? 1 : -1, fx, fy);
		} catch (Exception ignored) {
		}
	}

	/** Phát lại một thao tác chạm của macro vào màn hình game đang chọn. */
	void injectTouch(int action, float fx, float fy) {
		Displayable d = cur();
		View v = d instanceof Canvas ? d.getDisplayableView() : null;
		if (v == null || v.getWidth() == 0 || v.getHeight() == 0) {
			return;
		}
		long now = android.os.SystemClock.uptimeMillis();
		int act = action == 0 ? android.view.MotionEvent.ACTION_DOWN
				: action == 1 ? android.view.MotionEvent.ACTION_UP : android.view.MotionEvent.ACTION_MOVE;
		android.view.MotionEvent e = android.view.MotionEvent.obtain(now, now, act, fx * v.getWidth(), fy * v.getHeight(), 0);
		e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
		v.dispatchTouchEvent(e);
		e.recycle();
	}

	private boolean bubbleAllowed() {
		return !isFinishing() && !tabs.isEmpty()
				&& PreferenceManager.getDefaultSharedPreferences(this).getBoolean("pref_bubble_enabled", true)
				&& FloatingController.canDraw(this);
	}

	private ViewGroup host() {
		return floating ? FloatingController.get(this).host() : binding.displayableContainer;
	}

	private boolean multiWanted() {
		return tabs.size() >= 2 && PreferenceManager.getDefaultSharedPreferences(this).getBoolean("pref_multi_float", true);
	}

	/** Mỗi game một cửa sổ nổi riêng (tối đa 3; game thừa gộp lưới vào cửa sổ cuối). */
	private void enterMulti() {
		if (multiWin || tabs.size() < 2) {
			return;
		}
		multiWin = true;
		FloatingController.setMulti(true);
		preGrid = gridMode;
		if (!gridMode) {
			gridMode = true;
			Session.grid = true;
		}
		buildMultiWindows();
	}

	private void buildMultiWindows() {
		FloatingController main = FloatingController.get(this);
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
		int n = tabs.size();
		int cap = 3;
		try {
			cap = Math.max(2, Math.min(4, Integer.parseInt(
					PreferenceManager.getDefaultSharedPreferences(this).getString("pref_multi_float_max", "3"))));
		} catch (Exception ignored) {
		}
		int wins = Math.min(n, cap);
		if (n > cap) {
			android.widget.Toast.makeText(this, "Đã đủ " + cap + " cửa sổ nổi; " + (n - cap)
					+ " tab còn lại chạy nền, mở từ bong bóng hoặc thanh tab", android.widget.Toast.LENGTH_LONG).show();
		}
		java.util.LinkedHashMap<Integer, FloatingController.Callbacks> extras = new java.util.LinkedHashMap<>();
		for (int i = 0; i < wins; i++) {
			java.util.List<Session> sub = java.util.Collections.singletonList(tabs.get(i));
			FloatingController fc = i == 0 ? main : FloatingController.window(this, i);
			ViewGroup h = fc.host();
			GridPanel gp = new GridPanel(this, this::focusGrid);
			h.removeAllViews();
			h.addView(gp, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
			panels.add(gp);
			panelHost.put(gp, h);
			panelSessions.put(gp, sub);
			FloatingController.Callbacks cb = floatCallbacksFor(tabs.get(i));
			if (i == 0) {
				main.setCallbacks(cb);
			} else {
				extras.put(i, cb);
			}
			fc.setLabel(TaskCore.displayName(tabs.get(i)) + " · Tab " + slotOf(tabs.get(i)));
		}
		FloatingController.setExtras(extras);
		rebuildGrid();
	}

	/** Khi tab thêm hoặc bớt lúc đang nhiều cửa sổ: dựng lại các cửa sổ. */
	private void resyncMulti() {
		if (multiWin) {
			buildMultiWindows();
		}
	}

	/** Rời nhiều cửa sổ về một cửa sổ/màn hình: trả trạng thái lưới như trước khi vào. */
	private void leaveMultiState() {
		FloatingController.setExtras(new java.util.HashMap<>());
		Session act = Session.active();
		if (preGrid) {
			gridMode = false;
			enterGrid();
			return;
		}
		gridMode = false;
		Session.grid = false;
		for (Session o : tabs) {
			if (o != act) {
				if (o.current != null) {
					o.current.clearDisplayableView();
				}
				detachSession(o);
			}
		}
		if (act != null) {
			attachVk(act);
			ViewHandler.postEvent(new SetCurrentEvent(act.current, act.current));
		}
		refreshTabBar();
	}

	private FloatingController.Callbacks floatCallbacksFor(final Session s) {
		final FloatingController.Callbacks base = floatCallbacks();
		return (FloatingController.Callbacks) java.lang.reflect.Proxy.newProxyInstance(
				FloatingController.Callbacks.class.getClassLoader(),
				new Class<?>[]{FloatingController.Callbacks.class},
				(proxy, m, args) -> {
					if (tabs.contains(s) && Session.active() != s) {
						focusGrid(s);
					}
					try {
						return m.invoke(base, args);
					} catch (java.lang.reflect.InvocationTargetException e) {
						throw e.getCause();
					}
				});
	}

	private void updateFloatLabel() {
		if (multiWin) {
			return;
		}
		if (floating) {
			Session a = Session.active();
			FloatingController.get(this).setLabel(
					a == null ? "" : TaskCore.displayName(a) + " · Tab " + slotOf(a));
		}
	}

	private FloatingController.Callbacks floatCallbacks() {
		return new FloatingController.Callbacks() {
				@Override
				public void onCloseSession() {
					Session cur = Session.active();
					if (cur != null && !blockedByLock(cur)) {
						userClose(cur);
					}
				}

				@Override
				public void onDock() {
					Intent i = new Intent(getApplicationContext(), IsoSlots.activity(IsoSlots.current()));
					i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
					startActivity(i);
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
					Session a = Session.active();
					int n = 0;
					for (Session t : tabs) {
						if (t.sync) {
							n++;
						}
					}
					if (n < 2 && a != null) {
						n = 0;
						Session.autoGroup(tabs);
						for (Session t : tabs) {
							t.sync = t.syncGroup == a.syncGroup;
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
					sendKeys(codes, down);
				}
	
				@Override
				public void onStar() {
					Session a = Session.active();
					if (a != null && a.current instanceof Canvas) {
						final Canvas c = (Canvas) a.current;
						c.postKeyPressed(Canvas.KEY_STAR);
						ViewHandler.postDelayed(() -> c.postKeyReleased(Canvas.KEY_STAR), 80);
					}
				}
	
				@Override
				public void onHideLevel(int level) {
					try {
						android.app.ActivityManager am =
								(android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
						for (android.app.ActivityManager.AppTask t : am.getAppTasks()) {
							t.setExcludeFromRecents(level >= 1);
						}
					} catch (Exception ignored) {
					}
				}
	
				@Override
				public void onCycle(int delta) {
					if (tabs.size() < 2) {
						return;
					}
					int idx = tabs.indexOf(Session.active());
					Session next = tabs.get((idx + delta + tabs.size()) % tabs.size());
					if (gridMode) {
						focusGrid(next);
					} else {
						activate(next);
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
					showSyncDialog();
				}

				@Override
				public void onProxy() {
					showProxyDialog();
				}

				@Override
				public void onRestart() {
					showRestartDialog();
				}

				@Override
				public void onPickTab() {
					showTasksDialog();
				}

				@Override
				public void onMinimize() {
					startFloating(true);
					if (floating) {
						moveTaskToBack(true);
					}
				}
			};
	}

	/** Bong bóng hiện khi game đang trên màn hình (chạm để chuyển game vào cửa sổ nổi). */
	private void showInAppBubble() {
		if (binding == null || floating || tabs.isEmpty() || isFinishing()) {
			return;
		}
		applyPowerPrefs();
		android.content.SharedPreferences bp = PreferenceManager.getDefaultSharedPreferences(this);
		if (!bp.getBoolean("pref_bubble_enabled", true) || bp.getBoolean("pref_bubble_only_hang", false)) {
			return;
		}
		if (!FloatingController.canDraw(this)) {
			if (!bubblePermissionHinted) {
				bubblePermissionHinted = true;
				Toast.makeText(this, "Cấp quyền \"Hiển thị trên ứng dụng khác\" để hiện bong bóng khi vào game",
						Toast.LENGTH_LONG).show();
			}
			return;
		}
		FloatingController fc = FloatingController.get(this);
		if (!fc.isShowing()) {
			fc.showInApp(floatCallbacks());
		}
	}

	private boolean bubblePermissionHinted;

	/** Activity rời màn hình: game vẫn chạy trong bong bóng. */
	private void startFloating(boolean force) {
		boolean ok = force ? !isFinishing() && !tabs.isEmpty() && FloatingController.canDraw(this)
				: bubbleAllowed();
		if (floating || !ok || binding == null) {
			return;
		}
		floating = true;
		try {
			Intent svc = new Intent(this, IsoSlots.service(IsoSlots.current()));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				startForegroundService(svc);
			} else {
				startService(svc);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		FloatingController fc = FloatingController.get(this);
		android.view.View content = binding.displayableContainer.getChildCount() > 0
				? binding.displayableContainer.getChildAt(0) : null;
		binding.displayableContainer.removeAllViews();
		if (content != null) {
			fc.host().removeAllViews();
			fc.host().addView(content, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		}
		fc.show(floatCallbacks());
		if (gridMode && !multiWin && !panels.isEmpty()) {
			// đang ở dạng lưới: giữ nguyên lưới trong một cửa sổ nổi, không tách mỗi game một cửa sổ
			moveGridHost(fc.host());
			rebuildGrid();
			MidletThread.resumeApp();
		} else if (multiWanted()) {
			enterMulti();
			MidletThread.resumeApp();
		}
		updateFloatLabel();
	}

	/** Quay lại màn hình: đặt lại view game và ẩn bong bóng. */
	private boolean stopFloating() {
		if (!floating) {
			return false;
		}
		FloatingController fc = FloatingController.get(this);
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
		floating = false;
		binding.displayableContainer.removeAllViews();
		if (wasMulti) {
			content = null;
			leaveMultiState();
		}
		if (content != null) {
			binding.displayableContainer.addView(content, new android.widget.FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		}
		if (gridMode) {
			if (!wasMulti) {
				moveGridHost(binding.displayableContainer);
			}
			rebuildGrid();
		}
		return true;
	}

	/** Lưới được chuyển giữa màn hình và cửa sổ nổi: ô lưới và bộ nghe đổi cỡ phải theo khung mới. */
	private void moveGridHost(ViewGroup to) {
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

	@Override
	protected void onUserLeaveHint() {
		super.onUserLeaveHint();
		try {
			Intent svc = new Intent(this, IsoSlots.service(IsoSlots.current()));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				startForegroundService(svc);
			} else {
				startService(svc);
			}
		} catch (Exception ignored) {
		}
	}

	@Override
	protected void onStop() {
		Breadcrumbs.note(this, "MicroActivity onStop tabs=" + tabs.size() + " floating=" + floating);
		super.onStop();
		startFloating(false);
	}

	@Override
	public void onResume() {
		super.onResume();
		boolean wasFloating = stopFloating();
		if (wasFloating && !gridMode) {
			relayoutPending = true; // done once the window has focus and the system bars settled
		}
		showInAppBubble();
		if (powerMode == 3) {
			applyPowerMode(0);
			if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean(PREF_KEEP_SCREEN, false)) {
				getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			}
		}
		visible = true;
		refreshToolDock();
		TaskCore.setForeground(true);
		TaskCore.STORE.addListener(pauseListener);
		updatePauseCover();
		resetSleepTimer();
		MidletThread.resumeApp();
		uiHandler.postDelayed(this::autoShowKeypad, 600);
	}

	@Override
	public void onTrimMemory(int level) {
		super.onTrimMemory(level);
		Breadcrumbs.note(this, "onTrimMemory " + level);
	}

	@Override
	public void onLowMemory() {
		super.onLowMemory();
		Breadcrumbs.note(this, "onLowMemory");
	}

	@Override
	public void onPause() {
		Breadcrumbs.note(this, "MicroActivity onPause");
		visible = false;
		if (!floating) {
			TaskCore.setForeground(false);
		}
		TaskCore.STORE.removeListener(pauseListener);
		Che779Backup.saveAsync(this);
		uiHandler.removeCallbacks(sleepRunnable);
		hideSoftInput();
		if (!floating && !bubbleAllowed()) {
			MidletThread.pauseApp();
		}
		super.onPause();
	}

	private void hideSoftInput() {
		if (inputMethodManager != null) {
			IBinder windowToken = binding.displayableContainer.getWindowToken();
			inputMethodManager.hideSoftInputFromWindow(windowToken, 0);
		}
	}

	@Override
	public void onWindowFocusChanged(boolean hasFocus) {
		super.onWindowFocusChanged(hasFocus);
		if (hasFocus && Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT &&
				cur() instanceof Canvas) {
			hideSystemUI();
		}
		if (hasFocus && relayoutPending) {
			relayoutPending = false;
			// thanh hệ thống bị ẩn/hiện sau onResume: dựng lại khi đã ổn định, rồi thêm một lần nữa cho chắc
			Runnable r = () -> {
				Session act = Session.active();
				if (!floating && !gridMode && act != null && act.current != null && binding != null) {
					ViewHandler.postEvent(new SetCurrentEvent(act.current, act.current));
				}
			};
			uiHandler.postDelayed(r, 350);
		}
	}

	@SuppressLint("SourceLockedOrientationActivity")
	private void setOrientation(int orientation) {
		switch (orientation) {
			case ORIENTATION_AUTO:
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
				break;
			case ORIENTATION_PORTRAIT:
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
				break;
			case ORIENTATION_LANDSCAPE:
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
				break;
			case ORIENTATION_DEFAULT:
			default:
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
				break;
		}
	}

	private void loadMIDlet() throws Exception {
		LinkedHashMap<String, String> midlets = loader().loadMIDletList();
		int size = midlets.size();
		String[] midletsNameArray = midlets.values().toArray(new String[0]);
		String[] midletsClassArray = midlets.keySet().toArray(new String[0]);
		if (size == 0) {
			throw new Exception("No MIDlets found");
		} else if (size == 1) {
			MidletThread.create(loader(), midletsClassArray[0]);
		} else {
			showMidletDialog(midletsNameArray, midletsClassArray);
		}
	}

	private void showMidletDialog(String[] names, final String[] classes) {
		AlertDialog.Builder builder = new DialogGate.Builder(this)
				.setTitle(R.string.select_dialog_title)
				.setItems(names, (d, n) -> {
					String clazz = classes[n];
					ErrorReporter errorReporter = ACRA.getErrorReporter();
					String report = errorReporter.getCustomData(Constants.KEY_APPCENTER_ATTACHMENT);
					StringBuilder sb = new StringBuilder();
					if (report != null) {
						sb.append(report).append("\n");
					}
					sb.append("Begin app: ").append(names[n]).append(", ").append(clazz);
					errorReporter.putCustomData(Constants.KEY_APPCENTER_ATTACHMENT, sb.toString());
					MidletThread.create(loader(), clazz);
					MidletThread.resumeApp();
				})
				.setOnCancelListener(d -> {
					d.dismiss();
					MidletThread.notifyDestroyed();
				});
		builder.show();
	}

	void showErrorDialog(String message) {
		AlertDialog.Builder builder = new DialogGate.Builder(this)
				.setIcon(android.R.drawable.ic_dialog_alert)
				.setTitle(R.string.error)
				.setMessage(message)
				.setPositiveButton(android.R.string.ok, (d, w) -> MidletThread.notifyDestroyed());
		builder.setOnCancelListener(dialogInterface -> MidletThread.notifyDestroyed());
		builder.show();
	}

	private int getToolBarHeight() {
		int[] attrs = new int[]{androidx.appcompat.R.attr.actionBarSize};
		TypedArray ta = obtainStyledAttributes(attrs);
		int toolBarHeight = ta.getDimensionPixelSize(0, -1);
		ta.recycle();
		return toolBarHeight;
	}

	private void hideSystemUI() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
			int flags = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
			if (!statusBarEnabled) {
				flags |= View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
						| View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN;
			}
			getWindow().getDecorView().setSystemUiVisibility(flags);
		} else if (!statusBarEnabled) {
			getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
					WindowManager.LayoutParams.FLAG_FULLSCREEN);
		}
	}

	private void showSystemUI() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
			getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
		} else {
			getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
		}
	}

	public void setCurrent(Displayable displayable) {
		Session s = Session.current();
		if (s == null) {
			return;
		}
		Displayable prev = s.current;
		s.current = displayable;
		Che779Diag.log("setCurrent " + (displayable == null ? "null" : displayable.getClass().getName()));
		if (gridMode) {
			final Session fs = s;
			ViewHandler.postEvent(() -> {
				if (prev != null && prev != displayable) {
					prev.clearDisplayableView();
				}
				boolean relayout = false;
				for (GridPanel p : panels) {
					p.show(fs);
					relayout |= p.needsRelayout(aspectOf());
				}
				if (relayout) {
					rebuildGrid();
				}
			});
		} else if (s == Session.active()) {
			ViewHandler.postEvent(new SetCurrentEvent(prev, displayable));
		}
	}

	public Displayable getCurrent() {
		return cur();
	}

	/** Game đang nằm trong cửa sổ nổi (activity không còn trên màn hình nhưng game vẫn hiện). */
	public boolean isFloatingShown() {
		return floating;
	}

	public boolean isVisible() {
		return visible;
	}

	// ------------------------------------------------------------ sync keys list

	private void showSyncDialog() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final java.util.List<Session> list = new java.util.ArrayList<>(tabs);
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
		LinearLayout box = new LinearLayout(dctx());
		box.setOrientation(LinearLayout.VERTICAL);
		int pad = (int) (16 * getResources().getDisplayMetrics().density);
		box.setPadding(pad, pad / 2, pad, 0);
		for (int i = 0; i < list.size(); i++) {
			final int idx = i;
			Session t = list.get(i);
			grp[i] = t.syncGroup;
			String nm = t.label != null && !t.label.isEmpty() ? " · " + t.label : "";
			final android.widget.TextView row = new android.widget.TextView(dctx());
			row.setTextSize(16);
			row.setPadding(0, pad / 2, 0, pad / 2);
			row.setText("Tab " + (i + 1) + nm + " — " + (t.appName == null ? "" : t.appName));
			final android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
			dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
			int sz = (int) (22 * getResources().getDisplayMetrics().density);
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
		showDlg(new DialogGate.Builder(dctx())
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
					if (bottomBar != null) {
						bottomBar.setSyncOn(Session.syncKeys);
					}
					if (tabBar != null) {
						tabBar.update(tabs, Session.active());
					}
					if (!ok) {
						Toast.makeText(this, "Cần ít nhất 2 tab cùng một màu để đồng bộ", Toast.LENGTH_SHORT).show();
					}
				})
				.setNeutralButton("Tắt đồng bộ", (d, w) -> {
					Session.syncKeys = false;
					for (Session t : list) {
						t.sync = false;
						t.syncGroup = 0;
					}
					if (tabBar != null) {
						tabBar.update(tabs, Session.active());
					}
					if (bottomBar != null) {
						bottomBar.setSyncOn(false);
					}
				})
				.setNegativeButton(android.R.string.cancel, null)
				);
	}

	// ------------------------------------------------------------ keypad popup (grid mode)

	private View keypad;
	private int keypadType;

	private void rebuildKeypad() {
		hideKeypad();
		if (gridMode) {
			showKeypad();
		} else {
			showListKeypad();
		}
	}

	/** Biểu tượng thanh dưới: mở bàn phím Nokia hoặc Android, hoặc đóng nếu đang mở. */
	private void openKeypad(int type) {
		keypadClosedByUser = false;
		if (keypad != null && keypadType == type) {
			closeKeypad();
			return;
		}
		KeypadFactory.setType(this, type);
		rebuildKeypad();
	}

	/** Đóng bàn phím; ở chế độ danh sách, bàn phím ảo J2ME hiện lại. */
	private void closeKeypad() {
		keypadClosedByUser = true;
		// J2ME VK stays hidden after a keypad was used (ghost-button fix)
		hideKeypad();
	}

	private KeypadView.Sink keypadSink() {
		return new KeypadView.Sink() {
			@Override
			public void key(int[] codes, boolean down) {
				sendKeys(codes, down);
			}

			@Override
			public void close() {
				closeKeypad();
			}
		};
	}

	/** Chế độ danh sách: bàn phím của ta vẽ đè lên bàn phím ảo J2ME (hỏng hoặc thiếu). */
	private void showListKeypad() {
		Session a = Session.active();
		hideKeypad();
		if (a == null || gridMode || binding == null) {
			return;
		}
		if (a.vk != null) {
			binding.overlayView.removeLayer(a.vk);
		}
		keypadType = KeypadFactory.type(this);
		keypad = KeypadFactory.create(this, keypadType, 44, 20, keypadSink(), this::rebuildKeypad);
		// gắn phía trên thanh dưới: khung game co lại thay vì bị bàn phím che
		binding.virtualDisplay.addView(keypad, Math.max(0, binding.virtualDisplay.getChildCount() - 1),
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
		if (bottomBar != null) {
			bottomBar.setKeypad(keypadType, true);
		}
	}

	/** Người dùng đã tự đóng bàn phím: không tự hiện lại cho tới khi họ mở. */
	private boolean keypadClosedByUser;

	/** Chế độ danh sách: tự hiện bàn phím Che779 khi vào game (trừ khi người dùng đã đóng). */
	private void autoShowKeypad() {
		autoShowKeypad(0);
	}

	private void autoShowKeypad(final int attempt) {
		if (keypad != null || gridMode || keypadClosedByUser || floating || binding == null) {
			return;
		}
		Session a = Session.active();
		if (a != null && a.current != null) {
			showListKeypad();
		} else if (attempt < 10) {
			// game chưa hiện xong: thử lại
			uiHandler.postDelayed(() -> autoShowKeypad(attempt + 1), 700);
		}
	}

	private void hideKeypad() {
		if (keypad != null) {
			try {
				if (keypad.getParent() instanceof ViewGroup) {
					((ViewGroup) keypad.getParent()).removeView(keypad);
				}
			} catch (Exception ignored) {
			}
			keypad = null;
		}
		if (bottomBar != null) {
			bottomBar.setKeypad(keypadType, false);
		}
	}

	/** Gửi mã phím J2ME (đường chéo là hai phím) tới tab đang chọn. */
	// ------------------------------------------------------------ macro phím

	private final MacroManager macro = new MacroManager(this);

	/** Menu Macro: lần đầu có cảnh báo cho game online, các lần sau vào thẳng. */
	private void showMacroDialog() {
		if (!macro.warned()) {
			showDlg(new DialogGate.Builder(dctx())
					.setTitle("Cảnh báo về macro")
					.setMessage("Dùng macro (tự động bấm phím) trong game online có thể vi phạm điều khoản của game "
							+ "và có thể bị khóa tài khoản. Bạn tự chịu trách nhiệm khi dùng. "
							+ "Macro chỉ ghi các phím bấm từ bàn phím Che779 và chạy cho tới khi bạn bấm Dừng.")
					.setPositiveButton("Tôi hiểu", (d, w) -> {
						macro.setWarned();
						showMacroMenu();
					})
					.setNegativeButton("Hủy", null));
			return;
		}
		showMacroMenu();
	}

	private MacroPanel macroPanel;
	private ToolDock toolDock;

	/** Hiện hoặc ẩn thanh công cụ nổi theo tuỳ chọn; thanh luôn còn đó dù đã đóng macro hay bộ nhớ. */
	private void refreshToolDock() {
		if (binding == null) {
			return;
		}
		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
		if (!sp.getBoolean(ToolDock.PREF_ON, true) || floating) {
			if (toolDock != null) {
				toolDock.detach();
			}
			return;
		}
		if (toolDock == null) {
			toolDock = new ToolDock(this, sp, new ToolDock.Host() {
				@Override
				public void macro() {
					showMacroMenu();
				}

				@Override
				public void memory() {
					if (!DialogGate.busy()) {
						MemoryEditorDialog.show(MicroActivity.this);
					}
				}

				@Override
				public void speed() {
					showSpeedDialog();
				}
			});
		}
		toolDock.attachTo((ViewGroup) binding.getRoot());
		toolDock.bringToFront();
	}

	/** Hiện (hoặc đưa lên trước) cửa sổ nổi nhỏ điều khiển macro. */
	private void showMacroMenu() {
		if (binding == null) {
			return;
		}
		if (macroPanel != null && macroPanel.getParent() != null) {
			macroPanel.refresh();
			return;
		}
		macroPanel = new MacroPanel(this, macro, new MacroPanel.Host() {
			@Override
			public int slot() {
				Session a = Session.active();
				return a == null ? -1 : a.slot;
			}

			@Override
			public void close() {
				macro.stop();
				if (macroPanel != null && macroPanel.getParent() instanceof ViewGroup) {
					((ViewGroup) macroPanel.getParent()).removeView(macroPanel);
				}
				macroPanel = null;
			}
		});
		android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
				android.view.Gravity.TOP | android.view.Gravity.END);
		int m = (int) (8 * getResources().getDisplayMetrics().density);
		lp.setMargins(m, m * 14, m, 0);
		((ViewGroup) binding.getRoot()).addView(macroPanel, lp);
	}

	void sendKeys(int[] codes, boolean down) {
		for (int c : codes) {
			macro.onKey(c, down);
			sendKey(c, down);
		}
	}

	/**
	 * Gõ từ bàn phím Che779 vào ô nhập đang được chọn (TextBox/TextField). Chỉ xử lý ký tự, xóa lùi và xuống dòng;
	 * mũi tên và OK vẫn đi theo đường phím điều hướng.
	 */
	private boolean typeIntoFocus(int code, boolean down) {
		View f = getCurrentFocus();
		if (!(f instanceof android.widget.EditText) || !(code >= 32 || code == -8 || code == 10)) {
			return false;
		}
		if (!down) {
			return true;
		}
		android.widget.EditText et = (android.widget.EditText) f;
		android.text.Editable e = et.getText();
		int s = Math.max(0, et.getSelectionStart());
		int t = Math.max(0, et.getSelectionEnd());
		int a = Math.min(s, t);
		int b = Math.max(s, t);
		if (code == -8) {
			if (a != b) {
				e.delete(a, b);
			} else if (a > 0) {
				e.delete(a - 1, a);
			}
		} else if (code == 10) {
			if ((et.getInputType() & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
				e.replace(a, b, "\n");
			} else {
				et.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
			}
		} else {
			e.replace(a, b, String.valueOf((char) code));
		}
		return true;
	}

	void sendKey(int code, boolean down) {
		if (typeIntoFocus(code, down)) {
			return;
		}
		Session a = Session.active();
		Displayable d = a == null ? null : a.current;
		if (d instanceof Canvas) {
			Canvas c = (Canvas) d;
			if (down) {
				c.postKeyPressed(code);
			} else {
				c.postKeyReleased(code);
			}
			return;
		}
		int android;
		switch (code) {
			case Canvas.KEY_UP: android = KeyEvent.KEYCODE_DPAD_UP; break;
			case Canvas.KEY_DOWN: android = KeyEvent.KEYCODE_DPAD_DOWN; break;
			case Canvas.KEY_LEFT: android = KeyEvent.KEYCODE_DPAD_LEFT; break;
			case Canvas.KEY_RIGHT: android = KeyEvent.KEYCODE_DPAD_RIGHT; break;
			case Canvas.KEY_FIRE: android = KeyEvent.KEYCODE_DPAD_CENTER; break;
			default: return;
		}
		getWindow().getDecorView().dispatchKeyEvent(new KeyEvent(
				down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, android));
	}

	private void showKeypad() {
		keypadType = KeypadFactory.type(this);
		keypad = KeypadFactory.create(this, keypadType, 40, 20, keypadSink(), this::rebuildKeypad);
		// gắn phía trên thanh dưới: lưới co lại thay vì bị che
		binding.virtualDisplay.addView(keypad, Math.max(0, binding.virtualDisplay.getChildCount() - 1),
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
		if (bottomBar != null) {
			bottomBar.setKeypad(keypadType, true);
		}
	}

	// ------------------------------------------------------------ exit

	private boolean exiting;

	/** Đóng mọi tab và kết thúc tiến trình (sau đó không tốn pin). */
	public void exitAll() {
		exiting = true;
		macro.stop();
		FloatingController.get(this).hide();
		hideSoftInput();
		hideKeypad();
		try {
			stopService(new Intent(this, IsoSlots.service(IsoSlots.current())));
		} catch (Exception ignored) {
		}
		for (Session t : new java.util.ArrayList<>(tabs)) {
			if (t.thread != null) {
				t.thread.requestDestroy();
			}
		}
		new Thread(() -> {
			try {
				Thread.sleep(2500);
			} catch (InterruptedException ignored) {
			}
			ExitReasons.markSelfQuit(getApplicationContext());
			android.os.Process.killProcess(android.os.Process.myPid());
		}, "Che779-ForceExit").start();
		finishAndRemoveTask();
	}

	/** Hộp "Rời khỏi game": về menu (game chạy nền), tạm dừng (chỉ game offline), đóng tab, hoặc thoát hết. */
	public void showExitConfirmation() {
		final Session cur = Session.active();
		final boolean many = tabs.size() > 1;
		final java.util.ArrayList<String[]> rows = new java.util.ArrayList<>();
		final java.util.ArrayList<Runnable> acts = new java.util.ArrayList<>();
		final java.util.ArrayList<Boolean> danger = new java.util.ArrayList<>();
		rows.add(new String[]{"Về menu, game vẫn chạy", "Giữ phiên ở nền. Quay lại bằng chip Phiên hoặc thông báo."});
		acts.add(() -> RunningTasks.goHome(this));
		danger.add(false);
		com.che779.core.SessionInfo info = cur == null ? null : TaskCore.STORE.get(cur.id);
		if (info != null && !info.online && (info.state == com.che779.core.SessionState.RUNNING
				|| info.state == com.che779.core.SessionState.BACKGROUND)) {
			rows.add(new String[]{"Tạm dừng rồi về menu", "Dừng giờ game (chỉ offline). Online không dừng được nên mục này bị ẩn."});
			acts.add(() -> {
				TaskCore.BUS.send(com.che779.core.CommandType.PAUSE, cur.id);
				RunningTasks.goHome(this);
			});
			danger.add(false);
		}
		rows.add(new String[]{many ? "Đóng tab này" : "Đóng game này",
				"Game được lưu dữ liệu rồi thoát." + (many ? " Các tab khác vẫn chạy." : "")});
		acts.add(() -> {
			if (!many) {
				showExitConfirmationSingle();
			} else if (cur != null && !blockedByLock(cur)) {
				userClose(cur);
			}
		});
		danger.add(true);
		if (many) {
			rows.add(new String[]{"Thoát hết " + tabs.size() + " tab", "Đóng toàn bộ game trong tiến trình này."});
			acts.add(this::exitAll);
			danger.add(true);
		}
		float d = getResources().getDisplayMetrics().density;
		LinearLayout box = new LinearLayout(this);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding((int) (18 * d), (int) (18 * d), (int) (18 * d), (int) (8 * d));
		android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
		bg.setColor(0xFF1B1F23);
		bg.setCornerRadius(22 * d);
		box.setBackground(bg);
		android.widget.TextView title = new android.widget.TextView(this);
		title.setText("Rời khỏi " + (cur == null ? "game" : TaskCore.displayName(cur)) + "?");
		title.setTextColor(0xFFD8DDE2);
		title.setTextSize(20);
		title.setTypeface(null, android.graphics.Typeface.BOLD);
		box.addView(title);
		android.widget.TextView sub = new android.widget.TextView(this);
		sub.setText(info == null ? "" : "Tab " + slotOf(cur) + " · " + (info.online ? "Online" : "Offline"));
		sub.setTextColor(0xFF8B949C);
		sub.setTextSize(13);
		sub.setPadding(0, (int) (2 * d), 0, (int) (10 * d));
		box.addView(sub);
		final AlertDialog[] dlg = new AlertDialog[1];
		for (int k = 0; k < rows.size(); k++) {
			final int idx = k;
			LinearLayout card = new LinearLayout(this);
			card.setOrientation(LinearLayout.VERTICAL);
			card.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
			android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
			cb.setColor(danger.get(k) ? 0xFF3B2A2B : 0xFF22272C);
			cb.setCornerRadius(16 * d);
			card.setBackground(cb);
			android.widget.TextView t1 = new android.widget.TextView(this);
			t1.setText(rows.get(k)[0]);
			t1.setTextColor(danger.get(k) ? 0xFFD49A9A : 0xFFD8DDE2);
			t1.setTextSize(16);
			t1.setTypeface(null, android.graphics.Typeface.BOLD);
			android.widget.TextView t2 = new android.widget.TextView(this);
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
		android.widget.TextView cancel = new android.widget.TextView(this);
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
		dlg[0] = new DialogGate.Builder(this).setView(box).show();
		if (dlg[0] != null && dlg[0].getWindow() != null) {
			dlg[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
		}
	}

	private android.view.View pauseCover;
	private final com.che779.core.SessionStore.Listener pauseListener = snap -> uiHandler.post(this::updatePauseCover);

	/** Màn "Đã tạm dừng" phủ lên tab đang chọn khi phiên ở trạng thái tạm dừng. */
	private void updatePauseCover() {
		if (binding == null) {
			return;
		}
		final Session a = Session.active();
		com.che779.core.SessionInfo i = a == null ? null : TaskCore.STORE.get(a.id);
		boolean show = i != null && i.state == com.che779.core.SessionState.SLEEPING;
		if (!show) {
			if (pauseCover != null) {
				binding.midletFrame.removeView(pauseCover);
				pauseCover = null;
			}
			return;
		}
		if (pauseCover != null) {
			return;
		}
		final android.widget.LinearLayout box = new android.widget.LinearLayout(this);
		box.setOrientation(android.widget.LinearLayout.VERTICAL);
		box.setGravity(android.view.Gravity.CENTER);
		box.setBackgroundColor(0xE6000000);
		box.setClickable(true);
		int pad = (int) (24 * getResources().getDisplayMetrics().density);
		box.setPadding(pad, pad, pad, pad);
		android.widget.TextView title = new android.widget.TextView(this);
		title.setText("Đã tạm dừng");
		title.setTextSize(20);
		title.setTextColor(getResources().getColor(R.color.tk_text));
		title.setGravity(android.view.Gravity.CENTER);
		box.addView(title);
		android.widget.TextView sub = new android.widget.TextView(this);
		sub.setText("Đồng hồ game đứng yên, tiếp tục sẽ không bị mất thời gian.");
		sub.setTextSize(13);
		sub.setTextColor(getResources().getColor(R.color.tk_dim));
		sub.setGravity(android.view.Gravity.CENTER);
		sub.setPadding(0, pad / 2, 0, pad);
		box.addView(sub);
		android.widget.TextView go = new android.widget.TextView(this);
		go.setText("Tiếp tục");
		go.setTextSize(15);
		go.setGravity(android.view.Gravity.CENTER);
		go.setTextColor(getResources().getColor(R.color.tk_on_accent));
		go.setBackgroundResource(R.drawable.tk_btn_accent);
		go.setMinHeight((int) (48 * getResources().getDisplayMetrics().density));
		go.setPadding(pad * 2, 0, pad * 2, 0);
		go.setOnClickListener(v -> TaskCore.BUS.send(com.che779.core.CommandType.RESUME, a.id));
		box.addView(go);
		android.widget.TextView home = new android.widget.TextView(this);
		home.setText("Về menu");
		home.setTextSize(14);
		home.setGravity(android.view.Gravity.CENTER);
		home.setTextColor(getResources().getColor(R.color.tk_accent));
		home.setPadding(pad, pad / 2, pad, pad / 2);
		home.setOnClickListener(v -> RunningTasks.goHome(this));
		box.addView(home);
		pauseCover = box;
		binding.midletFrame.addView(box, new android.widget.FrameLayout.LayoutParams(
				android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
	}

	public void showExitConfirmationSingle() {
		AlertDialog.Builder alertBuilder = new DialogGate.Builder(this);
		alertBuilder.setTitle(R.string.CONFIRMATION_REQUIRED)
				.setMessage(R.string.FORCE_CLOSE_CONFIRMATION)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					hideSoftInput();
					MidletThread.destroyApp();
				})
				.setNeutralButton(R.string.action_settings, (d, w) -> {
					hideSoftInput();
					Config.startApp(this, name(), Session.active().appPath, true);
					MidletThread.destroyApp();
				})
				.setNegativeButton(android.R.string.cancel, null);
		alertBuilder.show();
	}

	@Override
	public boolean dispatchKeyEvent(KeyEvent event) {
		if (event.getKeyCode() == KeyEvent.KEYCODE_MENU)
			if (cur() instanceof Canvas && binding.displayableContainer.dispatchKeyEvent(event)) {
				return true;
			} else if (event.getAction() == KeyEvent.ACTION_DOWN) {
				if (event.getRepeatCount() == 0) {
					event.startTracking();
					return true;
				} else if (event.isLongPress()) {
					return onKeyLongPress(event.getKeyCode(), event);
				}
			} else if (event.getAction() == KeyEvent.ACTION_UP) {
				return onKeyUp(event.getKeyCode(), event);
			}
		return super.dispatchKeyEvent(event);
	}

	@Override
	public void openOptionsMenu() {
		if (!actionBarEnabled &&
				Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && cur() instanceof Canvas) {
			showSystemUI();
		}
		super.openOptionsMenu();
	}

	@Override
	public boolean onKeyLongPress(int keyCode, KeyEvent event) {
		if (keyCode == menuKey() || keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_MENU) {
			showExitConfirmation();
			return true;
		}
		return super.onKeyLongPress(keyCode, event);
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_MENU) {
			return false;
		}
		return super.onKeyDown(keyCode, event);
	}

	@Override
	public boolean onKeyUp(int keyCode, KeyEvent event) {
		if ((keyCode == menuKey() || keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_MENU)
				&& (event.getFlags() & (KeyEvent.FLAG_LONG_PRESS | KeyEvent.FLAG_CANCELED)) == 0) {
			openOptionsMenu();
			return true;
		}
		return super.onKeyUp(keyCode, event);
	}

	@Override
	public void onBackPressed() {
		// Intentionally overridden by empty due to support for back-key remapping.
	}

	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		MenuInflater inflater = getMenuInflater();
		inflater.inflate(R.menu.midlet_displayable, menu);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			menu.findItem(R.id.action_lock_orientation).setVisible(true);
		}
		if (actionBarEnabled) {
			menu.findItem(R.id.action_ime_keyboard).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
			menu.findItem(R.id.action_take_screenshot).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
		}
		if (inputMethodManager == null) {
			menu.findItem(R.id.action_ime_keyboard).setVisible(false);
		}
		if (ContextHolder.getVk() == null) {
			menu.findItem(R.id.action_submenu_vk).setVisible(false);
		}
		return true;
	}

	@Override
	public boolean onPrepareOptionsMenu(Menu menu) {
		MenuItem lockItem = menu.findItem(R.id.action_lock_tab);
		if (lockItem != null) {
			Session cs = Session.active();
			lockItem.setTitle(cs != null && cs.isLocked() ? "Mở khóa tab" : "Khóa tab");
		}
		if (cur() instanceof Canvas) {
			menu.setGroupVisible(R.id.action_group_canvas, true);
			VirtualKeyboard vk = ContextHolder.getVk();
			if (vk != null) {
				boolean visible = vk.getLayoutEditMode() != VirtualKeyboard.LAYOUT_EOF;
				menu.findItem(R.id.action_layout_edit_finish).setVisible(visible);
			}
		} else {
			menu.setGroupVisible(R.id.action_group_canvas, false);
		}
		return true;
	}

	/** Chuyển game sang cửa sổ nổi; chưa có quyền hiển thị trên ứng dụng khác thì mở màn cấp quyền. */
	private void goFloating() {
		if (!FloatingController.canDraw(this)) {
			Toast.makeText(this, "Hãy cấp quyền \"Hiển thị trên ứng dụng khác\" rồi bấm lại nút bong bóng",
					Toast.LENGTH_LONG).show();
			if (Build.VERSION.SDK_INT >= 23) {
				startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
						Uri.parse("package:" + getPackageName())));
			}
			return;
		}
		startFloating(true);
		if (floating) {
			moveTaskToBack(true);
		}
	}

	/** Bảng nhanh: phiên, công cụ nhanh, khoá tab, cửa sổ nổi, rời game. */
	private void showQuickPanel() {
		if (DialogGate.busy()) {
			return;
		}
		final android.content.SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
		new QuickPanel(dctx(), new QuickPanel.Host() {
			@Override
			public java.util.List<Session> sessions() {
				return new java.util.ArrayList<>(tabs);
			}

			@Override
			public Session active() {
				return Session.active();
			}

			@Override
			public void select(Session s) {
				if (gridMode) {
					focusGrid(s);
				} else {
					activate(s);
				}
				updateFloatLabel();
			}

			@Override
			public void openSessionsPage() {
				RunningTasks.goHome(MicroActivity.this);
			}

			@Override
			public String speedText() {
				return sp.getInt("game_speed_pct", 100) + "%";
			}

			@Override
			public String powerText() {
				return powerMode >= 0 && powerMode < POWER_NAMES.length ? POWER_NAMES[powerMode].split(" \\(")[0] : "";
			}

			@Override
			public String syncText() {
				return Session.syncKeys ? "Bật" : "Tắt";
			}

			@Override
			public boolean keypadOpen(int type) {
				return keypad != null && keypadType == type;
			}

			@Override
			public boolean gridMode() {
				return gridMode;
			}

			@Override
			public boolean soundOn() {
				return !javax.microedition.media.GameAudio.muted();
			}

			@Override
			public void toggleSound() {
				javax.microedition.media.GameAudio.setMuted(!javax.microedition.media.GameAudio.muted());
			}

			@Override
			public boolean online() {
				Session a = Session.active();
				return a != null && a.isOnline();
			}

			@Override
			public void speed() {
				showSpeedDialog();
			}

			@Override
			public void screenshot() {
				takeScreenshot();
			}

			@Override
			public void power() {
				showPowerDialog();
			}

			@Override
			public void fps() {
				showLimitFpsDialog();
			}

			@Override
			public void keypad(int type) {
				openKeypad(type);
			}

			@Override
			public void sync() {
				showSyncDialog();
			}

			@Override
			public void macro() {
				showMacroDialog();
			}

			@Override
			public void memory() {
				MemoryEditorDialog.show(MicroActivity.this);
			}

			@Override
			public void proxy() {
				showProxyDialog();
			}

			@Override
			public void toggleGrid() {
				if (gridMode) {
					exitGrid();
				} else {
					promptGrid();
				}
			}

			@Override
			public void newTab() {
				cloneFirstTab();
			}

			@Override
			public void restart() {
				showRestartDialog();
			}

			@Override
			public void more() {
				openOptionsMenu();
			}

			@Override
			public void floatWindow() {
				goFloating();
			}

			@Override
			public void toggleLock() {
				MicroActivity.this.toggleLock();
			}

			@Override
			public void leave() {
				showExitConfirmation();
			}
		}, floating).show();
	}

	private void showTasksDialog() {
		if (DialogGate.busy()) {
			return;
		}
		final java.util.List<Session> list = new java.util.ArrayList<>(tabs);
		if (list.isEmpty()) {
			return;
		}
		Session act = Session.active();
		String[] names = new String[list.size()];
		for (int i = 0; i < names.length; i++) {
			Session t = list.get(i);
			String n = t.appName == null ? "" : t.appName;
			if (t.label != null && !t.label.isEmpty()) {
				n = t.label + " · " + n;
			}
			names[i] = (t == act ? "● " : "○ ") + "Tab " + slotOf(t) + " — " + n + "  ·  "
					+ RunningTasks.formatElapsed(Math.max(0, android.os.SystemClock.elapsedRealtime() - t.startedAt))
					+ (t.isLocked() ? "  🔒" : "");
		}
		showDlg(new DialogGate.Builder(dctx())
				.setTitle(getString(R.string.action_tasks) + " (" + names.length + ")")
				.setItems(names, (d, which) -> {
					if (gridMode) {
						focusGrid(list.get(which));
					} else {
						activate(list.get(which));
					}
					updateFloatLabel();
				})
				.setNeutralButton("Đóng tab đang chọn", (d, w) -> {
					Session cur = Session.active();
					userClose(Session.active());
				})
				.setNegativeButton("Đóng tất cả", (d, w) -> {
					com.che779.core.CommandBus.BulkResult br = TaskCore.BUS.closeAll();
					if (br.skippedLocked > 0) {
						Toast.makeText(MicroActivity.this, "Giữ lại " + br.skippedLocked + " tab đang khóa", Toast.LENGTH_SHORT).show();
					}
				}));
	}

	private void showSpeedDialog() {
		if (DialogGate.busy()) {
			return;
		}
		final android.content.SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
		Session a = Session.active();
		if (a != null && !SpeedSupport.supported(a.appPath)) {
			new DialogGate.Builder(dctx())
					.setTitle("Game này chưa hỗ trợ đổi tốc độ")
					.setMessage("Game được cài từ bản cũ nên mã chưa nối vào đồng hồ ảo, đổi tốc độ sẽ không có tác dụng. "
							+ "Vào Thư viện, nhấn giữ game, chọn \"Cài lại\" (dữ liệu game được giữ) rồi thử lại.")
					.setPositiveButton(android.R.string.ok, null)
					.show();
			return;
		}
		new SpeedSheet(dctx()).show(sp.getInt("game_speed_pct", 100), a != null && a.isOnline(), floating, pct -> {
			MidletClock.setSpeedPercent(pct);
			sp.edit().putInt("game_speed_pct", pct).apply();
		});
	}

	@Override
	public boolean onOptionsItemSelected(@NonNull MenuItem item) {
		int id = item.getItemId();
		if (id == R.id.action_memory) {
			MemoryEditorDialog.show(this);
		} else if (id == R.id.action_speed) {
			showSpeedDialog();
		} else if (id == R.id.action_home) {
			RunningTasks.goHome(this);
		} else if (id == R.id.action_tasks) {
			showTasksDialog();
		} else if (id == R.id.action_exit_midlet) {
			showExitConfirmation();
		} else if (id == R.id.action_lock_tab) {
			toggleLock();
		} else if (id == R.id.action_guide) {
			startActivity(new Intent(this, ru.playsoftware.j2meloader.GuideActivity.class));
		} else if (id == R.id.action_restart_tab) {
			showRestartDialog();
		} else if (id == R.id.action_proxy) {
			showProxyDialog();
		} else if (id == R.id.action_redirect) {
			editRedirects();
		} else if (id == R.id.action_macro) {
			showMacroDialog();
		} else if (id == R.id.action_power) {
			showPowerDialog();
		} else if (id == R.id.action_sleep_now) {
			enterSleep();
		} else if (id == R.id.action_save_log) {
			saveLog();
		} else if (id == R.id.action_lock_orientation) {
			if (item.isChecked()) {
				VirtualKeyboard vk = ContextHolder.getVk();
				int orientation = vk != null && vk.isPhone() ? ORIENTATION_PORTRAIT : loader().getOrientation();
				setOrientation(orientation);
				item.setChecked(false);
			} else {
				item.setChecked(true);
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
			}
		} else if (id == R.id.action_ime_keyboard) {
			inputMethodManager.toggleSoftInputFromWindow(binding.displayableContainer.getWindowToken(),
					InputMethodManager.SHOW_FORCED, 0);
		} else if (id == R.id.action_take_screenshot) {
			takeScreenshot();
		} else if (id == R.id.action_limit_fps) {
			showLimitFpsDialog();
		} else if (ContextHolder.getVk() != null) {
			// Handled only when virtual keyboard is enabled
			handleVkOptions(id);
		}
		return true;
	}

	private void handleVkOptions(int id) {
		VirtualKeyboard vk = ContextHolder.getVk();
		if (id == R.id.action_layout_edit_mode) {
			vk.setLayoutEditMode(VirtualKeyboard.LAYOUT_KEYS);
			Toast.makeText(this, R.string.layout_edit_mode, Toast.LENGTH_SHORT).show();
		} else if (id == R.id.action_layout_scale_mode) {
			vk.setLayoutEditMode(VirtualKeyboard.LAYOUT_SCALES);
			Toast.makeText(this, R.string.layout_scale_mode, Toast.LENGTH_SHORT).show();
		} else if (id == R.id.action_layout_edit_finish) {
			vk.setLayoutEditMode(VirtualKeyboard.LAYOUT_EOF);
			Toast.makeText(this, R.string.layout_edit_finished, Toast.LENGTH_SHORT).show();
			showSaveVkAlert(false);
		} else if (id == R.id.action_layout_switch) {
			showSetLayoutDialog();
		} else if (id == R.id.action_hide_buttons) {
			showHideButtonDialog();
		}
	}

	@SuppressLint("CheckResult")
	private void takeScreenshot() {
		loader().takeScreenshot((Canvas) cur(), new SingleObserver<String>() {
			@Override
			public void onSubscribe(@NonNull Disposable d) {
			}

			@Override
			public void onSuccess(@NonNull String s) {
				Toast.makeText(MicroActivity.this, getString(R.string.screenshot_saved)
						+ " " + s, Toast.LENGTH_LONG).show();
			}

			@Override
			public void onError(@NonNull Throwable e) {
				e.printStackTrace();
				Toast.makeText(MicroActivity.this, R.string.error, Toast.LENGTH_SHORT).show();
			}
		});
	}

	private void saveLog() {
		try {
			LogUtils.writeLog();
			Toast.makeText(this, R.string.log_saved, Toast.LENGTH_SHORT).show();
		} catch (IOException e) {
			e.printStackTrace();
			Toast.makeText(this, R.string.error, Toast.LENGTH_SHORT).show();
		}
	}

	private void showHideButtonDialog() {
		final VirtualKeyboard vk = ContextHolder.getVk();
		boolean[] states = vk.getKeysVisibility();
		boolean[] changed = states.clone();
		new DialogGate.Builder(this)
				.setTitle(R.string.hide_buttons)
				.setMultiChoiceItems(vk.getKeyNames(), changed, (dialog, which, isChecked) -> {})
				.setPositiveButton(android.R.string.ok, (dialog, which) -> {
					if (!Arrays.equals(states, changed)) {
						vk.setKeysVisibility(changed);
						showSaveVkAlert(true);
					}
				}).show();
	}

	private void showSaveVkAlert(boolean keepScreenPreferred) {
		AlertDialog.Builder builder = new DialogGate.Builder(this);
		builder.setTitle(R.string.CONFIRMATION_REQUIRED);
		builder.setMessage(R.string.pref_vk_save_alert);
		builder.setNegativeButton(android.R.string.no, null);
		AlertDialog dialog = builder.create();

		final VirtualKeyboard vk = ContextHolder.getVk();
		if (vk.isPhone()) {
			AppCompatCheckBox cb = new AppCompatCheckBox(this);
			cb.setText(R.string.opt_save_screen_params);
			cb.setChecked(keepScreenPreferred);

			TypedValue out = new TypedValue();
			getTheme().resolveAttribute(androidx.appcompat.R.attr.dialogPreferredPadding, out, true);
			int paddingH = getResources().getDimensionPixelOffset(out.resourceId);
			int paddingT = getResources().getDimensionPixelOffset(androidx.appcompat.R.dimen.abc_dialog_padding_top_material);
			dialog.setView(cb, paddingH, paddingT, paddingH, 0);

			dialog.setButton(dialog.BUTTON_POSITIVE, getText(android.R.string.yes), (d, w) -> {
				if (cb.isChecked()) {
					vk.saveScreenParams();
				}
				vk.onLayoutChanged(VirtualKeyboard.TYPE_CUSTOM);
			});
		} else {
			dialog.setButton(dialog.BUTTON_POSITIVE, getText(android.R.string.yes), (d, w) ->
					ContextHolder.getVk().onLayoutChanged(VirtualKeyboard.TYPE_CUSTOM));
		}
		DialogGate.present(dialog);
	}

	private void showSetLayoutDialog() {
		final VirtualKeyboard vk = ContextHolder.getVk();
		AlertDialog.Builder builder = new DialogGate.Builder(this)
				.setTitle(R.string.layout_switch)
				.setSingleChoiceItems(R.array.PREF_VK_TYPE_ENTRIES, vk.getLayout(), null)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					vk.setLayout(((AlertDialog) d).getListView().getCheckedItemPosition());
					if (vk.isPhone()) {
						setOrientation(ORIENTATION_PORTRAIT);
					} else {
						setOrientation(loader().getOrientation());
					}
				});
		builder.show();
	}

	private void showLimitFpsDialog() {
		EditText editText = new EditText(this);
		editText.setHint(R.string.unlimited);
		editText.setInputType(InputType.TYPE_CLASS_NUMBER);
		editText.setKeyListener(DigitsKeyListener.getInstance("0123456789"));
		editText.setMaxLines(1);
		editText.setSingleLine(true);
		float density = getResources().getDisplayMetrics().density;
		LinearLayout linearLayout = new LinearLayout(this);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		int margin = (int) (density * 20);
		params.setMargins(margin, 0, margin, 0);
		linearLayout.addView(editText, params);
		int paddingVertical = (int) (density * 16);
		int paddingHorizontal = (int) (density * 8);
		editText.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);
		new DialogGate.Builder(this)
				.setTitle(R.string.PREF_LIMIT_FPS)
				.setView(linearLayout)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					Editable text = editText.getText();
					int fps = 0;
					try {
						fps = TextUtils.isEmpty(text) ? 0 : Integer.parseInt(text.toString().trim());
					} catch (NumberFormatException ignored) {
					}
					loader().setLimitFps(fps);
				})
				.setNegativeButton(android.R.string.cancel, null)
				.setNeutralButton(R.string.reset, ((d, which) -> loader().setLimitFps(-1)))
				.show();
	}

	@Override
	public boolean onContextItemSelected(@NonNull MenuItem item) {
		if (cur() instanceof Form) {
			((Form) cur()).contextMenuItemSelected(item);
		} else if (cur() instanceof List) {
			AdapterContextMenuInfo info = (AdapterContextMenuInfo) item.getMenuInfo();
			((List) cur()).contextMenuItemSelected(item, info.position);
		}

		return super.onContextItemSelected(item);
	}

	public void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		if (requestCode == REQ_PROXY_FILE) {
			final java.util.function.Consumer<String> cb = proxyFileCb;
			proxyFileCb = null;
			if (resultCode == RESULT_OK && data != null && data.getData() != null && cb != null) {
				final android.net.Uri uri = data.getData();
				new Thread(() -> {
					String text = null;
					try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
						java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
						byte[] buf = new byte[8192];
						int n;
						while (in != null && (n = in.read(buf)) > 0 && bo.size() < (2 << 20)) {
							bo.write(buf, 0, n);
						}
						text = bo.toString("UTF-8");
					} catch (Exception e) {
						e.printStackTrace();
					}
					final String t = text;
					runOnUiThread(() -> {
						if (t == null) {
							Toast.makeText(this, "Không đọc được file", Toast.LENGTH_SHORT).show();
						} else {
							cb.accept(t);
						}
					});
				}, "proxy-import").start();
			}
			return;
		}
		ContextHolder.notifyOnActivityResult(requestCode, resultCode, data);
	}

	public String getAppName() {
		return name();
	}

	private class SetCurrentEvent extends SimpleEvent {
		private final Displayable current;
		private final Displayable next;

		private SetCurrentEvent(Displayable current, Displayable next) {
			this.current = current;
			this.next = next;
		}

		@Override
		public void process() {
			try {
				doProcess();
			} catch (RuntimeException e) {
				Che779Diag.error("SetCurrentEvent", e);
				throw e;
			}
		}

		private void doProcess() {
			closeOptionsMenu();
			if (current != null) {
				current.clearDisplayableView();
			}
			if (next instanceof Alert) {
				return;
			}
			host().removeAllViews();
			ActionBar actionBar = Objects.requireNonNull(getSupportActionBar());
			LinearLayout.LayoutParams layoutParams = (LinearLayout.LayoutParams) binding.toolbar.getLayoutParams();
			int toolbarHeight = 0;
			if (next instanceof Canvas) {
				hideSystemUI();
				if (!actionBarEnabled) {
					actionBar.hide();
				} else {
					final String title = next.getTitle();
					actionBar.setTitle(barTitle(title));
					toolbarHeight = (int) (getToolBarHeight() / 1.5);
					layoutParams.height = toolbarHeight;
				}
			} else {
				showSystemUI();
				actionBar.show();
				final String title = next != null ? next.getTitle() : null;
				actionBar.setTitle(barTitle(title));
				toolbarHeight = getToolBarHeight();
				layoutParams.height = toolbarHeight;
			}
			binding.overlayView.setLocation(0, toolbarHeight + tabBarHeight());
			binding.toolbar.setLayoutParams(layoutParams);
			invalidateOptionsMenu();
			if (next != null) {
				android.view.View dv = next.getDisplayableView();
				// view có thể còn nằm trong vùng nổi hoặc vùng chứa của activity đã hủy
				if (dv.getParent() instanceof ViewGroup) {
					((ViewGroup) dv.getParent()).removeView(dv);
				}
				host().addView(dv);
			}
		}
	}

	@Override
	protected void onDestroy() {
		Breadcrumbs.note(this, "MicroActivity onDestroy exiting=" + exiting + " finishing=" + isFinishing()
				+ " sessions=" + Session.count());
		if (memoryGuard != null) {
			memoryGuard.stop();
		}
		uiHandler.removeCallbacks(sleepRunnable);
		// Bị xóa khỏi danh sách gần đây khi game còn chạy: giữ game (cùng bong bóng và
		// notification) alive. Only the user's explicit exit (main menu / notification "Dừng") stops them.
		boolean keepAlive = !exiting && !isChangingConfigurations() && Session.count() > 0;
		if (keepAlive) {
			super.onDestroy();
			return;
		}
		FloatingController fcd = FloatingController.get(this);
		if (floating) {
			fcd.host().removeAllViews();
			floating = false;
		}
		fcd.hide();
		try {
			stopService(new Intent(this, IsoSlots.service(IsoSlots.current())));
		} catch (Exception ignored) {
		}
		binding = null;
		super.onDestroy();
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (requestCode == 1) {
			synchronized (LocationProviderImpl.permissionLock) {
				LocationProviderImpl.permissionLock.notify();
			}
			LocationProviderImpl.permissionResult = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
		}
	}
}
