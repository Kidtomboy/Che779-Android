/*
 *  Che779 Emulator - lõi đa phiên (nhiều tab chạy song song).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import java.util.concurrent.ConcurrentHashMap;

import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.event.EventQueue;
import javax.microedition.lcdui.keyboard.VirtualKeyboard;

/**
 * Một game đang chạy ("tab"). Mọi thứ từng là biến static toàn tiến trình trong
 * engine (màn hình, hàng đợi sự kiện, bàn phím ảo, luồng midlet) nay nằm ở đây, và được
 * found through {@link #current()}.
 * <p>
 * Luồng do game tạo ra kế thừa phiên của nó, nên mã engine chạy trên các luồng đó tìm
 * đúng tab. Luồng giao diện Android không có phiên riêng và dùng
 * {@link #active()}, tab đang ở phía trước.
 */
public final class Session {
	private static final InheritableThreadLocal<Session> CURRENT = new InheritableThreadLocal<>();
	private static final ConcurrentHashMap<Integer, Session> ALL = new ConcurrentHashMap<>();
	private static volatile Session active;
	private static int nextId = 1;

	/** Chế độ lưới: chép phím của tab đang chọn sang các tab khác. */
	public static volatile boolean syncKeys;
	/** True khi các tab hiện cạnh nhau. */
	public static volatile boolean grid;

	/** "Treo" render mode: 0 = draw, 1 = 20 FPS, 2 = no drawing (games keep running). */
	public static volatile int treo;

	public static void setTreo(int mode) {
		treo = mode;
		for (Session s : ALL.values()) {
			TaskCore.STORE.transition(s.id, mode == 0 ? com.che779.core.SessionState.RUNNING : com.che779.core.SessionState.TREO);
			javax.microedition.lcdui.Displayable d = s.current;
			if (d instanceof javax.microedition.lcdui.Canvas) {
				((javax.microedition.lcdui.Canvas) d).repaint();
			}
		}
	}

	public final int id;
	public final String appPath;
	public final DisplayConfig dc = new DisplayConfig();
	/** Proxy / chuyển hướng IP của tab này. */
	public final NetConfig net = new NetConfig();
	public volatile Display display;
	public volatile EventQueue queue;
	public volatile VirtualKeyboard vk;
	volatile MidletThread thread;
	// tài nguyên theo từng game (trước đây là static trong AppClassLoader)
	public volatile String dataDir;
	public volatile String dataSuffix = "";
	volatile java.io.File oldResDir;
	volatile net.lingala.zip4j.ZipFile resZip;
	volatile AppClassLoader classLoader;
	public volatile java.util.Map<String, String> props;
	// trạng thái giao diện theo từng game (trước đây là trường của MicroActivity)
	volatile MicroLoader microLoader;
	public volatile String appName;
	/** Tên tab do người dùng đặt (null = hiện số tab). */
	public volatile String label;
	/** Giá trị lúc phiên bị gỡ (kho đã xoá phiên, nhưng mã khôi phục tab vẫn cần biết). */
	private volatile boolean removedLocked;
	private volatile boolean removedOnline;

	/** Tab đang khoá: không đóng nhầm. Nguồn sự thật nằm ở {@link TaskCore#STORE}. */
	public boolean isLocked() {
		com.che779.core.SessionInfo i = TaskCore.STORE.get(id);
		return i != null ? i.locked : removedLocked;
	}

	public void setLocked(boolean v) {
		TaskCore.STORE.setLocked(id, v);
	}

	/** Game đã mở kết nối mạng: khoá sửa bộ nhớ và tạm dừng. */
	public boolean isOnline() {
		com.che779.core.SessionInfo i = TaskCore.STORE.get(id);
		return i != null ? i.online : removedOnline;
	}

	public void markOnline() {
		TaskCore.STORE.setOnline(id, true);
	}
	/** True khi tab này tham gia đồng bộ phím (chế độ lưới). */
	public volatile boolean sync;
	/** Nhóm đồng bộ phím (0 = không đồng bộ; 1..6 = số nhóm, mỗi nhóm một màu). */
	public volatile int syncGroup;

	/** Màu của từng nhóm (chỉ số 0 = không đồng bộ). */
	public static final int[] GROUP_COLORS = {0xFF9E9E9E, 0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFB8C00, 0xFF8E24AA, 0xFF00ACC1};

