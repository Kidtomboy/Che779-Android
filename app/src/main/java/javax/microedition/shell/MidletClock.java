package javax.microedition.shell;

/**
 * Đồng hồ ảo của game: thời gian game trôi nhanh hoặc chậm theo hệ số tốc độ.
 * Mã game được chuyển đổi sẽ gọi vào đây thay cho System.currentTimeMillis,
 * System.nanoTime và Thread.sleep.
 */
public final class MidletClock {
	private static final Object LOCK = new Object();
	private static volatile double speed = 1.0;
	private static long realAnchorNanos = System.nanoTime();
	private static long guestAnchorNanos = realAnchorNanos;
	private static long wallAnchorMillis = System.currentTimeMillis();

	private MidletClock() {
	}

	public static double getSpeed() {
		return speed;
	}

	/** percent: 25..400, 100 = bình thường. */
	public static void setSpeedPercent(int percent) {
		double s = Math.max(25, Math.min(400, percent)) / 100.0;
		synchronized (LOCK) {
			long real = System.nanoTime();
			long guestDelta = (long) ((real - realAnchorNanos) * speed);
			guestAnchorNanos += guestDelta;
			wallAnchorMillis += guestDelta / 1000000L;
			realAnchorNanos = real;
			speed = s;
		}
	}

	/** Thời gian phiên của luồng gọi đã bị tạm dừng (ns, theo đồng hồ game). */
	private static long pausedShift() {
		Session s = Session.bound();
		return s == null ? 0L : s.pausedGuestNanos();
	}

	private static void block() throws InterruptedException {
		Session s = Session.bound();
		if (s != null) {
			s.awaitResume();
		}
	}

	public static long nanoTime() {
		long base;
		synchronized (LOCK) {
			base = guestAnchorNanos + (long) ((System.nanoTime() - realAnchorNanos) * speed);
		}
		return base - pausedShift();
	}

	public static long currentTimeMillis() {
		long base;
		synchronized (LOCK) {
			long elapsed = System.nanoTime() - realAnchorNanos;
			base = wallAnchorMillis + (long) (elapsed * speed) / 1000000L;
		}
		return base - pausedShift() / 1000000L;
	}

	/** Đổi khoảng chờ tính theo thời gian game sang thời gian thật. */
	public static long toRealMillis(long guestMillis) {
		if (guestMillis <= 0) {
			return guestMillis;
		}
		double s = speed;
		if (s == 1.0) {
			return guestMillis;
		}
		return Math.max(1L, Math.round(guestMillis / s));
	}

	/** Thay Object.wait(long) trong mã game: khoảng chờ tính theo thời gian game. */
	public static void wait(Object monitor, long millis) throws InterruptedException {
		Session s = Session.bound();
		while (s != null && s.isPaused() && android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
			// chờ trên chính monitor để không giữ khoá của game khi đang tạm dừng
			monitor.wait(100);
		}
		monitor.wait(toRealMillis(millis));
	}

	/** Thay Object.wait(long, int) trong mã game: khoảng chờ tính theo thời gian game. */
	public static void wait(Object monitor, long millis, int nanos) throws InterruptedException {
		if (millis < 0 || nanos < 0 || nanos > 999999) {
			throw new IllegalArgumentException();
		}
		if (millis == 0 && nanos == 0) {
			monitor.wait(0);
			return;
		}
		wait(monitor, Math.max(1L, millis + (nanos > 0 ? 1 : 0)));
	}

	public static void sleep(long millis) throws InterruptedException {
		block();
		Thread.sleep(toRealMillis(millis));
		block();
	}

	public static void sleep(long millis, int nanos) throws InterruptedException {
		block();
		if (speed == 1.0) {
			Thread.sleep(millis, nanos);
		} else {
			Thread.sleep(toRealMillis(millis));
		}
	}
}
