/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

import java.util.List;

/**
 * Cổng duy nhất để thay đổi phiên từ giao diện, thông báo hay bong bóng.
 * Mỗi lệnh đi qua {@link Policy}, cập nhật {@link SessionStore} rồi mới giao cho {@link Executor}.
 */
public final class CommandBus {
	/** Phần việc thật sự (đóng luồng game, dừng đồng hồ ảo...), do lớp Android cài đặt. */
	public interface Executor {
		void close(int id);

		void pause(int id);

		void resume(int id);
	}

	public static final class Result {
		public final Policy.Verdict verdict;
		public final String reason;

		Result(Policy.Verdict v, String reason) {
			this.verdict = v;
			this.reason = reason == null ? "" : reason;
		}

		public boolean done() {
			return verdict == Policy.Verdict.ALLOW;
		}

		public boolean denied() {
			return verdict == Policy.Verdict.DENY;
		}
	}

	/** Kết quả đóng nhiều phiên. */
	public static final class BulkResult {
		public final int closed;
		public final int skippedLocked;

		BulkResult(int closed, int skippedLocked) {
			this.closed = closed;
			this.skippedLocked = skippedLocked;
		}
	}

	private final SessionStore store;
	private volatile Executor executor;

	public CommandBus(SessionStore store, Executor executor) {
		this.store = store;
		this.executor = executor;
	}

	public void setExecutor(Executor e) {
		this.executor = e;
	}

	public Result send(CommandType type, int id) {
		SessionInfo s = store.get(id);
		Policy.Decision d = Policy.check(type, s);
		if (!d.allowed()) {
			return new Result(d.verdict, d.reason);
		}
		Executor ex = executor;
		switch (type) {
			case CLOSE:
				// chiếm chỗ trước: lệnh đóng thứ hai sẽ thấy Đang đóng và bị bỏ qua
				if (!store.transition(id, SessionState.CLOSING)) {
					return new Result(Policy.Verdict.IGNORE, "");
				}
				if (ex != null) {
					ex.close(id);
				}
				break;
			case PAUSE:
				if (s.state == SessionState.RUNNING && !store.transition(id, SessionState.BACKGROUND)) {
					return new Result(Policy.Verdict.IGNORE, "");
				}
				if (!store.transition(id, SessionState.SLEEPING)) {
					return new Result(Policy.Verdict.IGNORE, "");
				}
				if (ex != null) {
					ex.pause(id);
				}
				break;
			case RESUME:
				if (!store.transition(id, SessionState.BACKGROUND)) {
					return new Result(Policy.Verdict.IGNORE, "");
				}
				if (ex != null) {
					ex.resume(id);
				}
				break;
			case LOCK:
				store.setLocked(id, true);
				break;
			case UNLOCK:
				store.setLocked(id, false);
				break;
			default:
				return new Result(Policy.Verdict.IGNORE, "");
		}
		return new Result(Policy.Verdict.ALLOW, "");
	}

	/** Đóng mọi phiên không khoá. Phiên khoá được giữ lại và đếm riêng. */
	public BulkResult closeAll() {
		int closed = 0;
		int locked = 0;
		List<SessionInfo> all = store.snapshot();
		for (SessionInfo s : all) {
			Result r = send(CommandType.CLOSE, s.id);
			if (r.done()) {
				closed++;
			} else if (r.denied()) {
				locked++;
			}
		}
		return new BulkResult(closed, locked);
	}
}
