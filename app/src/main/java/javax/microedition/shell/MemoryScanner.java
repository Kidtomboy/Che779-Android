package javax.microedition.shell;

import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tìm và sửa giá trị số trong trạng thái của game đang chạy: duyệt đồ thị đối tượng
 * bắt đầu từ MIDlet bằng reflection, chỉ chạm vào mã game (không đụng lớp hệ thống).
 */
final class MemoryScanner {
	static final int MAX_OBJECTS = 40000;
	static final int MAX_CANDIDATES = 20000;
	static final int MAX_ARRAY = 100000;

	private static final class Cand {
		final Field field;
		final WeakReference<Object> owner;
		final Object array;
		final int index;
		final String where;

		Cand(Field f, Object owner, Object array, int index, String where) {
			this.field = f;
			this.owner = owner == null ? null : new WeakReference<>(owner);
			this.array = array;
			this.index = index;
			this.where = where;
		}

		Class<?> type() {
			return array != null ? array.getClass().getComponentType() : field.getType();
		}

		Object read() {
			try {
				if (array != null) {
					return Array.get(array, index);
				}
				Object o = owner == null ? null : owner.get();
				if (owner != null && o == null) {
					return null;
				}
				return field.get(o);
			} catch (Throwable t) {
				return null;
			}
		}

		/** Ghi lại đúng giá trị cũ (đã đúng kiểu) khi hoàn tác. */
		boolean writeRaw(Object val) {
			try {
				if (array != null) {
					Array.set(array, index, val);
					return true;
				}
				Object o = owner == null ? null : owner.get();
				if (owner != null && o == null) {
					return false;
				}
				field.set(o, val);
				return true;
			} catch (Throwable t) {
				return false;
			}
		}

		boolean write(double v) {
			try {
				Class<?> t = type();
				Object val = convert(t, v);
				if (array != null) {
					Array.set(array, index, val);
					return true;
				}
				Object o = owner == null ? null : owner.get();
				if (owner != null && o == null) {
					return false;
				}
				field.set(o, val);
				return true;
			} catch (Throwable t) {
				return false;
			}
		}
	}

	private final List<Cand> cands = new ArrayList<>();
	/** Mỗi lần sửa là một lô {vị trí, giá trị cũ}; hoàn tác lấy lô gần nhất. */
	private final java.util.ArrayDeque<List<Object[]>> history = new java.util.ArrayDeque<>();
	private static final int MAX_HISTORY = 20;

	private void remember(List<Object[]> batch) {
		if (batch.isEmpty()) {
			return;
		}
		history.push(batch);
		while (history.size() > MAX_HISTORY) {
			history.removeLast();
		}
	}

	boolean canUndo() {
		return !history.isEmpty();
	}

	/** Trả về số vị trí đã khôi phục về giá trị trước lần sửa gần nhất. */
	int undo() {
		if (history.isEmpty()) {
			return 0;
		}
		int ok = 0;
		for (Object[] e : history.pop()) {
			if (((Cand) e[0]).writeRaw(e[1])) {
				ok++;
			}
		}
		return ok;
	}
	private boolean truncated;

	int count() {
		return cands.size();
	}

	boolean truncated() {
		return truncated;
	}

	private static boolean numeric(Class<?> t) {
		return t == int.class || t == long.class || t == short.class || t == byte.class
				|| t == float.class || t == double.class || t == char.class;
	}

	private static Object convert(Class<?> t, double v) {
		if (t == int.class) return (int) Math.round(v);
		if (t == long.class) return Math.round(v);
		if (t == short.class) return (short) Math.round(v);
		if (t == byte.class) return (byte) Math.round(v);
		if (t == char.class) return (char) Math.round(v);
		if (t == float.class) return (float) v;
		return v;
	}

	private static boolean same(Object cur, double target) {
		if (cur == null) {
			return false;
		}
		if (cur instanceof Float || cur instanceof Double) {
			return Math.abs(((Number) cur).doubleValue() - target) < 0.0005;
		}
		double d = cur instanceof Character ? (double) (Character) cur : ((Number) cur).doubleValue();
		return d == target;
	}

	private static boolean gameClass(Class<?> c) {
		String n = c.getName();
		return !(n.startsWith("java.") || n.startsWith("android.") || n.startsWith("javax.")
				|| n.startsWith("dalvik.") || n.startsWith("libcore.") || n.startsWith("sun.")
				|| n.startsWith("com.android.") || n.startsWith("kotlin.") || n.startsWith("org.microemu.")
				|| n.startsWith("ru.playsoftware."));
	}

