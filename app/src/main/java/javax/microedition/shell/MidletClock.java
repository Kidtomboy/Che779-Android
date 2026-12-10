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

	public static long nanoTime() {
		if (speed == 1.0) {
			synchronized (LOCK) {
				return guestAnchorNanos + (System.nanoTime() - realAnchorNanos);
			}
		}
		synchronized (LOCK) {
			return guestAnchorNanos + (long) ((System.nanoTime() - realAnchorNanos) * speed);
		}
	}

	public static long currentTimeMillis() {
		synchronized (LOCK) {
			long elapsed = System.nanoTime() - realAnchorNanos;
			return wallAnchorMillis + (long) (elapsed * speed) / 1000000L;
		}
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
		monitor.wait(toRealMillis(millis));
	}

	public static void sleep(long millis) throws InterruptedException {
		Thread.sleep(toRealMillis(millis));
	}

	public static void sleep(long millis, int nanos) throws InterruptedException {
		if (speed == 1.0) {
			Thread.sleep(millis, nanos);
		} else {
			Thread.sleep(toRealMillis(millis));
		}
	}
}
