/*
 *  Che779 Android - nối lõi điều phối (com.che779.core) với phần Android.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import com.che779.core.CommandBus;
import com.che779.core.SessionInfo;
import com.che779.core.SessionState;
import com.che779.core.SessionStore;

import javax.microedition.util.ContextHolder;

/**
 * Nơi duy nhất giữ danh sách phiên (trong tiến trình :midlet) và cổng lệnh.
 * Giao diện chỉ đọc {@link #STORE} và gửi lệnh qua {@link #BUS}.
 */
public final class TaskCore {
	public static final SessionStore STORE = new SessionStore();
	public static final CommandBus BUS = new CommandBus(STORE, new Exec());

	/** Chờ game tự thoát bao lâu trước khi ép dọn phiên. */
	private static final long FORCE_CLOSE_MS = 2500;

	private static final Handler MAIN = new Handler(Looper.getMainLooper());
	private static volatile Handler io;
	private static final Runnable PUBLISH = new Runnable() {
		@Override
		public void run() {
			RunningTasks.publish(ContextHolder.getAppContext());
		}
	};

	static {
		// mọi thay đổi trạng thái đều được ghi ra tệp cho tiến trình chính, gộp các lần gần nhau
		STORE.addListener(new SessionStore.Listener() {
			@Override
			public void onChanged(java.util.List<SessionInfo> snapshot) {
				schedulePublish();
			}
		});
	}

	private TaskCore() {
	}

	private static synchronized Handler ioHandler() {
		if (io == null) {
			HandlerThread t = new HandlerThread("che779-tasks");
			t.start();
			io = new Handler(t.getLooper());
		}
		return io;
	}

	static void schedulePublish() {
		Handler h = ioHandler();
		h.removeCallbacks(PUBLISH);
		h.postDelayed(PUBLISH, 120);
	}

	/** Tên hiển thị của phiên: tên người đặt, nếu không có thì tên game. */
	static String displayName(Session s) {
		String n = s.label != null && !s.label.isEmpty() ? s.label : s.appName;
		return n == null ? "" : n;
	}

	/** Cập nhật tên trong kho từ các phiên đang có. */
	static void syncNames() {
		for (Session s : Session.all()) {
			STORE.setName(s.id, displayName(s));
		}
	}

	/** Game vào nền (về menu) hoặc ra phía trước. Chỉ đổi những phiên đang ở trạng thái tương ứng. */
	public static void setForeground(boolean front) {
		for (SessionInfo i : STORE.snapshot()) {
			if (front && i.state == SessionState.BACKGROUND) {
				STORE.transition(i.id, SessionState.RUNNING);
			} else if (!front && i.state == SessionState.RUNNING) {
				STORE.transition(i.id, SessionState.BACKGROUND);
			}
		}
	}

	/** Phần việc thật sự của lệnh đóng, được gọi sau khi chính sách đã cho phép. */
	private static final class Exec implements CommandBus.Executor {
		@Override
		public void close(final int id) {
			final Session s = Session.get(id);
			if (s == null) {
				// phiên mồ côi: chỉ còn dọn kho
				STORE.transition(id, SessionState.CLOSED);
				STORE.remove(id);
				return;
			}
			s.setPaused(false);
			MicroActivity live = ContextHolder.getActivity();
			if (live != null) {
				live.closeSession(s);
			} else {
				s.userClosing = true;
				MidletThread t = s.thread;
				if (t != null) {
					t.requestDestroy();
				}
			}
			MAIN.postDelayed(new Runnable() {
				@Override
				public void run() {
					Session left = Session.get(id);
					if (left == null) {
						return;
					}
					MicroActivity a = ContextHolder.getActivity();
					if (a != null) {
						a.removeSession(left);
					} else {
						if (left.queue != null) {
							left.queue.stopProcessing();
						}
						left.remove();
					}
				}
			}, FORCE_CLOSE_MS);
		}

		@Override
		public void pause(int id) {
			Session s = Session.get(id);
			if (s == null) {
				return;
			}
			s.setPaused(true);
			MidletThread t = s.thread;
			if (t != null) {
				t.postPause();
			}
		}

		@Override
		public void resume(int id) {
			Session s = Session.get(id);
			if (s == null) {
				return;
			}
			s.setPaused(false);
			MidletThread t = s.thread;
			if (t != null) {
				t.postResume();
			}
			MicroActivity a = ContextHolder.getActivity();
			if (a != null && a.isVisible()) {
				STORE.transition(id, SessionState.RUNNING);
			}
		}
	}
}