	/** Quét mới toàn bộ, giữ các vị trí có giá trị bằng target. */
	void search(Object root, double target) {
		cands.clear();
		truncated = false;
		IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
		Set<Class<?>> staticsDone = new HashSet<>();
		ArrayDeque<Object> queue = new ArrayDeque<>();
		queue.add(root);
		seen.put(root, Boolean.TRUE);
		int visited = 0;
		while (!queue.isEmpty() && visited < MAX_OBJECTS && cands.size() < MAX_CANDIDATES) {
			Object o = queue.poll();
			visited++;
			Class<?> c = o.getClass();
			if (c.isArray()) {
				scanArray(o, target, queue, seen);
				continue;
			}
			if (o instanceof Collection) {
				for (Object e : new ArrayList<Object>((Collection<?>) o)) {
					push(e, queue, seen);
				}
				continue;
			}
			if (o instanceof Map) {
				for (Object e : new ArrayList<Object>(((Map<?, ?>) o).values())) {
					push(e, queue, seen);
				}
				continue;
			}
			for (Class<?> k = c; k != null && gameClass(k); k = k.getSuperclass()) {
				boolean statics = staticsDone.add(k);
				Field[] fs;
				try {
					fs = k.getDeclaredFields();
				} catch (Throwable t) {
					continue;
				}
				for (Field f : fs) {
					boolean st = Modifier.isStatic(f.getModifiers());
					if (st && !statics) {
						continue;
					}
					if (Modifier.isFinal(f.getModifiers())) {
						continue;
					}
					try {
						f.setAccessible(true);
						Class<?> t = f.getType();
						Object holder = st ? null : o;
						if (numeric(t)) {
							if (same(f.get(holder), target) && cands.size() < MAX_CANDIDATES) {
								cands.add(new Cand(f, st ? null : o, null, -1, k.getSimpleName() + "." + f.getName()));
							}
						} else if (!t.isPrimitive()) {
							push(f.get(holder), queue, seen);
						}
					} catch (Throwable ignored) {
					}
				}
			}
		}
		truncated = !queue.isEmpty() || cands.size() >= MAX_CANDIDATES;
	}

	private void push(Object v, ArrayDeque<Object> q, IdentityHashMap<Object, Boolean> seen) {
		if (v == null || seen.containsKey(v)) {
			return;
		}
		Class<?> c = v.getClass();
		if (c.isArray()) {
			Class<?> ct = c.getComponentType();
			if (ct.isPrimitive() && !numeric(ct)) {
				return;
			}
		} else if (!(gameClass(c) || v instanceof Collection || v instanceof Map)) {
			return;
		}
		seen.put(v, Boolean.TRUE);
		q.add(v);
	}

	private void scanArray(Object arr, double target, ArrayDeque<Object> q, IdentityHashMap<Object, Boolean> seen) {
		Class<?> ct = arr.getClass().getComponentType();
		int n = Math.min(Array.getLength(arr), MAX_ARRAY);
		if (ct.isPrimitive()) {
			if (!numeric(ct)) {
				return;
			}
			for (int i = 0; i < n && cands.size() < MAX_CANDIDATES; i++) {
				if (same(Array.get(arr, i), target)) {
					cands.add(new Cand(null, null, arr, i, ct.getSimpleName() + "[" + i + "]"));
				}
			}
		} else {
			for (int i = 0; i < n; i++) {
				push(Array.get(arr, i), q, seen);
			}
		}
	}

	/** Giữ lại các vị trí hiện đang bằng target (dùng sau khi giá trị trong game đổi). */
	void refine(double target) {
		List<Cand> keep = new ArrayList<>();
		for (Cand c : cands) {
			if (same(c.read(), target)) {
				keep.add(c);
			}
		}
		cands.clear();
		cands.addAll(keep);
	}

	static final int T_INT = 1, T_LONG = 2, T_REAL = 4, T_ARRAY = 8;

	private static int kindOf(Cand c) {
		if (c.array != null) {
			return T_ARRAY;
		}
		Class<?> t = c.type();
		return t == long.class ? T_LONG : t == float.class || t == double.class ? T_REAL : T_INT;
	}

	static String kindName(int k) {
		return k == T_ARRAY ? "mảng" : k == T_LONG ? "long" : k == T_REAL ? "thực" : "int";
	}

	/** Chỉ giữ lại các vị trí thuộc loại trong {@code mask} (tổ hợp T_INT, T_LONG, T_REAL, T_ARRAY). */
	void retainKinds(int mask) {
		for (int i = cands.size() - 1; i >= 0; i--) {
			if ((kindOf(cands.get(i)) & mask) == 0) {
				cands.remove(i);
			}
		}
	}

	String kindOfAt(int index) {
		return index >= 0 && index < cands.size() ? kindName(kindOf(cands.get(index))) : "";
	}

	/** Sửa đúng một vị trí trong kết quả. */
	boolean editAt(int index, double value) {
		if (index < 0 || index >= cands.size()) {
			return false;
		}
		Cand c = cands.get(index);
		Object old = c.read();
		boolean ok = c.write(value);
		if (ok && old != null) {
			List<Object[]> b = new ArrayList<>();
			b.add(new Object[]{c, old});
			remember(b);
		}
		return ok;
	}

	int editAll(double value) {
		int ok = 0;
		List<Object[]> b = new ArrayList<>();
		for (Cand c : cands) {
			Object old = c.read();
			if (c.write(value)) {
				ok++;
				if (old != null) {
					b.add(new Object[]{c, old});
				}
			}
		}
		remember(b);
		return ok;
	}

	List<String> preview(int max) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < cands.size() && i < max; i++) {
			Cand c = cands.get(i);
			out.add(c.where + " = " + c.read());
		}
		return out;
	}
}
