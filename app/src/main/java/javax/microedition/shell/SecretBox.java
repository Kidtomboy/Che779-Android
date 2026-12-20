/*
 *  Che779 Android - mã hóa chuỗi nhạy cảm (mật khẩu proxy) khi lưu, bằng khóa AES-GCM trong Android Keystore.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class SecretBox {
	private static final String PREFIX = "enc1:";
	private static final String ALIAS = "che779_secret_v1";

	private SecretBox() {
	}

	private static SecretKey key() throws Exception {
		KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
		ks.load(null);
		if (ks.containsAlias(ALIAS)) {
			return (SecretKey) ks.getKey(ALIAS, null);
		}
		KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
		g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
				.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
				.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
				.setKeySize(256)
				.build());
		return g.generateKey();
	}

	/** Mã hóa; nếu thiết bị không hỗ trợ thì trả về nguyên văn (vẫn đọc lại được). */
	static String seal(String plain) {
		if (plain == null || plain.isEmpty() || Build.VERSION.SDK_INT < 23) {
			return plain;
		}
		try {
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.ENCRYPT_MODE, key());
			byte[] iv = c.getIV();
			byte[] ct = c.doFinal(plain.getBytes("UTF-8"));
			byte[] all = new byte[iv.length + ct.length];
			System.arraycopy(iv, 0, all, 0, iv.length);
			System.arraycopy(ct, 0, all, iv.length, ct.length);
			return PREFIX + Base64.encodeToString(all, Base64.NO_WRAP);
		} catch (Throwable e) {
			return plain;
		}
	}

	/** Giải mã; chuỗi cũ chưa mã hóa trả về nguyên văn; không giải mã được (mất khóa) trả về chuỗi rỗng. */
	static String open(String stored) {
		if (stored == null || !stored.startsWith(PREFIX)) {
			return stored;
		}
		try {
			byte[] all = Base64.decode(stored.substring(PREFIX.length()), Base64.NO_WRAP);
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, all, 0, 12));
			return new String(c.doFinal(all, 12, all.length - 12), "UTF-8");
		} catch (Throwable e) {
			return "";
		}
	}
}