	/** Chia nhóm tự động theo game: các tab cùng game vào cùng một nhóm. */
	public static void autoGroup(java.util.List<Session> list) {
		java.util.List<String> apps = new java.util.ArrayList<>();
		for (Session t : list) {
			String k = t.appPath == null ? "" : t.appPath;
			int i = apps.indexOf(k);
			if (i < 0) {
				apps.add(k);
				i = apps.size() - 1;
			}
			t.syncGroup = Math.min(i + 1, GROUP_COLORS.length - 1);
		}
	}
	/** Số tab cố định (từ 1); số đã đóng sẽ được tab mới kế tiếp dùng lại. */
	public volatile int slot;
	/** Tên các lớp game do tab này nạp (dùng để tìm các luồng của nó khi đóng). */
	public final java.util.Set<String> classes = java.util.concurrent.ConcurrentHashMap.newKeySet();
	/** Giới hạn fps trước khi chế độ pin đổi nó (-1 = chưa đổi). */
	public volatile int fpsBackup = -1;
	/** Hạn mức dump luồng chẩn đoán của tab này (tránh bản đồ theo tab ở cấp tiến trình). */
	final java.util.concurrent.atomic.AtomicInteger diagnosticDumps = new java.util.concurrent.atomic.AtomicInteger();

	/** Chạy khi tab này đã bị gỡ (dùng để mở lại: "khởi động lại tab"). */
	volatile Runnable restartAfter;
	/** Người dùng chủ động đóng/khởi động lại (khác với game tự thoát hoặc bị treo). */
	public volatile boolean userClosing;
	/** Lúc tab được tạo (để biết tab đã chạy ổn định chưa). */
	public final long startedAt = android.os.SystemClock.elapsedRealtime();
	/** Socket và kết nối HTTP do game của tab này mở, để khi khởi động lại có thể đóng hết. */
	private final java.util.Set<Object> connections =
			java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Object, Boolean>()));

	/** Ghi nhớ một kết nối của tab này (giữ bằng tham chiếu yếu). */
	public void track(Object connection) {
		if (connection != null) {
			connections.add(connection);
		}
	}

	/** Đóng mọi kết nối tab này đã mở, để không socket cũ nào sống lâu hơn tab. */
	public void closeNet() {
		Object[] all;
		synchronized (connections) {
			all = connections.toArray();
			connections.clear();
		}
		for (Object o : all) {
			try {
				if (o instanceof java.net.Socket) {
					((java.net.Socket) o).close();
				} else if (o instanceof java.net.HttpURLConnection) {
					((java.net.HttpURLConnection) o).disconnect();
				} else if (o instanceof java.io.Closeable) {
					((java.io.Closeable) o).close();
				}
			} catch (Throwable ignored) {
			}
		}
	}

	/** Giải phóng những gì tab đã đóng còn giữ: kết nối và kho tài nguyên. */
	void release() {
		closeNet();
		try {
			net.lingala.zip4j.ZipFile z = resZip;
			if (z != null) {
				z.close();
			}
		} catch (Throwable ignored) {
		}
	}

	/**
	 * Ngắt mọi luồng đang chạy mã của game thuộc tab này. Luồng được nhận ra theo bộ nạp lớp riêng của phiên;
	 * chỉ khi luồng chưa mang bộ nạp lớp nào mới dò theo tên lớp trong stack.
	 */
	public void killThreads() {
		try {
			for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
				Thread t = e.getKey();
				if (t == Thread.currentThread() || t.isDaemon() && t.getName().startsWith("Che779")) {
					continue;
				}
				ClassLoader cl = t.getContextClassLoader();
				if (cl instanceof AppClassLoader) {
					// luồng đã mang bộ nạp lớp của một phiên: chỉ ngắt nếu đúng phiên này
					if ((Object) cl == (Object) classLoader) {
						t.interrupt();
					}
					continue;
				}
				for (StackTraceElement el : e.getValue()) {
					if (classes.contains(el.getClassName())) {
						t.interrupt();
						break;
					}
				}
			}
		} catch (Throwable ignored) {
		}
	}
	public volatile javax.microedition.lcdui.Displayable current;
	public volatile int menuKey;
	public volatile boolean multiTouch;
	public volatile String pointerNumber;

	private Session(int id, String appPath) {
		this.id = id;
		this.appPath = appPath;
	}

	/** Tạo phiên và hàng đợi sự kiện của nó; luồng hàng đợi kế thừa phiên mới. */
	public static synchronized Session create(String appPath, String dataSuffix) {
		Session s = new Session(nextId++, appPath);
		s.dataSuffix = dataSuffix == null ? "" : dataSuffix;
		Session prev = CURRENT.get();
		CURRENT.set(s);
		// Đăng ký trước khi khởi động luồng sự kiện để không có cửa sổ phiên
		// tồn tại trong engine nhưng chưa xuất hiện trong kho trạng thái trung tâm.
		TaskCore.STORE.add(s.id, "", appPath, s.startedAt);
		ALL.put(s.id, s);
		if (active == null) {
			active = s;
		}
		try {
			s.queue = new EventQueue();
			s.queue.startProcessing();
			return s;
		} catch (RuntimeException e) {
			if (s.queue != null) {
				s.queue.stopProcessing();
			}
			ALL.remove(s.id, s);
			TaskCore.STORE.remove(s.id);
			if (active == s) {
				active = null;
			}
			throw e;
		} catch (Error e) {
			if (s.queue != null) {
				s.queue.stopProcessing();
			}
			ALL.remove(s.id, s);
			TaskCore.STORE.remove(s.id);
			if (active == s) {
				active = null;
			}
			throw e;
		} finally {
			CURRENT.set(prev);
		}
	}

	private final Object pauseLock = new Object();
	private volatile boolean paused;
	private long pausedAtNanos;
	private long pausedGuestNanos;

	/** Tạm dừng thật: đồng hồ game của phiên này đứng yên và các luồng game chờ ở lần sleep/wait kế tiếp. */
	public void setPaused(boolean v) {
		synchronized (pauseLock) {
			if (paused == v) {
				return;
			}
			long now = System.nanoTime();
			if (v) {
				pausedAtNanos = now;
			} else {
				pausedGuestNanos += (long) ((now - pausedAtNanos) * MidletClock.getSpeed());
				pauseLock.notifyAll();
			}
			paused = v;
		}
	}

	public boolean isPaused() {
		return paused;
	}

	/** Tổng thời gian game đã đứng yên, tính theo đồng hồ game (ns). */
	long pausedGuestNanos() {
		synchronized (pauseLock) {
			return pausedGuestNanos + (paused ? (long) ((System.nanoTime() - pausedAtNanos) * MidletClock.getSpeed()) : 0L);
		}
	}

	/** Chặn luồng gọi cho đến khi hết tạm dừng. Không bao giờ chặn luồng giao diện. */
	void awaitResume() throws InterruptedException {
		if (!paused || android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
			return;
		}
		synchronized (pauseLock) {
			while (paused) {
				pauseLock.wait();
			}
		}
	}

	/** Phiên gắn với luồng gọi, không lấy phiên đang hiện thay thế. */
	static Session bound() {
		return CURRENT.get();
	}

	/** Gắn luồng gọi (và mọi luồng nó tạo sau này) vào phiên này. */
	public void bindCurrentThread() {
		CURRENT.set(this);
	}

	public static Session current() {
		Session s = CURRENT.get();
		return s != null ? s : active;
	}

	public static Session active() {
		return active;
	}

	public static void setActive(Session s) {
		active = s;
	}

	public static Session get(int id) {
		return ALL.get(id);
	}

	public static void clearAll() {
		TaskCore.STORE.clear();
		ALL.clear();
		active = null;
	}

	public static java.util.Collection<Session> all() {
		return ALL.values();
	}

	public static int count() {
		return ALL.size();
	}

	public void remove() {
		setPaused(false);
		com.che779.core.SessionInfo info = TaskCore.STORE.get(id);
		if (info != null) {
			removedLocked = info.locked;
			removedOnline = info.online;
			if (info.state != com.che779.core.SessionState.CLOSING) {
				TaskCore.STORE.transition(id, com.che779.core.SessionState.CLOSING);
			}
			TaskCore.STORE.transition(id, com.che779.core.SessionState.CLOSED);
			TaskCore.STORE.remove(id);
		}
		ALL.remove(id);
		SnapshotHelper.takeAsync(this, "dong-tab");
		RunningTasks.publish(javax.microedition.util.ContextHolder.getAppContext());
		if (active == this) {
			active = null;
			for (Session o : ALL.values()) {
				active = o;
				break;
			}
		}
	}
}
