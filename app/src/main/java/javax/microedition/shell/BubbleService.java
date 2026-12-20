/*
 *  Che779 Emulator - giữ tiến trình game sống khi game chạy (bong bóng và thông báo).
 *  The notification has two buttons: "Chế độ" (cycles the battery mode) and "Dừng" (stops the app),
 *  và hiện chế độ pin hiện tại trong nội dung.
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.preference.PreferenceManager;
import android.os.IBinder;
import android.os.Process;

import javax.microedition.util.ContextHolder;

import ru.playsoftware.j2meloader.R;

public class BubbleService extends Service {
	private static final String CHANNEL = "che779_bubble";
	private static int notifId() {
		return 779 + IsoSlots.current();
	}
	static final String ACTION_MODE = "com.che779.emulator.action.MODE";
	static final String ACTION_STOP = "com.che779.emulator.action.STOP";
	static final String ACTION_CLOSE = "com.che779.emulator.action.CLOSE_TASK";
	static final String ACTION_PAUSE = "com.che779.emulator.action.PAUSE_TASK";
	static final String ACTION_RESUME = "com.che779.emulator.action.RESUME_TASK";
	static final String ACTION_LOCK = "com.che779.emulator.action.LOCK_TASK";
	static final String ACTION_UNLOCK = "com.che779.emulator.action.UNLOCK_TASK";
	static final String ACTION_TIME = "com.che779.emulator.action.TIME";

	/** Thời điểm mở game đầu tiên (0 = chưa có game). */
	private static volatile long startedAt;
	private final Handler tick = new Handler(Looper.getMainLooper());
	private final Runnable tickTask = new Runnable() {
		@Override
		public void run() {
			refresh(BubbleService.this);
			tick.postDelayed(this, intervalMs(BubbleService.this));
		}
	};

	/** Notification update period: pref_notif_interval minutes (default 5). */
	private static long intervalMs(Context c) {
		int min = 5;
		try {
			min = Integer.parseInt(PreferenceManager.getDefaultSharedPreferences(c)
					.getString("pref_notif_interval", "5"));
		} catch (Exception ignored) {
		}
		return Math.max(1, Math.min(min, 180)) * 60000L;
	}

	/** Elapsed time as "45 phút", "2 giờ 5 phút" or "1 ngày 3 giờ". */
	static String formatElapsed(long ms) {
		long min = Math.max(0, ms) / 60000;
		if (min < 60) {
			return min + " phút";
		}
		long h = min / 60;
		if (h < 24) {
			return h + " giờ " + (min % 60) + " phút";
		}
		return (h / 24) + " ngày " + (h % 24) + " giờ";
	}

	private static String elapsedText() {
		if (startedAt == 0) {
			startedAt = SystemClock.elapsedRealtime();
		}
		return formatElapsed(SystemClock.elapsedRealtime() - startedAt);
	}

	/** Asks the game process to stop completely (used by the main menu "Thoát"). */
	public static void quitGames(Context c) {
		for (int slot = 0; slot <= IsoSlots.COUNT; slot++) {
			try {
				if (slot == 0 || IsoSlots.alive(c, slot)) {
					c.startService(new Intent(c, IsoSlots.service(slot)).setAction(ACTION_STOP));
				}
			} catch (Exception ignored) {
			}
		}
	}

	/** Vẽ lại thông báo (chế độ pin đã đổi). */
	static void refresh(Context c) {
		try {
			NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
			if (nm != null && Session.count() > 0) {
				nm.notify(notifId(), build(c, ContextHolder.getActivity() != null ? ContextHolder.getActivity().powerMode() : 0));
			}
		} catch (Exception ignored) {
		}
	}

	private static PendingIntent action(Context c, String action, int code) {
		Intent i = new Intent(c, IsoSlots.service(IsoSlots.current())).setAction(action);
		int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
		return PendingIntent.getService(c, code, i, flags);
	}

	@SuppressWarnings("deprecation")
	private static Notification build(Context c, int mode) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
			nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Che779",
					NotificationManager.IMPORTANCE_LOW));
		}
		Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
				? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
		String name = mode >= 0 && mode < MicroActivity.POWER_NAMES.length ? MicroActivity.POWER_NAMES[mode] : "?";
		String time = elapsedText();
		java.util.List<Session> live = new java.util.ArrayList<>(Session.all());
		java.util.Collections.sort(live, (x, y) -> Long.compare(x.startedAt, y.startedAt));
		String text = live.size() + " tác vụ đang chạy · Pin: " + name + " · " + time;
		Notification.InboxStyle inbox = new Notification.InboxStyle();
		for (Session t : live) {
			String n = t.label != null && !t.label.isEmpty() ? t.label : (t.appName == null ? "Tab " + t.slot : t.appName);
			inbox.addLine(n + "  ·  " + RunningTasks.formatElapsed(
					Math.max(0, android.os.SystemClock.elapsedRealtime() - t.startedAt)));
		}
		Intent home = new Intent(c, ru.playsoftware.j2meloader.MainActivity.class)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
		PendingIntent open = PendingIntent.getActivity(c, 9, home,
				PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
		b.setSmallIcon(R.mipmap.ic_launcher)
				.setContentTitle(live.size() + " phiên đang chạy")
				.setContentText(text)
				.setContentIntent(open)
				.setStyle(inbox.setSummaryText(text))
				.setOngoing(true)
				.addAction(R.mipmap.ic_launcher, "Mở menu", open)
				.addAction(R.mipmap.ic_launcher, "Chế độ pin", action(c, ACTION_MODE, 1))
				.addAction(R.mipmap.ic_launcher, "Dừng hết", action(c, ACTION_STOP, 2));
		return b.build();
	}

	private android.os.PowerManager.WakeLock lock;
	private boolean screenReceiver;
	private final android.content.BroadcastReceiver screenWatch = new android.content.BroadcastReceiver() {
		@Override
		public void onReceive(Context c, Intent i) {
			if (i != null && Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
				holdCpu(true);
			} else if (i != null && Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
				holdCpu(false);
			}
		}
	};

	/** Tắt màn hình: giữ CPU chạy để game nền không bị đứng. Bật lại màn hình thì thả ra. */
	private void holdCpu(boolean on) {
		try {
			if (on && lock == null) {
				android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
				if (pm != null) {
					lock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Che779:game");
					lock.setReferenceCounted(false);
					lock.acquire(6 * 60 * 60 * 1000L);
				}
			} else if (!on && lock != null) {
				if (lock.isHeld()) {
					lock.release();
				}
				lock = null;
			}
		} catch (RuntimeException ignored) {
		}
	}

	@Override
	public void onCreate() {
		super.onCreate();
		try {
			android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_SCREEN_OFF);
			f.addAction(Intent.ACTION_SCREEN_ON);
			registerReceiver(screenWatch, f);
			screenReceiver = true;
		} catch (RuntimeException ignored) {
		}
	}

	@Override
	public int onStartCommand(Intent intent, int flags, int startId) {
		String act = intent == null ? null : intent.getAction();
		if (ACTION_STOP.equals(act)) {
			stopApp();
			return START_NOT_STICKY;
		}
		if (ACTION_CLOSE.equals(act)) {
			closeOne(intent.getIntExtra("id", 0));
			return START_NOT_STICKY;
		}
		com.che779.core.CommandType cmd = commandOf(act);
		if (cmd != null) {
			runCommand(cmd, intent.getIntExtra("id", 0));
			return START_NOT_STICKY;
		}
		MicroActivity a = ContextHolder.getActivity();
		int mode = a == null ? 0 : a.powerMode();
		if (ACTION_MODE.equals(act) && a != null) {
			// hiện chế độ mới ngay; activity áp dụng trên luồng giao diện của nó
			mode = (mode + 1) % MicroActivity.POWER_NAMES.length;
			a.cyclePowerMode();
		}
		Breadcrumbs.note(this, "BubbleService start action=" + act + " sessions=" + Session.count());
		startForeground(notifId(), build(this, mode));
		tick.removeCallbacks(tickTask);
		tick.postDelayed(tickTask, intervalMs(this));
		return START_NOT_STICKY;
	}

	@Override
	public void onDestroy() {
		holdCpu(false);
		if (screenReceiver) {
			try {
				unregisterReceiver(screenWatch);
			} catch (RuntimeException ignored) {
			}
			screenReceiver = false;
		}
		tick.removeCallbacks(tickTask);
		startedAt = 0;
		super.onDestroy();
	}

	private static com.che779.core.CommandType commandOf(String act) {
		if (ACTION_PAUSE.equals(act)) {
			return com.che779.core.CommandType.PAUSE;
		}
		if (ACTION_RESUME.equals(act)) {
			return com.che779.core.CommandType.RESUME;
		}
		if (ACTION_LOCK.equals(act)) {
			return com.che779.core.CommandType.LOCK;
		}
		if (ACTION_UNLOCK.equals(act)) {
			return com.che779.core.CommandType.UNLOCK;
		}
		return null;
	}

	/** Tạm dừng, tiếp tục, khoá, mở khoá một tab từ màn hình chính, qua cổng lệnh; bị từ chối thì báo lý do. */
	private void runCommand(com.che779.core.CommandType type, int id) {
		com.che779.core.CommandBus.Result r = TaskCore.BUS.send(type, id);
		if (r.denied()) {
			android.widget.Toast.makeText(getApplicationContext(), r.reason, android.widget.Toast.LENGTH_SHORT).show();
		}
		RunningTasks.publish(getApplicationContext());
	}

	/** Đóng một tác vụ từ màn hình chính, qua cổng lệnh (tab khoá thì từ chối). Hết tab và không còn activity thì dừng tiến trình. */
	private void closeOne(final int id) {
		com.che779.core.CommandBus.Result r = TaskCore.BUS.send(com.che779.core.CommandType.CLOSE, id);
		if (r.denied()) {
			android.widget.Toast.makeText(getApplicationContext(), r.reason, android.widget.Toast.LENGTH_SHORT).show();
		}
		RunningTasks.publish(getApplicationContext());
		tick.postDelayed(() -> {
			RunningTasks.publish(getApplicationContext());
			if (Session.count() == 0 && ContextHolder.getActivity() == null) {
				stopApp();
			}
		}, 3500);
	}

	private void stopApp() {
		tick.removeCallbacks(tickTask);
		startedAt = 0;
		MicroActivity a = ContextHolder.getActivity();
		try {
			stopForeground(true);
		} catch (Exception ignored) {
		}
		if (a != null) {
			a.exitAll();
		} else {
			stopSelf();
			ExitReasons.markSelfQuit(getApplicationContext());
		Process.killProcess(Process.myPid());
		}
	}

	@Override
	public IBinder onBind(Intent intent) {
		return null;
	}
}
