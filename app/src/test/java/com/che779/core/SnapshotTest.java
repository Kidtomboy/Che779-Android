package com.che779.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Test;

public class SnapshotTest {
	private static File tmp() throws IOException {
		return Files.createTempDirectory("snap").toFile();
	}

	private static void write(File f, String s) throws IOException {
		f.getParentFile().mkdirs();
		try (FileOutputStream o = new FileOutputStream(f)) {
			o.write(s.getBytes("UTF-8"));
		}
	}

	private static String read(File f) throws IOException {
		return new String(Files.readAllBytes(f.toPath()), "UTF-8");
	}

	@Test
	public void emptyDataIsNotSnapshotted() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		data.mkdirs();
		assertNull(DataSnapshots.create(data, new File(base, "snap"), false, "x", 1));
		assertNull(DataSnapshots.create(new File(base, "none"), new File(base, "snap"), false, "x", 1));
	}

	@Test
	public void createListRestore() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		File root = new File(base, "snap");
		write(new File(data, "rms1.dat"), "vang=1200");
		write(new File(data, "sub/rms2.dat"), "lv=5");
		File s1 = DataSnapshots.create(data, root, false, "Trước khi lên cấp", 1000);
		assertTrue(s1.exists());
		write(new File(data, "rms1.dat"), "vang=0");
		new File(data, "sub/rms2.dat").delete();
		List<DataSnapshots.Snapshot> l = DataSnapshots.list(root);
		assertEquals(1, l.size());
		assertFalse(l.get(0).auto);
		DataSnapshots.restore(data, root, s1, 2000);
		assertEquals("vang=1200", read(new File(data, "rms1.dat")));
		assertEquals("lv=5", read(new File(data, "sub/rms2.dat")));
		assertFalse(new File(base, "data/g.old").exists());
		assertFalse(new File(base, "data/g.restore").exists());
		List<DataSnapshots.Snapshot> after = DataSnapshots.list(root);
		assertEquals(2, after.size());
		assertEquals(2000, after.get(0).time);
		assertTrue(after.get(0).auto);
	}

	@Test
	public void restoreCanBeUndone() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		File root = new File(base, "snap");
		write(new File(data, "a"), "cu");
		File s1 = DataSnapshots.create(data, root, false, "a", 1000);
		write(new File(data, "a"), "moi");
		DataSnapshots.restore(data, root, s1, 2000);
		assertEquals("cu", read(new File(data, "a")));
		File auto = DataSnapshots.list(root).get(0).file;
		DataSnapshots.restore(data, root, auto, 3000);
		assertEquals("moi", read(new File(data, "a")));
	}

	@Test
	public void badSnapshotKeepsOldData() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		File root = new File(base, "snap");
		write(new File(data, "a"), "giu-nguyen");
		root.mkdirs();
		File bad = new File(root, "5_tay_bad.zip");
		try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(bad))) {
			z.putNextEntry(new ZipEntry("../../thoat.txt"));
			z.write(1);
			z.closeEntry();
		}
		try {
			DataSnapshots.restore(data, root, bad, 9);
			assertTrue("phải lỗi", false);
		} catch (IOException expected) {
		}
		assertEquals("giu-nguyen", read(new File(data, "a")));
		assertFalse(new File(base, "thoat.txt").exists());
		assertFalse(new File(base, "data/g.restore").exists());
	}

	@Test
	public void createIfChangedSkipsUnchanged() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		File root = new File(base, "snap");
		File a = new File(data, "a");
		write(a, "x");
		a.setLastModified(1000);
		assertTrue(DataSnapshots.createIfChanged(data, root, true, "t", 5000) != null);
		assertNull(DataSnapshots.createIfChanged(data, root, true, "t", 6000));
		a.setLastModified(7000);
		assertTrue(DataSnapshots.createIfChanged(data, root, true, "t", 8000) != null);
		assertEquals(2, DataSnapshots.list(root).size());
	}

	@Test
	public void pruneKeepsManualFirst() throws Exception {
		File base = tmp();
		File data = new File(base, "data/g");
		File root = new File(base, "snap");
		write(new File(data, "a"), "x");
		DataSnapshots.create(data, root, false, "tay", 1);
		for (int i = 0; i < DataSnapshots.MAX_KEEP + 3; i++) {
			DataSnapshots.create(data, root, true, "t", 100 + i);
		}
		List<DataSnapshots.Snapshot> l = DataSnapshots.list(root);
		assertEquals(DataSnapshots.MAX_KEEP, l.size());
		boolean manual = false;
		for (DataSnapshots.Snapshot s : l) {
			manual |= !s.auto;
		}
		assertTrue(manual);
	}
}
