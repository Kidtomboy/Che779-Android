/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

/** Quy tắc cho phép hay từ chối một lệnh. Hàm thuần, không giữ trạng thái. */
public final class Policy {
	public enum Verdict {
		/** Được thực hiện. */
		ALLOW,
		/** Bị từ chối, kèm lý do để báo người dùng. */
		DENY,
		/** Bỏ qua yên lặng (lệnh lặp, phiên đã ở trạng thái đích). */
		IGNORE
	}

	public static final class Decision {
		public final Verdict verdict;
		public final String reason;

		Decision(Verdict v, String reason) {
			this.verdict = v;
			this.reason = reason == null ? "" : reason;
		}

		public boolean allowed() {
			return verdict == Verdict.ALLOW;
		}
	}

	private static final Decision ALLOW = new Decision(Verdict.ALLOW, "");
	private static final Decision IGNORE = new Decision(Verdict.IGNORE, "");

	private Policy() {
	}

	private static Decision deny(String why) {
		return new Decision(Verdict.DENY, why);
	}

	public static Decision check(CommandType type, SessionInfo s) {
		if (s == null) {
			return IGNORE;
		}
		switch (type) {
			case CLOSE:
				if (s.state == SessionState.CLOSING || s.state == SessionState.CLOSED) {
					return IGNORE;
				}
				if (s.locked) {
					return deny("Tab đã khóa, mở khóa trước khi đóng");
				}
				return ALLOW;
			case PAUSE:
				if (s.state == SessionState.SLEEPING) {
					return IGNORE;
				}
				if (s.online) {
					return deny("Game đã mở mạng, không tạm dừng được");
				}
				if (s.state != SessionState.RUNNING && s.state != SessionState.BACKGROUND) {
					return deny("Game chưa sẵn sàng để tạm dừng");
				}
				return ALLOW;
			case RESUME:
				return s.state == SessionState.SLEEPING ? ALLOW : IGNORE;
			case LOCK:
				if (s.locked || !s.state.isLive()) {
					return IGNORE;
				}
				return ALLOW;
			case UNLOCK:
				return s.locked ? ALLOW : IGNORE;
			default:
				return IGNORE;
		}
	}
}
