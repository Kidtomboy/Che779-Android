package com.che779.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class CoreTest {
	private static final class Rec implements CommandBus.Executor {
		final List<String> log = new ArrayList<>();

		public void close(int id) {
			log.add("close" + id);
		}

		public void pause(int id) {
			log.add("pause" + id);
		}

		public void resume(int id) {
			log.add("resume" + id);
		}
	}

	private static SessionStore store(int n) {
		SessionStore s = new SessionStore();
		for (int i = 1; i <= n; i++) {
			s.add(i, "Game" + i, "/g" + i, 1000L * i);
			s.transition(i, SessionState.RUNNING);
		}
		return s;
	}

	@Test
	public void newlyRegisteredSessionCanEnterRunningState() {
		SessionStore s = new SessionStore();
		// Session.create đăng ký phiên ở OPENING trước khi MidletThread xử lý INIT.
		SessionInfo created = s.add(41, "", "/games/demo.jar", 1234L);
		assertNotNull(created);
		assertEquals(SessionState.OPENING, created.state);
		assertTrue(s.setName(41, "Tên tab tùy chỉnh"));
		assertTrue(s.transition(41, SessionState.RUNNING));
		SessionInfo running = s.get(41);
		assertEquals("/games/demo.jar", running.appPath);
		assertEquals("Tên tab tùy chỉnh", running.name);
		assertEquals(SessionState.RUNNING, running.state);
	}

	@Test
	public void addTwiceRejected() {
		SessionStore s = new SessionStore();
		assertNotNull(s.add(1, "A", "/a", 1));
		assertNull(s.add(1, "B", "/b", 2));
		assertEquals(1, s.count());
	}

	@Test
	public void transitionsFollowDiagram() {
		SessionStore s = new SessionStore();
		s.add(1, "A", "/a", 1);
		assertFalse(s.transition(1, SessionState.SLEEPING));
		assertTrue(s.transition(1, SessionState.RUNNING));
		assertFalse(s.transition(1, SessionState.SLEEPING));
		assertTrue(s.transition(1, SessionState.BACKGROUND));
		assertTrue(s.transition(1, SessionState.SLEEPING));
		assertTrue(s.transition(1, SessionState.BACKGROUND));
		assertTrue(s.transition(1, SessionState.CLOSING));
		assertFalse(s.transition(1, SessionState.RUNNING));
		assertTrue(s.transition(1, SessionState.CLOSED));
		assertFalse(s.transition(1, SessionState.OPENING));
		assertFalse(s.transition(99, SessionState.RUNNING));
	}

	@Test
	public void reopenLimitedToFive() {
		SessionStore s = new SessionStore();
		s.add(1, "A", "/a", 1);
		for (int i = 0; i < SessionStore.MAX_REOPEN; i++) {
			assertTrue(s.transition(1, SessionState.ERROR));
			assertTrue("lần " + i, s.transition(1, SessionState.OPENING));
		}
		assertTrue(s.transition(1, SessionState.ERROR));
		assertFalse(s.transition(1, SessionState.OPENING));
		assertTrue(s.transition(1, SessionState.CLOSED));
	}

	@Test
	public void reopenCounterResetsWhenRunning() {
		SessionStore s = new SessionStore();
		s.add(1, "A", "/a", 1);
		for (int k = 0; k < 3; k++) {
			for (int i = 0; i < 4; i++) {
				s.transition(1, SessionState.ERROR);
				assertTrue(s.transition(1, SessionState.OPENING));
			}
			assertTrue(s.transition(1, SessionState.RUNNING));
			assertTrue(s.transition(1, SessionState.ERROR));
			assertTrue(s.transition(1, SessionState.OPENING));
			assertTrue(s.transition(1, SessionState.RUNNING));
		}
	}

	@Test
	public void lockedCloseDenied() {
		SessionStore s = store(1);
		Rec ex = new Rec();
		CommandBus bus = new CommandBus(s, ex);
		assertTrue(bus.send(CommandType.LOCK, 1).done());
		CommandBus.Result r = bus.send(CommandType.CLOSE, 1);
		assertTrue(r.denied());
		assertFalse(r.reason.isEmpty());
		assertEquals(SessionState.RUNNING, s.get(1).state);
		assertTrue(ex.log.isEmpty());
		assertTrue(bus.send(CommandType.UNLOCK, 1).done());
		assertTrue(bus.send(CommandType.CLOSE, 1).done());
		assertEquals(SessionState.CLOSING, s.get(1).state);
	}

	@Test
	public void doubleCloseOnlyOnce() {
		SessionStore s = store(1);
		Rec ex = new Rec();
		CommandBus bus = new CommandBus(s, ex);
		assertTrue(bus.send(CommandType.CLOSE, 1).done());
		CommandBus.Result r = bus.send(CommandType.CLOSE, 1);
		assertEquals(Policy.Verdict.IGNORE, r.verdict);
		assertEquals(1, ex.log.size());
	}

	@Test
	public void closeMissingIgnored() {
		CommandBus bus = new CommandBus(store(0), new Rec());
		assertEquals(Policy.Verdict.IGNORE, bus.send(CommandType.CLOSE, 5).verdict);
	}

	@Test
	public void pauseRulesOnlineOffline() {
		SessionStore s = store(2);
		Rec ex = new Rec();
		CommandBus bus = new CommandBus(s, ex);
		s.setOnline(2, true);
		assertTrue(bus.send(CommandType.PAUSE, 2).denied());
		assertEquals(SessionState.RUNNING, s.get(2).state);
		assertTrue(bus.send(CommandType.PAUSE, 1).done());
		assertEquals(SessionState.SLEEPING, s.get(1).state);
		assertEquals(Policy.Verdict.IGNORE, bus.send(CommandType.PAUSE, 1).verdict);
		assertTrue(bus.send(CommandType.RESUME, 1).done());
		assertEquals(SessionState.BACKGROUND, s.get(1).state);
		assertEquals(Policy.Verdict.IGNORE, bus.send(CommandType.RESUME, 1).verdict);
		assertEquals(2, ex.log.size());
	}

	@Test
	public void pauseNotWhileOpeningOrTreo() {
		SessionStore s = new SessionStore();
		s.add(1, "A", "/a", 1);
		CommandBus bus = new CommandBus(s, new Rec());
		assertTrue(bus.send(CommandType.PAUSE, 1).denied());
		s.transition(1, SessionState.RUNNING);
		s.transition(1, SessionState.TREO);
		assertTrue(bus.send(CommandType.PAUSE, 1).denied());
	}

	@Test
	public void closeAllSkipsLocked() {
		SessionStore s = store(4);
		Rec ex = new Rec();
		CommandBus bus = new CommandBus(s, ex);
		bus.send(CommandType.LOCK, 2);
		CommandBus.BulkResult b = bus.closeAll();
		assertEquals(3, b.closed);
		assertEquals(1, b.skippedLocked);
		assertEquals(3, ex.log.size());
		assertEquals(SessionState.RUNNING, s.get(2).state);
		assertEquals(1, s.liveCount());
		CommandBus.BulkResult again = bus.closeAll();
		assertEquals(0, again.closed);
		assertEquals(1, again.skippedLocked);
	}

	@Test
	public void listenerGetsSortedSnapshotAndVersionGrows() {
		SessionStore s = new SessionStore();
		final List<Integer> sizes = new ArrayList<>();
		final List<Integer> firstIds = new ArrayList<>();
		s.addListener(snap -> {
			sizes.add(snap.size());
			firstIds.add(snap.isEmpty() ? -1 : snap.get(0).id);
		});
		long v0 = s.version();
		s.add(2, "B", "/b", 500);
		s.add(1, "A", "/a", 900);
		assertTrue(s.version() > v0);
		assertEquals(2, sizes.size());
		assertEquals(Integer.valueOf(2), firstIds.get(1));
		s.remove(2);
		assertEquals(Integer.valueOf(1), firstIds.get(2));
	}

	@Test
	public void noChangeNoNotify() {
		SessionStore s = store(1);
		final int[] n = {0};
		s.addListener(x -> n[0]++);
		s.setLocked(1, false);
		s.setOnline(1, false);
		s.setName(1, "Game1");
		assertEquals(0, n[0]);
		s.setName(1, "Mới");
		assertEquals(1, n[0]);
	}

	@Test
	public void listenerExceptionDoesNotBreakStore() {
		SessionStore s = new SessionStore();
		s.addListener(x -> {
			throw new IllegalStateException("x");
		});
		assertNotNull(s.add(1, "A", "/a", 1));
		assertEquals(1, s.count());
	}

	@Test
	public void codecRoundTripAndLegacy() {
		SessionStore s = store(2);
		s.setLocked(1, true);
		s.setOnline(2, true);
		s.setName(2, "Tên\tcó\ttab");
		List<SessionInfo> back = SessionCodec.decode(SessionCodec.encode(s.snapshot()));
		assertEquals(2, back.size());
		assertTrue(back.get(0).locked);
		assertFalse(back.get(0).online);
		assertTrue(back.get(1).online);
		assertEquals("Tên có tab", back.get(1).name);
		assertEquals("/g2", back.get(1).appPath);
		assertEquals(SessionState.RUNNING, back.get(1).state);
		List<SessionInfo> old = SessionCodec.decode("7\tCũ\t12345\n\nrác\n8\tX\tabc\n");
		assertEquals(1, old.size());
		assertEquals(7, old.get(0).id);
		assertEquals(SessionState.RUNNING, old.get(0).state);
		assertFalse(old.get(0).locked);
		assertEquals("", old.get(0).appPath);
		List<SessionInfo> six = SessionCodec.decode("3\tA\t5\tRUNNING\t0\t1\n");
		assertEquals(1, six.size());
		assertTrue(six.get(0).online);
	}

	@Test
	public void concurrentCloseSingleExecution() throws Exception {
		final SessionStore s = store(1);
		final Rec ex = new Rec();
		final CommandBus bus = new CommandBus(s, new CommandBus.Executor() {
			public void close(int id) {
				synchronized (ex) {
					ex.log.add("c");
				}
			}

			public void pause(int id) {
			}

			public void resume(int id) {
			}
		});
		Thread[] t = new Thread[8];
		for (int i = 0; i < t.length; i++) {
			t[i] = new Thread(() -> bus.send(CommandType.CLOSE, 1));
			t[i].start();
		}
		for (Thread th : t) {
			th.join();
		}
		assertEquals(1, ex.log.size());
	}
}
