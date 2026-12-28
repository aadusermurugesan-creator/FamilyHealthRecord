import com.tsi.kidsmed.logic.Files;
import com.tsi.kidsmed.logic.PhotoCrypto;
import com.tsi.kidsmed.logic.PhotoMigration;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Converts a file much larger than the memory it is allowed to use (run with a small -Xmx, see
 * run_tests.sh). Converting must read and check the file in small pieces, never as a whole.
 */
public class LargePhotoTest {
    public static void main(String[] args) throws Exception {
        File root = java.nio.file.Files.createTempDirectory("kidsmed-large").toFile();
        int failed = 0;
        try {
            File photos = new File(root, "photos");
            photos.mkdirs();
            File big = new File(photos, "big.pdf");
            byte[] block = new byte[1024 * 1024];
            new java.util.Random(7).nextBytes(block);
            OutputStream out = new FileOutputStream(big);
            for (int i = 0; i < 80; i++) {
                block[0] = (byte) i;
                out.write(block);
            }
            out.close();
            byte[] before = digest(big);
            byte[] key = PhotoCrypto.newKey();
            int converted = PhotoMigration.run(photos, new File(root, "tmp"), key, null);
            failed += check("one file converted", converted == 1);
            failed += check("now encrypted", PhotoMigration.isEncrypted(big));
            final MessageDigest sha = MessageDigest.getInstance("SHA-256");
            InputStream in = new FileInputStream(big);
            PhotoCrypto.decrypt(in, new OutputStream() {
                @Override
                public void write(int b) {
                    sha.update((byte) b);
                }

                @Override
                public void write(byte[] b, int off, int len) {
                    sha.update(b, off, len);
                }
            }, key);
            in.close();
            failed += check("same content", Arrays.equals(before, sha.digest()));
        } catch (OutOfMemoryError e) {
            System.out.println("FAIL: ran out of memory converting a large file");
            failed++;
        } finally {
            Files.delete(root);
        }
        System.out.println(failed == 0 ? "large file test passed" : "large file test FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static int check(String name, boolean ok) {
        if (!ok) {
            System.out.println("FAIL: " + name);
        }
        return ok ? 0 : 1;
    }

    private static byte[] digest(File file) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        InputStream in = new FileInputStream(file);
        byte[] buffer = new byte[65536];
        int read;
        while ((read = in.read(buffer)) != -1) {
            sha.update(buffer, 0, read);
        }
        in.close();
        return sha.digest();
    }
}
