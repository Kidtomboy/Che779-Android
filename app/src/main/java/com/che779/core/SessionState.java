/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

import java.util.EnumSet;
import java.util.Set;

/** Trạng thái của một phiên (một tab game). Chuyển trạng thái theo sơ đồ vòng đời. */
public enum SessionState {
	OPENING("Đang mở"),
	RUNNING("Chạy"),
	BACKGROUND("Nền"),
	TREO("Treo"),
	SLEEPING("Ngủ"),
	NOT_RESPONDING("Không phản hồi"),
	CLOSING("Đang đóng"),
	CLOSED("Đã đóng"),
	ERROR("Lỗi");

	public final String label;

	SessionState(String label) {
		this.label = label;
	}

	private static Set<SessionState> set(SessionState... s) {
		return s.length == 0 ? EnumSet.noneOf(SessionState.class) : EnumSet.of(s[0], s);
	}

	/** Các trạng thái được phép chuyển tới từ trạng thái này. */
	public Set<SessionState> next() {
		switch (this) {
			case OPENING:
				return set(RUNNING, ERROR, CLOSING);
			case RUNNING:
				return set(BACKGROUND, TREO, NOT_RESPONDING, CLOSING, ERROR);
			case BACKGROUND:
				return set(RUNNING, SLEEPING, CLOSING, ERROR);
			case TREO:
				return set(RUNNING, CLOSING, ERROR);
			case SLEEPING:
				return set(BACKGROUND, CLOSING, ERROR);
			case NOT_RESPONDING:
				return set(RUNNING, OPENING, CLOSING, ERROR);
			case CLOSING:
				return set(CLOSED);
			case ERROR:
				return set(OPENING, CLOSED);
			default:
				return set();
		}
	}

	public boolean canGoTo(SessionState to) {
		return next().contains(to);
	}

	/** Phiên còn sống: chưa đóng, chưa lỗi. */
	public boolean isLive() {
		return this != CLOSING && this != CLOSED && this != ERROR;
	}

	/** Có thể gửi lệnh đóng tới phiên này. */
	public boolean canClose() {
		return isLive() || this == ERROR;
	}

	public static SessionState parse(String s, SessionState fallback) {
		try {
			return valueOf(s);
		} catch (Exception e) {
			return fallback;
		}
	}
}
