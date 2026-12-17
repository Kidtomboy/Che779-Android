/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Mã hoá danh sách phiên thành văn bản để tiến trình game gửi sang tiến trình chính.
 * Mỗi dòng: id, tên, startedAt, trạng thái, khoá (0/1), online (0/1), đường dẫn game, phân cách bằng tab.
 * Đọc được cả dạng cũ 3 cột (id, tên, startedAt) và 6 cột.
 */
public final class SessionCodec {
	private SessionCodec() {
	}

	private static String clean(String s) {
		return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
	}

	public static String encode(List<SessionInfo> list) {
		StringBuilder sb = new StringBuilder();
		for (SessionInfo s : list) {
			sb.append(s.id).append('\t').append(clean(s.name)).append('\t').append(s.startedAt).append('\t')
					.append(s.state.name()).append('\t').append(s.locked ? 1 : 0).append('\t').append(s.online ? 1 : 0).append('\t')
					.append(clean(s.appPath)).append('\n');
		}
		return sb.toString();
	}

	public static List<SessionInfo> decode(String text) {
		List<SessionInfo> out = new ArrayList<>();
		if (text == null) {
			return out;
		}
		for (String line : text.split("\n")) {
			if (line.isEmpty()) {
				continue;
			}
			String[] p = line.split("\t", -1);
			if (p.length < 3) {
				continue;
			}
			try {
				int id = Integer.parseInt(p[0]);
				long at = Long.parseLong(p[2]);
				SessionState st = p.length > 3 ? SessionState.parse(p[3], SessionState.RUNNING) : SessionState.RUNNING;
				boolean lk = p.length > 4 && "1".equals(p[4]);
				boolean on = p.length > 5 && "1".equals(p[5]);
				String path = p.length > 6 ? p[6] : "";
				out.add(new SessionInfo(id, p[1], path, at, st, lk, on));
			} catch (NumberFormatException ignored) {
			}
		}
		return out;
	}
}
