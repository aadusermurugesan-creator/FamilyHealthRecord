import com.tsi.kidsmed.logic.SafeCopy;
import com.tsi.kidsmed.logic.HeaderText;
import com.tsi.kidsmed.logic.BackupHeader;
import com.tsi.kidsmed.logic.Words;
import com.tsi.kidsmed.logic.BackupDecision;
import com.tsi.kidsmed.logic.Secrets;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.LockSession;
import com.tsi.kidsmed.logic.LockPolicy;
import com.tsi.kidsmed.logic.BackupCrypto;
import com.tsi.kidsmed.logic.BackupAge;
import com.tsi.kidsmed.logic.BackupArchive;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.ReminderSync;
import com.tsi.kidsmed.logic.NextDose;
import com.tsi.kidsmed.logic.PhoneNumber;
import com.tsi.kidsmed.logic.FrequencyChips;
import com.tsi.kidsmed.logic.BackupVersions;
import com.tsi.kidsmed.logic.PhotoMigration;
import com.tsi.kidsmed.logic.PhotoCrypto;
import com.tsi.kidsmed.logic.Failure;
import com.tsi.kidsmed.logic.Entry;
import com.tsi.kidsmed.logic.Files;
import com.tsi.kidsmed.logic.ImageMath;
import com.tsi.kidsmed.logic.MonthGrouper;
import com.tsi.kidsmed.logic.ProfileText;
import com.tsi.kidsmed.logic.ReminderPlanner;
import com.tsi.kidsmed.logic.SwapTransaction;
import com.tsi.kidsmed.logic.TextMatch;
import com.tsi.kidsmed.logic.VaccineSchedule;
import com.tsi.kidsmed.logic.Validator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PushbackInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Plain-JVM tests for the logic package. Exits with status 1 on any failure. */
public class LogicTests {
    private static int passed;
    private static int failed;
    private static File root;

    public static void main(String[] args) throws Exception {
        root = java.nio.file.Files.createTempDirectory("kidsmed").toFile();
        try {
            dates();
            doseHistoryTests();
            profile();
            catalogue();
            validation();
            grouping();
            matching();
            vaccines();
            reminders();
            images();
            backup();
            swap();
            edgeCases();
            searchCharacters();
            secrets();
            lock();
            encryption();
            medicines();
            automaticBackup();
            translations();
            photoEncryption();
            versions();
            reminderSync();
            tamil();
            review51();
            review52();
            design52();
            design53();
            review53();
        } finally {
            Files.delete(root);
        }
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Name of each string and plural item, with the format placeholders it takes. */
    private static Map<String, String> strings(String folder) throws Exception {
        org.w3c.dom.Document xml = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(new File("res/" + folder + "/strings.xml"));
        Map<String, String> result = new java.util.TreeMap<String, String>();
        org.w3c.dom.NodeList nodes = xml.getDocumentElement().getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            org.w3c.dom.Element element = (org.w3c.dom.Element) nodes.item(i);
            if (element.getTagName().equals("plurals")) {
                continue;
            }
            String name = element.getTagName().equals("item")
                    ? ((org.w3c.dom.Element) element.getParentNode()).getAttribute("name")
                            + "#" + element.getAttribute("quantity")
                    : element.getAttribute("name");
            List<String> placeholders = new ArrayList<String>();
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("%(\\d\\$)?[a-zA-Z%]").matcher(element.getTextContent());
            while (m.find()) {
                placeholders.add(m.group());
            }
            java.util.Collections.sort(placeholders);
            check("unique " + folder + " " + name,
                    result.put(name, placeholders.toString()) == null);
            check("not blank " + folder + " " + name,
                    !element.getTextContent().trim().isEmpty());
        }
        return result;
    }

    private static void translations() throws Exception {
        Map<String, String> english = strings("values");
        Map<String, String> tamil = strings("values-ta");
        equal("same string keys", english.keySet(), tamil.keySet());
        for (String name : english.keySet()) {
            equal("placeholders of " + name, english.get(name), tamil.get(name));
        }
        for (Failure.Reason reason : Failure.Reason.values()) {
            String name = "fail_" + reason.name().toLowerCase(java.util.Locale.ROOT);
            check("string for " + reason, english.containsKey(name));
        }
    }

    private static void tamil() {
        check("Tamil search", TextMatch.search("\u0b95\u0bbe\u0baf\u0bcd",
                "\u0b95\u0bbe\u0baf\u0bcd\u0b9a\u0bcd\u0b9a\u0bb2\u0bcd"));
        check("Tamil avoid", TextMatch.matchesAvoid(
                "\u0bae\u0bb0\u0bc1\u0ba8\u0bcd\u0ba4\u0bc1 100", "\u0bae\u0bb0\u0bc1\u0ba8\u0bcd\u0ba4\u0bc1"));
        equal("Tamil initial keeps its vowel sign", "\u0bae\u0bc0",
                ProfileText.initials("\u0bae\u0bc0\u0ba9\u0bbe"));
    }

    private static byte[] bytes(int length, int seed) {
        byte[] data = new byte[length];
        new java.util.Random(seed).nextBytes(data);
        return data;
    }

    private static byte[] encryptBytes(byte[] plain, byte[] key) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PhotoCrypto.encrypt(new java.io.ByteArrayInputStream(plain), out, key);
        return out.toByteArray();
    }

    /** Null when the data was rejected. */
    private static byte[] decryptBytes(byte[] sealed, byte[] key) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PhotoCrypto.decrypt(new java.io.ByteArrayInputStream(sealed), out, key);
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private static void photoEncryption() throws IOException {
        byte[] key = PhotoCrypto.newKey();
        int chunk = 64 * 1024;
        for (int length : new int[] {0, 1, 1000, chunk - 1, chunk, chunk + 1, 3 * chunk,
                3 * chunk + 17}) {
            byte[] plain = bytes(length, length);
            byte[] sealed = encryptBytes(plain, key);
            check("round trip " + length, Arrays.equals(plain, decryptBytes(sealed, key)));
            check("marker " + length, PhotoCrypto.isEncrypted(sealed, sealed.length));
            check("not plain text " + length, length < 100
                    || !new String(sealed, "ISO-8859-1").contains(
                            new String(plain, 50, 40, "ISO-8859-1")));
        }
        byte[] plain = bytes(3 * chunk + 5, 7);
        byte[] sealed = encryptBytes(plain, key);
        check("wrong key", decryptBytes(sealed, PhotoCrypto.newKey()) == null);
        byte[] flipped = sealed.clone();
        flipped[flipped.length / 2] ^= 1;
        check("flipped bit", decryptBytes(flipped, key) == null);
        check("cut in the middle", decryptBytes(Arrays.copyOf(sealed, sealed.length - 30), key)
                == null);
        // Cutting at a chunk boundary must not look like a complete file.
        int firstChunk = 16 + 1 + 4 + chunk + 16;
        check("cut at a boundary", decryptBytes(Arrays.copyOf(sealed, firstChunk), key) == null);
        check("extra bytes", decryptBytes(Arrays.copyOf(sealed, sealed.length + 1), key) == null);
        check("plain is not marked", !PhotoCrypto.isEncrypted(new byte[] {(byte) 0xff, (byte) 0xd8,
                (byte) 0xff, (byte) 0xe0, 0, 0x10, 'J', 'F', 'I', 'F'}, 10));
        check("two encryptions differ", !Arrays.equals(sealed, encryptBytes(plain, key)));

        // Backups hold plain photos: the opener decrypts what the phone stored.
        File photos = new File(root, "bk-photos");
        photos.mkdirs();
        write("bk-photos/a.jpg", "plain one");
        Files.copy(new java.io.ByteArrayInputStream(encryptBytes("sealed two".getBytes("UTF-8"),
                key)), new java.io.FileOutputStream(new File(photos, "b.jpg")));
        File db = write("bk.db", "database");
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        final byte[] fixed = key;
        BackupArchive.write(db, photos, archive, new BackupArchive.Opener() {
            @Override
            public java.io.InputStream open(File file) throws IOException {
                if (!PhotoMigration.isEncrypted(file)) {
                    return new java.io.FileInputStream(file);
                }
                ByteArrayOutputStream plainOut = new ByteArrayOutputStream();
                java.io.InputStream in = new java.io.FileInputStream(file);
                try {
                    PhotoCrypto.decrypt(in, plainOut, fixed);
                } finally {
                    in.close();
                }
                return new java.io.ByteArrayInputStream(plainOut.toByteArray());
            }
        });
        BackupArchive.verify(new java.io.ByteArrayInputStream(archive.toByteArray()));
        check("archive verifies", true);
        File stagedDb = new File(root, "st.db");
        File stagedPhotos = new File(root, "st-photos");
        BackupArchive.extract(new java.io.ByteArrayInputStream(archive.toByteArray()), stagedDb,
                stagedPhotos, 1 << 20);
        equal("backup holds plain photo", "sealed two", read(new File(stagedPhotos, "b.jpg")));
        byte[] broken = archive.toByteArray();
        try {
            BackupArchive.verify(new java.io.ByteArrayInputStream(
                    Arrays.copyOf(broken, broken.length / 2)));
            check("truncated archive rejected", false);
        } catch (IOException expected) {
            check("truncated archive rejected", true);
        }

        // A kept key opens an automatic backup without the password.
        BackupCrypto.Key kept = BackupCrypto.deriveKey("password1".toCharArray());
        ByteArrayOutputStream sealedArchive = new ByteArrayOutputStream();
        BackupCrypto.Encryptor enc = BackupCrypto.encrypt(sealedArchive, kept);
        enc.write(archive.toByteArray());
        enc.finish();
        BackupArchive.verify(BackupCrypto.decrypt(
                new java.io.ByteArrayInputStream(sealedArchive.toByteArray()), kept));
        check("kept key verifies", true);
        try {
            BackupArchive.verify(BackupCrypto.decrypt(new java.io.ByteArrayInputStream(
                    sealedArchive.toByteArray()),
                    new BackupCrypto.Key(kept.salt, kept.iterations, PhotoCrypto.newKey())));
            check("wrong kept key rejected", false);
        } catch (IOException expected) {
            check("wrong kept key rejected", true);
        }
        migration(key);
    }

    private static void migration(final byte[] key) throws IOException {
        File photos = new File(root, "mig/photos");
        File temp = new File(root, "mig/tmp");
        photos.mkdirs();
        temp.mkdirs();
        byte[][] originals = {bytes(5000, 1), bytes(200000, 2), bytes(0, 3)};
        for (int i = 0; i < originals.length; i++) {
            Files.copy(new java.io.ByteArrayInputStream(originals[i]),
                    new java.io.FileOutputStream(new File(photos, "p" + i + ".jpg")));
        }
        // A half-made copy from an interrupted run is thrown away and does not matter.
        write("mig/tmp/p1.jpg.tmp", "half");
        final List<String> steps = new ArrayList<String>();
        int converted = PhotoMigration.run(photos, temp, key, new PhotoMigration.Progress() {
            @Override
            public void done(int finished, int total) {
                steps.add(finished + "/" + total);
            }
        });
        equal("converted", 3, converted);
        equal("progress", "[1/3, 2/3, 3/3]", steps.toString().replaceAll(" ", " "));
        for (int i = 0; i < originals.length; i++) {
            File file = new File(photos, "p" + i + ".jpg");
            check("encrypted " + i, PhotoMigration.isEncrypted(file));
            ByteArrayOutputStream plain = new ByteArrayOutputStream();
            java.io.InputStream in = new java.io.FileInputStream(file);
            PhotoCrypto.decrypt(in, plain, key);
            in.close();
            check("same content " + i, Arrays.equals(originals[i], plain.toByteArray()));
        }
        check("temp folder empty", temp.listFiles().length == 0);
        equal("second run does nothing", 0, PhotoMigration.run(photos, temp, key, null));

        // A conversion that cannot be verified leaves the plain file exactly as it was.
        File other = new File(root, "mig2/photos");
        other.mkdirs();
        byte[] original = bytes(3000, 9);
        Files.copy(new java.io.ByteArrayInputStream(original),
                new java.io.FileOutputStream(new File(other, "x.jpg")));
        try {
            PhotoMigration.run(other, new File(root, "mig2/tmp"), key,
                    new PhotoMigration.Sealer() {
                        @Override
                        public void seal(java.io.InputStream plain, java.io.OutputStream target)
                                throws IOException {
                            ByteArrayOutputStream good = new ByteArrayOutputStream();
                            PhotoCrypto.encrypt(plain, good, key);
                            byte[] bad = good.toByteArray();
                            bad[bad.length - 3] ^= 1;
                            target.write(bad);
                        }
                    }, null);
            check("bad copy rejected", false);
        } catch (Failure expected) {
            equal("bad copy reason", Failure.Reason.PHOTO_NOT_VERIFIED, expected.reason);
        }
        check("plain kept after failure", !PhotoMigration.isEncrypted(new File(other, "x.jpg"))
                && Arrays.equals(original, java.nio.file.Files.readAllBytes(
                        new File(other, "x.jpg").toPath())));
        check("no temp left", new File(root, "mig2/tmp").listFiles().length == 0);
        // A sealer that fails halfway (full disk) also leaves the plain file alone.
        try {
            PhotoMigration.run(other, new File(root, "mig2/tmp"), key,
                    new PhotoMigration.Sealer() {
                        @Override
                        public void seal(java.io.InputStream plain, java.io.OutputStream target)
                                throws IOException {
                            target.write(1);
                            throw new IOException("disk full");
                        }
                    }, null);
            check("failing copy rejected", false);
        } catch (IOException expected) {
            check("failing copy rejected", true);
        }
        check("plain kept after write error", !PhotoMigration.isEncrypted(
                new File(other, "x.jpg")));
        // Resumed with the real encryption it completes.
        equal("resumed", 1, PhotoMigration.run(other, new File(root, "mig2/tmp"), key, null));
        check("resumed file encrypted", PhotoMigration.isEncrypted(new File(other, "x.jpg")));
    }

    private static void versions() {
        String a = BackupVersions.name(2026, 12, 1, 8, 5, 9);
        equal("version name", "FamilyHealthRecord-auto-20261201-080509.fhrbackup", a);
        check("ours", BackupVersions.isOurs(a));
        check("not ours: other file", !BackupVersions.isOurs("holiday.jpg"));
        check("not ours: old single file", !BackupVersions.isOurs("FamilyHealthRecord-auto.fhrbackup"));
        check("ours with provider suffix", BackupVersions.isOurs(
                "FamilyHealthRecord-auto-20261201-080509 (1).fhrbackup"));
        equal("stamp", "2026-12-01 08:05", BackupVersions.stamp(a));
        equal("no stamp", "", BackupVersions.stamp("x"));
        List<String> names = new ArrayList<String>(Arrays.asList(
                BackupVersions.name(2026, 12, 3, 8, 0, 0), "notes.txt",
                BackupVersions.name(2026, 12, 1, 8, 0, 0), BackupVersions.name(2026, 12, 4, 8, 0, 0),
                BackupVersions.name(2026, 11, 30, 23, 59, 59)));
        equal("newest first", BackupVersions.name(2026, 12, 4, 8, 0, 0),
                BackupVersions.newestFirst(names).get(0));
        List<String> doomed = BackupVersions.toDelete(names, BackupVersions.name(2026, 12, 4, 8, 0, 0));
        equal("oldest go", "[" + BackupVersions.name(2026, 11, 30, 23, 59, 59) + "]",
                doomed.toString());
        check("other files stay", !doomed.contains("notes.txt"));
        equal("three are kept", 0, BackupVersions.toDelete(
                names.subList(0, 3), BackupVersions.name(2026, 12, 3, 8, 0, 0)).size());
        equal("nothing at two", 0, BackupVersions.toDelete(Arrays.asList(a), a).size());
    }

    private static void reminderSync() {
        equal("follows the medicine", "Ibuprofen", ReminderSync.follow("Paracetamol ",
                "Paracetamol", "Ibuprofen"));
        equal("keeps its own value", "2 tablets", ReminderSync.follow("2 tablets", "5 ml",
                "10 ml"));
        equal("empty follows", "5 ml", ReminderSync.follow("", "", "5 ml"));
        // Changing the times plans other alarms: the old ones are no longer in the set.
        TimeZone zone = TimeZone.getTimeZone("UTC");
        long now = Dates.today().isEmpty() ? 0 : 1767225600000L; // 2026-01-01 00:00 UTC
        String before = MedicinePlanner.nextDate("2026-01-01", "2026-01-10", "08:00", now, zone);
        String after = MedicinePlanner.nextDate("2026-01-01", "2026-01-10", "21:30", now, zone);
        check("alarm key changes with the time", !MedicinePlanner.key(1, before, "08:00")
                .equals(MedicinePlanner.key(1, after, "21:30")));
        check("trigger moves with the time", MedicinePlanner.triggerAt(before, "08:00", zone)
                != MedicinePlanner.triggerAt(after, "21:30", zone));
        equal("ended reminder plans nothing", null,
                MedicinePlanner.nextDate("2026-01-01", "2026-01-02", "08:00", now + 5 * 86400000L,
                        zone));
    }

    /** Writes a plain photo file of the given content. */
    private static File plainPhoto(File dir, String name, byte[] content) throws IOException {
        dir.mkdirs();
        File file = new File(dir, name);
        FileOutputStream out = new FileOutputStream(file);
        out.write(content);
        out.close();
        return file;
    }

    /** Decrypts a stored file; null if it is not decryptable with the key. */
    private static byte[] unseal(File file, byte[] key) throws IOException {
        return decryptBytes(java.nio.file.Files.readAllBytes(file.toPath()), key);
    }

    /** Opens a stored photo as the app does for a backup: encrypted ones are decrypted. */
    private static BackupArchive.Opener opening(final byte[] key) {
        return new BackupArchive.Opener() {
            @Override
            public java.io.InputStream open(File file) throws IOException {
                if (!PhotoMigration.isEncrypted(file)) {
                    return new java.io.FileInputStream(file);
                }
                byte[] plain = unseal(file, key);
                if (plain == null) {
                    throw new Failure(Failure.Reason.PHOTO_KEY_LOST);
                }
                return new ByteArrayInputStream(plain);
            }
        };
    }

    /** Version 5.2 review: Tamil text must not be letter-spaced; next-dose corners. */
    private static void review52() throws IOException {
        String tamil = new String(java.nio.file.Files.readAllBytes(
                new File("res/values-ta/styles.xml").toPath()), "UTF-8");
        check("Tamil section style exists", tamil.contains("Text_Section"));
        check("Tamil section style has no letter spacing", !tamil.contains("letterSpacing\""));
        long min = 60000L;
        long now = 1000000000L;
        List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        slots.add(new NextDose.Slot(now - 119 * min, false));
        equal("just inside the late window", 0, NextDose.pick(slots, now));
        slots.set(0, new NextDose.Slot(now - 121 * min, false));
        equal("just outside the late window", -1, NextDose.pick(slots, now));
        slots.set(0, new NextDose.Slot(now, false));
        equal("a dose due exactly now", 0, NextDose.pick(slots, now));
    }

    /** Version 5.1 review: migration corners, backup between phones, version rotation. */
    private static void review51() throws IOException {
        byte[] key = PhotoCrypto.newKey();
        byte[] other = PhotoCrypto.newKey();
        for (int length = 0; length < PhotoCrypto.magicLength(); length++) {
            check("short data is not marked " + length,
                    !PhotoCrypto.isEncrypted(new byte[length], length));
        }

        // A file that is already encrypted is left alone, even under another key.
        File photos = new File(root, "r51/photos");
        File temp = new File(root, "r51/tmp");
        byte[] foreign = encryptBytes(bytes(900, 5), other);
        File done = plainPhoto(photos, "done.jpg", foreign);
        // Names that could be mistaken for the temporary copy of another file.
        byte[] first = bytes(4000, 11);
        byte[] second = bytes(3000, 12);
        File a = plainPhoto(photos, "x.jpg", first);
        File b = plainPhoto(photos, "x.jpg.tmp", second);
        // A photo whose first bytes look like the marker's start, but are not all of it.
        byte[] nearlyMarked = bytes(500, 13);
        System.arraycopy(new byte[] {'K', 'M', 'R', 'P', 'H', 'T', '0'}, 0, nearlyMarked, 0, 7);
        nearlyMarked[7] = '2';
        File near = plainPhoto(photos, "near.jpg", nearlyMarked);
        equal("three are pending", 3, PhotoMigration.pending(photos).size());
        equal("converted", 3, PhotoMigration.run(photos, temp, key, null));
        check("foreign file untouched", Arrays.equals(foreign,
                java.nio.file.Files.readAllBytes(done.toPath())));
        check("x.jpg content", Arrays.equals(first, unseal(a, key)));
        check("x.jpg.tmp content", Arrays.equals(second, unseal(b, key)));
        check("near-marker content", Arrays.equals(nearlyMarked, unseal(near, key)));
        check("temp empty", temp.listFiles().length == 0);

        // A power cut after the sealed copy was written and before the rename: the next run
        // starts from the plain file and finishes.
        File cut = new File(root, "r51/cut/photos");
        byte[] precious = bytes(70000, 14);
        File original = plainPhoto(cut, "p.jpg", precious);
        File cutTemp = new File(root, "r51/cut/tmp");
        plainPhoto(cutTemp, "p.jpg.tmp", encryptBytes(precious, key));
        check("plain after the cut", Arrays.equals(precious,
                java.nio.file.Files.readAllBytes(original.toPath())));
        equal("finished after the cut", 1, PhotoMigration.run(cut, cutTemp, key, null));
        check("same photo afterwards", Arrays.equals(precious, unseal(original, key)));

        // A file that cannot be read stops the run and changes nothing else.
        File mixed = new File(root, "r51/mixed/photos");
        File one = plainPhoto(mixed, "one.jpg", bytes(100, 15));
        PhotoMigration.run(mixed, new File(root, "r51/mixed/tmp"), key, null);
        byte[] sealedOne = java.nio.file.Files.readAllBytes(one.toPath());
        equal("nothing more to do", 0, PhotoMigration.run(mixed,
                new File(root, "r51/mixed/tmp"), key, null));
        check("sealed file not rewritten", Arrays.equals(sealedOne,
                java.nio.file.Files.readAllBytes(one.toPath())));

        // A backup moves to another phone: plain photos in the file, the new key on arrival.
        byte[] picture = bytes(150000, 16);
        byte[] document = bytes(20, 17);
        File phoneA = new File(root, "r51/phoneA");
        plainPhoto(phoneA, "pic.jpg", picture);
        plainPhoto(phoneA, "doc.pdf", document);
        PhotoMigration.run(phoneA, new File(root, "r51/phoneA-tmp"), key, null);
        File db = write("r51/data.db", "database");
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        BackupArchive.write(db, phoneA, archive, opening(key));
        File staged = new File(root, "r51/staged");
        BackupArchive.extract(new ByteArrayInputStream(archive.toByteArray()),
                new File(root, "r51/staged.db"), staged, 1 << 24);
        check("backup holds the plain picture", Arrays.equals(picture,
                java.nio.file.Files.readAllBytes(new File(staged, "pic.jpg").toPath())));
        byte[] phoneBKey = PhotoCrypto.newKey();
        equal("encrypted for the new phone", 2, PhotoMigration.run(staged,
                new File(root, "r51/staged-tmp"), phoneBKey, null));
        check("new phone reads the picture", Arrays.equals(picture,
                unseal(new File(staged, "pic.jpg"), phoneBKey)));
        check("new phone reads the document", Arrays.equals(document,
                unseal(new File(staged, "doc.pdf"), phoneBKey)));
        check("old phone key does not open the restored picture",
                unseal(new File(staged, "pic.jpg"), key) == null);

        // A backup made by app 5.0 (plain photos, same format) restores the same way.
        File old = new File(root, "r51/old50");
        plainPhoto(old, "legacy.jpg", picture);
        ByteArrayOutputStream legacy = new ByteArrayOutputStream();
        BackupArchive.write(db, old, legacy);
        File legacyStaged = new File(root, "r51/legacy-staged");
        BackupArchive.extract(new ByteArrayInputStream(legacy.toByteArray()),
                new File(root, "r51/legacy.db"), legacyStaged, 1 << 24);
        PhotoMigration.run(legacyStaged, new File(root, "r51/legacy-tmp"), phoneBKey, null);
        check("5.0 backup restored and encrypted", Arrays.equals(picture,
                unseal(new File(legacyStaged, "legacy.jpg"), phoneBKey)));

        // A backup is never made from photos that cannot be opened: no silent gaps.
        try {
            BackupArchive.write(db, phoneA, new ByteArrayOutputStream(), opening(other));
            check("lost key stops the backup", false);
        } catch (Failure expected) {
            equal("lost key reason", Failure.Reason.PHOTO_KEY_LOST, expected.reason);
        }

        // A failed re-encryption of restored photos throws before anything live is touched.
        File live = new File(root, "r51/live");
        File liveFile = plainPhoto(live, "keep.jpg", bytes(100, 18));
        File failing = new File(root, "r51/failing");
        plainPhoto(failing, "n.jpg", bytes(100, 19));
        try {
            PhotoMigration.run(failing, new File(root, "r51/failing-tmp"), key,
                    new PhotoMigration.Sealer() {
                        @Override
                        public void seal(java.io.InputStream plain, java.io.OutputStream target)
                                throws IOException {
                            throw new IOException("no space left");
                        }
                    }, null);
            check("failing restore step throws", false);
        } catch (IOException expected) {
            check("failing restore step throws", true);
        }
        check("live photo untouched", liveFile.length() == 100 && !PhotoMigration.isEncrypted(liveFile));

        // Backup versions: only our own names, the newest three stay, whatever the clock did.
        java.util.Random random = new java.util.Random(51);
        for (int round = 0; round < 300; round++) {
            List<String> names = new ArrayList<String>();
            int count = random.nextInt(9);
            for (int i = 0; i < count; i++) {
                names.add(BackupVersions.name(2026, 1 + random.nextInt(12), 1 + random.nextInt(28),
                        random.nextInt(24), random.nextInt(60), random.nextInt(60)));
            }
            names.add("notes.txt");
            names.add("FamilyHealthRecord-auto-20260101-000000.fhrbackup.bak");
            names.add("xFamilyHealthRecord-auto-20260101-000000.fhrbackup");
            names.add("FamilyHealthRecord-20261201.fhrbackup");
            names.add("FamilyHealthRecord-auto.fhrbackup");
            if (count > 0) {
                names.add(names.get(0) + "x");
            }
            String newest = count == 0 ? "none" : names.get(random.nextInt(count));
            List<String> doomed = BackupVersions.toDelete(names, newest);
            boolean allOurs = true;
            for (String name : doomed) {
                allOurs &= BackupVersions.isOurs(name);
            }
            check("only our own files are deleted " + round, allOurs);
            check("the new file is never deleted " + round, !doomed.contains(newest));
            int ours = BackupVersions.newestFirst(names).size();
            check("three stay " + round, ours - doomed.size() >= Math.min(ours,
                    BackupVersions.KEEP));
            List<String> best = BackupVersions.newestFirst(names);
            for (int i = 0; i < Math.min(BackupVersions.KEEP, best.size()); i++) {
                check("the newest " + (i + 1) + " is kept " + round,
                        !doomed.contains(best.get(i)));
            }
        }
    }

    // ---- Version 5.2: design tokens, next dose, quick fill, paused reminders, clock style ----

    private static Map<String, String> colors() throws Exception {
        org.w3c.dom.Document xml = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(new File("res/values/colors.xml"));
        Map<String, String> result = new java.util.TreeMap<String, String>();
        org.w3c.dom.NodeList nodes = xml.getDocumentElement().getElementsByTagName("color");
        for (int i = 0; i < nodes.getLength(); i++) {
            org.w3c.dom.Element e = (org.w3c.dom.Element) nodes.item(i);
            result.put(e.getAttribute("name"), e.getTextContent().trim());
        }
        return result;
    }

    /** WCAG relative luminance of #RRGGBB. */
    private static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(hex.length() - 6), 16);
        double[] channel = {(rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255};
        for (int i = 0; i < 3; i++) {
            double c = channel[i] / 255.0;
            channel[i] = c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * channel[0] + 0.7152 * channel[1] + 0.0722 * channel[2];
    }

    private static double contrast(String a, String b) {
        double x = luminance(a);
        double y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    // ---- 5.8: dose history ----
    private static void doseHistoryTests() {
        long now = 100L * 60 * 60 * 1000;
        long hour = 60L * 60 * 1000;
        java.util.List<NextDose.Slot> slots = new java.util.ArrayList<NextDose.Slot>();
        slots.add(new NextDose.Slot(now - 5 * hour, true));
        slots.add(new NextDose.Slot(now - 4 * hour, false));
        slots.add(new NextDose.Slot(now - hour, false));
        slots.add(new NextDose.Slot(now + hour, false));
        com.tsi.kidsmed.logic.DoseHistory.Day d = com.tsi.kidsmed.logic.DoseHistory.day("2026-12-24", slots, now);
        equal("history planned", 4, d.planned);
        equal("history taken", 1, d.taken);
        equal("history missed (more than 2 h late)", 1, d.missed);
        equal("history pending (late under 2 h or ahead)", 2, d.pending);
        com.tsi.kidsmed.logic.DoseHistory.Day empty = com.tsi.kidsmed.logic.DoseHistory.day("2026-12-23", new java.util.ArrayList<NextDose.Slot>(), now);
        equal("history empty planned", 0, empty.planned);
        java.util.List<com.tsi.kidsmed.logic.DoseHistory.Day> days = new java.util.ArrayList<com.tsi.kidsmed.logic.DoseHistory.Day>();
        days.add(d); days.add(empty);
        int[] totals = com.tsi.kidsmed.logic.DoseHistory.totals(days);
        equal("totals taken", 1, totals[0]);
        equal("totals due ignores pending", 2, totals[1]);
        equal("percent", 50, com.tsi.kidsmed.logic.DoseHistory.percent(1, 2));
        equal("percent rounds down", 66, com.tsi.kidsmed.logic.DoseHistory.percent(2, 3));
        equal("percent none due", 0, com.tsi.kidsmed.logic.DoseHistory.percent(0, 0));
        equal("percent capped", 100, com.tsi.kidsmed.logic.DoseHistory.percent(5, 3));
    }

    // ---- 5.3: header text builders, backup header state, contrast of the new tokens ----

    /** Words over the string resources of one language; plural rule: 1 is "one". */
    private static Words words(final String folder) throws Exception {
        final Map<String, String> strings = new java.util.HashMap<String, String>();
        final Map<String, String[]> plurals = new java.util.HashMap<String, String[]>();
        org.w3c.dom.Document xml = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(new File("res/" + folder + "/strings.xml"));
        org.w3c.dom.NodeList list = xml.getDocumentElement().getChildNodes();
        for (int i = 0; i < list.getLength(); i++) {
            if (!(list.item(i) instanceof org.w3c.dom.Element)) {
                continue;
            }
            org.w3c.dom.Element e = (org.w3c.dom.Element) list.item(i);
            if (e.getTagName().equals("string")) {
                strings.put(e.getAttribute("name"), unescape(e.getTextContent()));
            } else if (e.getTagName().equals("plurals")) {
                String[] items = new String[2];
                org.w3c.dom.NodeList kids = e.getElementsByTagName("item");
                for (int k = 0; k < kids.getLength(); k++) {
                    org.w3c.dom.Element item = (org.w3c.dom.Element) kids.item(k);
                    items["one".equals(item.getAttribute("quantity")) ? 0 : 1] =
                            unescape(item.getTextContent());
                }
                plurals.put(e.getAttribute("name"), items);
            }
        }
        return new Words() {
            @Override
            public String text(String key, Object... args) {
                check("string exists in " + folder + ": " + key, strings.containsKey(key));
                return String.format(strings.get(key), args);
            }

            @Override
            public String plural(String key, int count) {
                check("plural exists in " + folder + ": " + key, plurals.containsKey(key));
                return String.format(plurals.get(key)[count == 1 ? 0 : 1], count);
            }
        };
    }

    private static String unescape(String raw) {
        return raw.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n");
    }

    /** Version 5.3 review: honest dose header, backups dated in the future, dial safety. */
    private static void review53() throws Exception {
        Words en = words("values");
        Words ta = words("values-ta");
        TimeZone ist = TimeZone.getTimeZone("Asia/Kolkata");
        equal("a missed dose is not 'left'", "1 dose missed today", HeaderText.homeTitle(en, 3, 2, 1));
        equal("left excludes missed", "1 dose left today", HeaderText.homeTitle(en, 3, 1, 1));
        equal("two missed", "2 doses missed today", HeaderText.homeTitle(en, 4, 2, 2));
        equal("all taken needs no missed", "All doses taken today", HeaderText.homeTitle(en, 3, 3, 0));
        equal("missed cannot exceed untaken", "All doses taken today", HeaderText.homeTitle(en, 2, 2, 5));
        equal("progress names the missed dose", "2 of 3 taken \u00b7 1 dose missed today",
                HeaderText.homeProgress(en, 3, 2, 1));
        equal("progress without missed", "2 of 3 taken", HeaderText.homeProgress(en, 3, 2, 0));
        check("Tamil missed has the count", HeaderText.homeTitle(ta, 3, 2, 1).contains("1")
                && !HeaderText.homeTitle(ta, 3, 2, 1).equals(HeaderText.homeTitle(en, 3, 2, 1)));
        long now = 1000000000L;
        long hour = 3600000L;
        java.util.List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        slots.add(new NextDose.Slot(now - 3 * hour, false));
        slots.add(new NextDose.Slot(now - hour, false));
        slots.add(new NextDose.Slot(now - 5 * hour, true));
        slots.add(new NextDose.Slot(now + hour, false));
        equal("missed count", 1, NextDose.missed(slots, now));
        equal("missed exactly at the window is not missed", 0, NextDose.missed(
                java.util.Arrays.asList(new NextDose.Slot(now - NextDose.LATE_WINDOW_MILLIS, false)), now));

        long today = MedicinePlanner.triggerAt("2026-12-22", "00:00", ist) + 15L * 3600 * 1000;
        BackupHeader future = BackupHeader.of("2027-01-05", 0, false, today, ist);
        check("a manual backup dated in the future is not safe", !future.safe);
        BackupHeader futureAuto = BackupHeader.of("", today + 5 * 24 * hour, false, today, ist);
        check("an automatic backup stamped in the future is not safe", !futureAuto.safe);
        BackupHeader mixed = BackupHeader.of("2026-12-20", today + 5 * 24 * hour, false, today, ist);
        check("a real recent backup still counts beside a future stamp", mixed.safe
                && mixed.date.equals("2026-12-20"));
        check("future date counts as no backup", BackupAge.days("2027-01-05", "2026-12-22") == -1);
        check("future date is due", BackupAge.isDue("2027-01-05", "2026-12-22"));
        BackupHeader old = BackupHeader.of("2026-11-20", 0, false, today, ist);
        check("exactly 32 days old is not safe", !old.safe);

        // Member age text: never "null", "0 years" or a future birth date.
        equal("no birth date", "", HeaderText.age(en, "", "2026-12-22"));
        equal("future birth date", "", HeaderText.age(en, "2027-01-01", "2026-12-22"));
        equal("born yesterday", "1 day", HeaderText.age(en, "2026-12-21", "2026-12-22"));
        equal("two months", "2 months", HeaderText.age(en, "2026-10-22", "2026-12-22"));
        equal("17 months", "17 months", HeaderText.age(en, "2025-07-10", "2026-12-22"));
        equal("birthday today", "6 years", HeaderText.age(en, "2020-12-22", "2026-12-22"));
        equal("day before birthday", "5 years", HeaderText.age(en, "2020-12-23", "2026-12-22"));
        check("member line has no null", !HeaderText.memberLine(en, "", "2026-12-22", 0, 0).contains("null")
                && !HeaderText.memberLine(en, "garbage", "2026-12-22", 1, 0).contains("null"));

        // Dialler: only digits, spaces and a leading plus; never a USSD code.
        equal("plain number", "+91 98765 43210", PhoneNumber.dialable(" +91 98765 43210 "));
        equal("hash and star removed", "123", PhoneNumber.dialable("*#123#"));
        equal("a service code becomes plain digits", "06", PhoneNumber.dialable("*#06#"));
        equal("only symbols", "", PhoneNumber.dialable("*#*#"));
        equal("dashes and brackets", "04412345678", PhoneNumber.dialable("(044)-12345678"));
        equal("plus only at the start", "911", PhoneNumber.dialable("9+11"));
        equal("empty", "", PhoneNumber.dialable(""));
        equal("null", "", PhoneNumber.dialable(null));
        equal("pause characters removed", "5551234", PhoneNumber.dialable("555,1234;"));
    }

    private static void design53() throws Exception {
        Words en = words("values");
        Words ta = words("values-ta");
        // Home title: plural forms and the three states.
        equal("home 1 left", "1 dose left today", HeaderText.homeTitle(en, 3, 2));
        equal("home 2 left", "2 doses left today", HeaderText.homeTitle(en, 3, 1));
        equal("home all taken", "All doses taken today", HeaderText.homeTitle(en, 3, 3));
        equal("home idle title", "Family health", HeaderText.homeTitle(en, 0, 0));
        check("home TA differs", !HeaderText.homeTitle(ta, 3, 1).equals(
                HeaderText.homeTitle(en, 3, 1)));
        check("home TA has the count", HeaderText.homeTitle(ta, 3, 1).contains("2"));
        check("home TA idle differs", !HeaderText.homeTitle(ta, 0, 0).equals("Family health"));
        // Line.
        equal("home line", "Next up: Syrup for Asha at 8:00 PM",
                HeaderText.homeLine(en, true, "Syrup", "Asha", "8:00 PM"));
        equal("home line empty when nothing is next", "",
                HeaderText.homeLine(en, true, "", "", ""));
        equal("home line without members", "Add your first family member",
                HeaderText.homeLine(en, false, "", "", ""));
        check("home line TA has the medicine, member and time",
                HeaderText.homeLine(ta, true, "Syrup", "Asha", "20:00").contains("Syrup")
                && HeaderText.homeLine(ta, true, "Syrup", "Asha", "20:00").contains("Asha")
                && HeaderText.homeLine(ta, true, "Syrup", "Asha", "20:00").contains("20:00"));
        // Progress: only with planned doses; never above 100 percent.
        equal("progress", "2 of 4 taken", HeaderText.homeProgress(en, 4, 2));
        equal("progress none", "", HeaderText.homeProgress(en, 0, 0));
        equal("percent half", 50, HeaderText.percent(4, 2));
        equal("percent none", 0, HeaderText.percent(0, 0));
        equal("percent capped", 100, HeaderText.percent(2, 5));
        // Eyebrow: capitals in English, localized without capitals in Tamil.
        TimeZone ist = TimeZone.getTimeZone("Asia/Calcutta");
        long tuesday = MedicinePlanner.triggerAt("2026-12-22", "00:00", ist) + 10L * 3600 * 1000;
        equal("eyebrow EN", "TUESDAY, 22 DEC",
                HeaderText.eyebrow(tuesday, ist, java.util.Locale.ENGLISH));
        check("eyebrow TA is not the English text", !HeaderText.eyebrow(tuesday, ist,
                new java.util.Locale("ta")).equals("TUESDAY, 22 DEC"));
        // Member title, line and age.
        equal("member title", "Asha's health", HeaderText.memberTitle(en, "Asha"));
        check("member title TA has the name", HeaderText.memberTitle(ta, "Asha").contains("Asha"));
        equal("age years", "5 years", HeaderText.age(en, "2021-06-01", "2026-12-22"));
        equal("age under two shows months", "18 months",
                HeaderText.age(en, "2025-06-10", "2026-12-22"));
        equal("member line", "5 years \u00b7 3 visits \u00b7 2 vaccines due",
                HeaderText.memberLine(en, "2021-06-01", "2026-12-22", 3, 2));
        equal("member line omits zero vaccines", "5 years \u00b7 0 visits",
                HeaderText.memberLine(en, "2021-06-01", "2026-12-22", 0, 0));
        equal("member line 1 visit 1 vaccine", "5 years \u00b7 1 visit \u00b7 1 vaccine due",
                HeaderText.memberLine(en, "2021-06-01", "2026-12-22", 1, 1));
        // Add medicine, reminders and emergency.
        equal("add medicine line", "For Asha \u00b7 from the visit on 15 Dec 2026",
                HeaderText.addMedicineLine(en, "Asha", "15 Dec 2026"));
        equal("add medicine line without visit", "For Asha",
                HeaderText.addMedicineLine(en, "Asha", ""));
        equal("reminders line", "2 active \u00b7 next dose at 8:00 PM",
                HeaderText.remindersLine(en, 2, "8:00 PM"));
        equal("reminders none", "No active reminders", HeaderText.remindersLine(en, 0, ""));
        equal("emergency line", "Show this to a doctor or first responder",
                HeaderText.emergencyLine(en));
        // 12 and 24 hour time as the header shows it.
        equal("12h time", "8:00 PM", MedicinePlanner.display("20:00", false));
        equal("24h time", "20:00", MedicinePlanner.display("20:00", true));

        // Backup header: safe only after a verified backup in the last 30 days and no failure.
        long now = MedicinePlanner.triggerAt("2026-12-22", "00:00", ist) + 15L * 3600 * 1000;
        long today10 = MedicinePlanner.triggerAt("2026-12-22", "00:00", ist) + 10L * 3600 * 1000;
        BackupHeader safe = BackupHeader.of("", today10, false, now, ist);
        equal("backup safe title", "Your records are safe", safe.title(en));
        equal("backup today with time", "Last backup today, 10:00", safe.line(en, "10:00"));
        equal("backup today without time", "Last backup today", safe.line(en, ""));
        BackupHeader yesterday = BackupHeader.of("2026-12-21", 0, false, now, ist);
        check("backup yesterday is safe", yesterday.safe);
        equal("backup yesterday line", "Last backup yesterday", yesterday.line(en, ""));
        BackupHeader dated = BackupHeader.of("2026-12-01", 0, false, now, ist);
        check("backup 21 days old is safe", dated.safe);
        check("backup dated line has the date", dated.line(en, "").contains(Dates.display("2026-12-01")));
        BackupHeader old = BackupHeader.of("2026-10-01", 0, false, now, ist);
        check("backup older than 30 days is not safe", !old.safe);
        equal("backup old title", "Back up your records", old.title(en));
        equal("backup old line", "No recent backup. Create one now.", old.line(en, ""));
        BackupHeader none = BackupHeader.of("", 0, false, now, ist);
        check("no backup is not safe", !none.safe);
        BackupHeader failed = BackupHeader.of("", today10, true, now, ist);
        check("a failed last attempt is not safe", !failed.safe && failed.failed);
        equal("failed title", "Back up your records", failed.title(en));
        check("failed line differs from none", !failed.line(en, "").equals(none.line(en, "")));
        check("backup TA strings differ from EN", !safe.title(ta).equals(safe.title(en))
                && !old.line(ta, "").equals(old.line(en, "")));

        // Contrast of the new token pairs the design asks for.
        Map<String, String> c = colors();
        double indigo = contrast(c.get("action"), "#FFFFFF");
        check(String.format("indigo on white is %.2f (needs 4.5)", indigo), indigo >= 4.5);
        double pressed = contrast(c.get("action_pressed"), "#FFFFFF");
        check(String.format("pressed indigo on white is %.2f", pressed), pressed >= 4.5);
        double tonal = contrast(c.get("on_action_container"), c.get("action_container"));
        check(String.format("tonal text is %.2f", tonal), tonal >= 4.5);
        double header = contrast("#FFFFFF", c.get("primary"));
        check(String.format("white on #00695C is %.2f", header), header >= 4.5);
        // White at 90% over the teal end of the gradient.
        int base = Integer.parseInt(c.get("primary").substring(1), 16);
        int blended = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int channel = (base >> shift) & 255;
            blended |= (int) Math.round(channel * 0.1 + 255 * 0.9) << shift;
        }
        double line = contrast(String.format("#%06X", blended), c.get("primary"));
        check(String.format("white 90%% on #00695C is %.2f (needs 4.5)", line), line >= 4.5);
        double secondary = contrast("#4F6366", "#F6F9F8");
        check(String.format("#4F6366 on #F6F9F8 is %.2f", secondary), secondary >= 4.5);
        double disabled = contrast("#5C7073", "#F6F9F8");
        check(String.format("#5C7073 on #F6F9F8 is %.2f", disabled), disabled >= 4.5);
        double disabledOnNeutral = contrast("#5C7073", "#E3ECEB");
        // Known: 4.34, below 4.5. Disabled controls are exempt from WCAG 1.4.3, so the design
        // token is kept and the value is pinned here and reported.
        check(String.format("#5C7073 on #E3ECEB is %.2f (disabled, exempt; pinned at 4.3)",
                disabledOnNeutral), disabledOnNeutral >= 4.3);
        equal("action token", "#3D4DB7", c.get("action"));
        equal("action pressed token", "#2F3C96", c.get("action_pressed"));
        equal("action container token", "#E8EAFB", c.get("action_container"));
        equal("on action container token", "#263080", c.get("on_action_container"));
        equal("header start", "#003D33", c.get("header_start"));
        equal("switch off outline", "#6F8285", c.get("switch_off"));
    }

    private static void design52() throws Exception {
        Map<String, String> c = colors();
        // The tokens of the design spec.
        equal("primary", "#00695C", c.get("primary"));
        equal("primary container", "#E0F2F1", c.get("primary_container"));
        equal("surface (screen)", "#E8F2F0", c.get("background"));
        equal("card", "#FFFFFF", c.get("surface"));
        equal("hairline", "#DCE5E4", c.get("outline"));
        equal("error", "#B3261E", c.get("danger"));
        equal("error container", "#FCEEEE", c.get("danger_container"));
        equal("taken", "#1B5E20", c.get("status_taken"));
        equal("taken pill", "#E8F5E9", c.get("status_taken_bg"));
        equal("due", "#9A5B00", c.get("status_due"));
        equal("due pill", "#FFF8E1", c.get("status_due_bg"));
        // Text on its background: at least 4.5:1 (WCAG AA for body text).
        String[][] text = {
            {"text", "background"}, {"text", "surface"}, {"text_secondary", "background"},
            {"text_secondary", "surface"}, {"on_primary", "primary"},
            {"primary_dark", "primary_container"}, {"primary_dark", "background"},
            {"primary_dark", "surface"}, {"primary", "surface"}, {"primary", "background"},
            {"text", "primary_container"}, {"text_secondary", "primary_container"},
            {"danger", "danger_container"}, {"danger", "surface"}, {"danger", "background"},
            {"status_taken", "status_taken_bg"}, {"status_due", "status_due_bg"},
            {"text", "neutral_container"}, {"text", "danger_container"},
            {"text", "status_due_bg"}, {"text", "tint_green"}, {"text", "tint_blue"},
            {"text", "tint_purple"}, {"text", "tint_orange"}, {"text", "photo_placeholder"},
            // 5.3 action tokens and header
            {"on_primary", "action"}, {"on_primary", "action_pressed"},
            {"on_action_container", "action_container"}, {"action", "surface"},
            {"action", "background"}, {"header_start", "chip_on_bg"},
            {"nav_icon", "nav_pill"}, {"text_secondary", "neutral_container"},
            {"disabled_text", "background"},
            {"danger_label", "danger_container"}, {"amber_text", "status_due_bg"},
            {"paused_text", "card_muted"}};
        for (String[] pair : text) {
            double ratio = contrast(c.get(pair[0]), c.get(pair[1]));
            check(String.format("contrast %s on %s is %.2f (needs 4.5)", pair[0], pair[1], ratio),
                    ratio >= 4.5);
        }
        // Icons and borders need 3:1.
        String[][] graphics = {{"outline_strong", "surface"}, {"outline_strong", "background"},
            {"primary", "primary_container"}, {"type_record", "tint_blue"},
            {"type_vaccine", "tint_purple"}, {"type_purchase", "tint_orange"},
            {"type_visit", "tint_green"}, {"switch_off", "surface"},
            {"switch_off", "background"}, {"action", "surface"}};
        for (String[] pair : graphics) {
            double ratio = contrast(c.get(pair[0]), c.get(pair[1]));
            check(String.format("graphic contrast %s on %s is %.2f (needs 3)", pair[0], pair[1],
                    ratio), ratio >= 3.0);
        }
        equal("contrast of black on white", 21.0, Math.round(contrast("#000000", "#FFFFFF")) + 0.0);

        // No placeholder text such as "[Edit]" in any string of either language.
        for (String folder : new String[] {"values", "values-ta"}) {
            org.w3c.dom.Document xml = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder().parse(new File("res/" + folder + "/strings.xml"));
            org.w3c.dom.NodeList nodes = xml.getDocumentElement().getElementsByTagName("*");
            for (int i = 0; i < nodes.getLength(); i++) {
                String value = nodes.item(i).getTextContent();
                check("no bracket text in " + folder + ": " + value,
                        !java.util.regex.Pattern.compile("\\[[^\\]]*\\]").matcher(value).find());
            }
        }

        // Every icon of the spec exists as a vector drawable.
        for (String icon : new String[] {"home", "timeline", "reports", "more", "search", "lock",
                "lock_open", "add", "medicine", "vaccine", "event", "heart", "emergency", "warning",
                "edit", "check", "camera", "gallery", "share", "more_vert", "delete", "bell"}) {
            File file = new File("res/drawable/ic_" + icon + ".xml");
            check("icon " + icon, file.isFile() && read(file).contains("<vector"));
        }
        nextDose52();
        frequencyChips52();
        pausedReminders52();
    }

    private static void nextDose52() {
        long min = 60000L;
        long now = 1000 * min;
        List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        equal("no doses", -1, NextDose.pick(slots, now));
        slots.add(new NextDose.Slot(now + 300 * min, false));
        slots.add(new NextDose.Slot(now + 135 * min, false));
        slots.add(new NextDose.Slot(now + 20 * min, true));
        equal("earliest dose not yet taken", 1, NextDose.pick(slots, now));
        slots.add(new NextDose.Slot(now - 30 * min, false));
        equal("a dose that is a little late comes first", 3, NextDose.pick(slots, now));
        slots.set(3, new NextDose.Slot(now - 30 * min, true));
        equal("taken doses are skipped", 1, NextDose.pick(slots, now));
        List<NextDose.Slot> missed = new ArrayList<NextDose.Slot>();
        missed.add(new NextDose.Slot(now - 5 * 60 * min, false));
        equal("a dose long past is not offered", -1, NextDose.pick(missed, now));
        missed.add(new NextDose.Slot(now + 5 * min, false));
        equal("the upcoming one is", 1, NextDose.pick(missed, now));
        List<NextDose.Slot> done = new ArrayList<NextDose.Slot>();
        done.add(new NextDose.Slot(now + 5 * min, true));
        equal("everything taken", -1, NextDose.pick(done, now));

        equal("2 h 15 min", Arrays.toString(new int[] {NextDose.FUTURE, 2, 15}),
                Arrays.toString(NextDose.parts(now + 135 * min + 20000, now)));
        equal("45 min", Arrays.toString(new int[] {NextDose.FUTURE, 0, 45}),
                Arrays.toString(NextDose.parts(now + 45 * min, now)));
        equal("exactly 3 h", Arrays.toString(new int[] {NextDose.FUTURE, 3, 0}),
                Arrays.toString(NextDose.parts(now + 180 * min, now)));
        equal("under a minute is now", NextDose.NOW, NextDose.parts(now + 30000, now)[0]);
        equal("or a little past", NextDose.NOW, NextDose.parts(now - 30000, now)[0]);
        equal("10 min late", Arrays.toString(new int[] {NextDose.LATE, 0, 10}),
                Arrays.toString(NextDose.parts(now - 10 * min, now)));
        equal("1 h 5 min late", Arrays.toString(new int[] {NextDose.LATE, 1, 5}),
                Arrays.toString(NextDose.parts(now - 65 * min, now)));
    }

    private static void frequencyChips52() {
        String[] labels = {"Once daily", "Twice daily", "After food", "5 days", "7 days",
            "Ongoing"};
        FrequencyChips.Fields f = FrequencyChips.toggle(FrequencyChips.ONCE_DAILY, true, "", "",
                labels);
        equal("once daily", "Once daily", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.AFTER_FOOD, true, f.frequency, f.days, labels);
        equal("with after food", "Once daily, After food", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.TWICE_DAILY, true, f.frequency, f.days, labels);
        equal("twice replaces once", "Twice daily, After food", f.frequency);
        check("twice selected", FrequencyChips.isSelected(1, f.frequency, f.days, labels));
        check("once not selected", !FrequencyChips.isSelected(0, f.frequency, f.days, labels));
        f = FrequencyChips.toggle(FrequencyChips.TWICE_DAILY, false, f.frequency, f.days, labels);
        equal("toggled off", "After food", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.DAYS_5, true, f.frequency, f.days, labels);
        equal("5 days", "5", f.days);
        f = FrequencyChips.toggle(FrequencyChips.DAYS_7, true, f.frequency, f.days, labels);
        equal("7 days replaces 5", "7", f.days);
        check("7 selected, 5 not", FrequencyChips.isSelected(4, f.frequency, f.days, labels)
                && !FrequencyChips.isSelected(3, f.frequency, f.days, labels));
        f = FrequencyChips.toggle(FrequencyChips.DAYS_5, false, f.frequency, f.days, labels);
        equal("switching off another number changes nothing", "7", f.days);
        f = FrequencyChips.toggle(FrequencyChips.ONGOING, true, f.frequency, f.days, labels);
        equal("ongoing clears the days", "", f.days);
        equal("ongoing is in the frequency", "After food, Ongoing", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.DAYS_7, true, f.frequency, f.days, labels);
        equal("a number of days clears ongoing", "After food", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.DAYS_7, false, f.frequency, f.days, labels);
        equal("7 days off", "", f.days);
        // What was typed by hand is kept.
        f = FrequencyChips.toggle(FrequencyChips.AFTER_FOOD, true, "morning and night", "", labels);
        equal("typed text kept", "morning and night, After food", f.frequency);
        f = FrequencyChips.toggle(FrequencyChips.AFTER_FOOD, false, f.frequency, "", labels);
        equal("typed text kept when off", "morning and night", f.frequency);
        // Tamil labels work the same.
        String[] ta = {"\u0ba4\u0bbf\u0ba9\u0bae\u0bc1\u0bae\u0bcd", "b", "c", "d", "e", "f"};
        f = FrequencyChips.toggle(0, true, "", "", ta);
        check("Tamil label selected", FrequencyChips.isSelected(0, f.frequency, f.days, ta));
    }

    private static void pausedReminders52() {
        TimeZone zone = TimeZone.getTimeZone("UTC");
        long now = 1767225600000L; // 2026-01-01 00:00 UTC
        List<String[]> plan = MedicinePlanner.planned(false, "2026-01-01", "2026-01-10",
                "08:00,20:00", now, zone);
        equal("two alarms when active", 2, plan.size());
        equal("first alarm", "2026-01-01 08:00", plan.get(0)[0] + " " + plan.get(0)[1]);
        equal("nothing armed when paused", 0, MedicinePlanner.planned(true, "2026-01-01",
                "2026-01-10", "08:00,20:00", now, zone).size());
        List<String[]> resumed = MedicinePlanner.planned(false, "2026-01-01", "2026-01-10",
                "08:00,20:00", now, zone);
        equal("resuming plans the same alarms again", plan.size(), resumed.size());
        equal("same first alarm after resuming", plan.get(0)[0], resumed.get(0)[0]);
        check("a paused reminder shows no dose", !MedicinePlanner.shows(true, "2026-01-01",
                "2026-01-10", "2026-01-05"));
        check("an active one does", MedicinePlanner.shows(false, "2026-01-01", "2026-01-10",
                "2026-01-05"));
        check("outside its dates it does not", !MedicinePlanner.shows(false, "2026-01-01",
                "2026-01-10", "2026-01-11"));

        // Day 3 of 5.
        equal("day 3 of 5", "[3, 5]", Arrays.toString(MedicinePlanner.progress("2026-01-01",
                "2026-01-05", "2026-01-03")));
        equal("first day", "[1, 5]", Arrays.toString(MedicinePlanner.progress("2026-01-01",
                "2026-01-05", "2026-01-01")));
        equal("last day", "[5, 5]", Arrays.toString(MedicinePlanner.progress("2026-01-01",
                "2026-01-05", "2026-01-05")));
        equal("after the end stays on the last day", "[5, 5]", Arrays.toString(
                MedicinePlanner.progress("2026-01-01", "2026-01-05", "2026-02-01")));
        equal("not started", "[0, 5]", Arrays.toString(MedicinePlanner.progress("2026-01-10",
                "2026-01-14", "2026-01-01")));
        equal("one-day course", "[1, 1]", Arrays.toString(MedicinePlanner.progress("2026-01-01",
                "2026-01-01", "2026-01-01")));
        check("bad dates", MedicinePlanner.progress("x", "2026-01-01", "2026-01-01") == null);
        equal("month end", "[2, 3]", Arrays.toString(MedicinePlanner.progress("2026-01-31",
                "2026-02-02", "2026-02-01")));

        // Clock style of the phone.
        equal("12 hour evening", "8:05 PM", MedicinePlanner.display("20:05", false));
        equal("12 hour midnight", "12:00 AM", MedicinePlanner.display("00:00", false));
        equal("12 hour noon", "12:30 PM", MedicinePlanner.display("12:30", false));
        equal("24 hour", "20:05", MedicinePlanner.display("20:05", true));
        equal("24 hour morning", "07:00", MedicinePlanner.display("07:00", true));
        equal("default is 12 hour", "8:05 PM", MedicinePlanner.display("20:05"));
        // Storage stays "HH:mm" whatever is displayed.
        equal("stored form", "07:05", MedicinePlanner.time(7, 5));
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static void equal(String name, Object expected, Object actual) {
        check(name + " (expected " + expected + ", got " + actual + ")",
                expected == null ? actual == null : expected.equals(actual));
    }

    private static void dates() {
        equal("display", "05-Jan-2026", Dates.display("2026-01-05"));
        equal("from display", "2026-01-05", Dates.fromDisplay("05-Jan-2026"));
        equal("blank display", "", Dates.fromDisplay(""));
        equal("invalid display", "", Dates.fromDisplay("31-Feb-2026"));
        check("leap day", Dates.isValid("2028-02-29"));
        check("non leap day", !Dates.isValid("2026-02-29"));
        check("short form", !Dates.isValid("2026-1-5"));
        check("null", !Dates.isValid(null));
        equal("previous year", "2025-12-31", Dates.addDays("2026-01-01", -1));
        equal("month title", "December 2026", Dates.monthTitle("2026-12-16"));
        equal("today in zone", "2026-01-02",
                Dates.today(1767312000000L, TimeZone.getTimeZone("Asia/Kolkata")));
    }

    private static void age(String name, String expected, String dob) {
        ProfileText.Age age = ProfileText.age(dob, "2026-12-16");
        equal(name, expected, age.years + "/" + age.months + "/" + age.days);
    }

    private static void profile() {
        age("years", "3/4/0", "2023-08-01");
        age("whole years", "2/0/0", "2024-12-16");
        age("months", "0/11/0", "2026-01-01");
        age("one month", "0/1/0", "2026-11-16");
        age("days", "0/0/15", "2026-12-01");
        age("born today", "0/0/0", "2026-12-16");
        check("future", ProfileText.age("2027-01-01", "2026-12-16") == null);
        age("teenager", "17/11/0", "2008-12-17");
        age("adult", "18/0/0", "2008-12-16");
        age("elderly", "85/0/0", "1941-05-02");
        equal("initials", "AK", ProfileText.initials("  anu  priya kumar "));
        equal("one word", "A", ProfileText.initials("anu"));
        equal("blank name", "?", ProfileText.initials("  "));
        check("due soon", VaccineSchedule.dueSoon("2027-01-15", "2026-12-16", 30));
        check("not soon", !VaccineSchedule.dueSoon("2027-01-16", "2026-12-16", 30));
        check("past not soon", !VaccineSchedule.dueSoon("2026-12-15", "2026-12-16", 30));
    }

    private static Entry item(Entry.Kind kind, long child, String date, String title,
            int attachments, String type, String words) {
        Entry e = new Entry(kind, date.hashCode());
        e.childId = child;
        e.date = date;
        e.title = title;
        e.attachments = attachments;
        e.docType = type;
        return e.searchable(words);
    }

    private static void catalogue() {
        List<Entry> all = Arrays.asList(
                item(Entry.Kind.RECORD, 1, "2026-01-05", "Blood test", 0, "Lab report",
                        "Anu\nCity Hospital"),
                item(Entry.Kind.VISIT, 1, "2026-03-09", "City Hospital", 2, "Prescription",
                        "Anu\nDr Kumar\nfever\nParacetamol"),
                item(Entry.Kind.MEDICINE, 2, "2025-12-01", "Paracetamol", 1, "", "Ravi"));
        equal("all newest first", "City Hospital",
                Entry.filter(all, "", 0, null, false, null).get(0).title);
        equal("by child", 1, Entry.filter(all, "", 2, null, false, null).size());
        equal("by medicine", 2, Entry.filter(all, "paracetamol", 0, null, false, null).size());
        equal("by doctor", 1, Entry.filter(all, "kumar", 0, null, false, null).size());
        equal("by month", 1, Entry.filter(all, "march 2026", 0, null, false, null).size());
        equal("by short month", 1, Entry.filter(all, "jan 2026", 0, null, false, null).size());
        equal("by year", 2, Entry.filter(all, "2026", 0, null, false, null).size());
        equal("documents only", 2, Entry.filter(all, "", 0, null, true, null).size());
        equal("by type", 1, Entry.filter(all, "", 0, null, true, "Lab report").size());
        equal("by kind", 1,
                Entry.filter(all, "", 0, Entry.Kind.MEDICINE, false, null).size());
        equal("morning", ProfileText.Greeting.MORNING, ProfileText.greeting(9));
        equal("evening", ProfileText.Greeting.EVENING, ProfileText.greeting(2));

        List<VaccineSchedule.Dose> doses = new ArrayList<VaccineSchedule.Dose>();
        summary("no records", "NONE_RECORDED 0", doses, "2026-12-16");
        doses.add(dose(1, "MMR", 1, "2026-01-01", "2026-12-20"));
        summary("due soon", "DUE_SOON 1", doses, "2026-12-16");
        summary("overdue", "OVERDUE 1", doses, "2027-01-01");
        check("order unchanged", doses.get(0).name.equals("MMR"));
    }

    private static void summary(String name, String expected,
            List<VaccineSchedule.Dose> doses, String today) {
        VaccineSchedule.Summary summary = VaccineSchedule.summary(doses, today, 30);
        equal(name, expected, summary.state + " " + summary.count);
    }

    private static void validation() {
        String today = "2026-12-16";
        check("required", Validator.required("  ", 1) != null);
        check("future date", Validator.pastDate("2026-12-17", 2, today, null) != null);
        check("today", Validator.pastDate(today, 2, today, null) == null);
        check("before birth",
                Validator.pastDate("2020-01-01", 2, today, "2021-01-01") != null);
        check("due same day", Validator.nextDue(today, today) != null);
        check("due empty", Validator.nextDue("", today) == null);
        check("number", Validator.optionalNumber("104.5", 3, 250) == null);
        check("bad number", Validator.optionalNumber("abc", 3, 250) != null);
        check("zero days", Validator.optionalWhole("0", 3, 10) != null);
        check("empty days", Validator.optionalWhole("", 3, 10) == null);
        Validator.Problem second = Validator.required("", 2);
        check("first", Validator.first(null, second, Validator.required("", 3)) == second);
        equal("problem", Validator.Kind.IN_FUTURE,
                Validator.pastDate("2026-12-17", 4, today, null).kind);
    }

    private static MonthGrouper.Dated dated(final String date) {
        return new MonthGrouper.Dated() {
            @Override
            public String date() {
                return date;
            }
        };
    }

    private static void grouping() {
        Map<String, List<MonthGrouper.Dated>> groups = MonthGrouper.group(Arrays.asList(
                dated("2026-10-01"), dated("2026-12-02"), dated("2025-12-09"),
                dated("2026-12-20")));
        equal("month order", "[December 2026, October 2026, December 2025]",
                groups.keySet().toString());
        equal("newest in month", "2026-12-20", groups.get("December 2026").get(0).date());
    }

    private static void matching() {
        check("case", TextMatch.matchesAvoid("IBUPROFEN", "ibuprofen"));
        check("strength", TextMatch.matchesAvoid("Ibuprofen 100mg syrup", "Ibuprofen"));
        check("brand entry", TextMatch.matchesAvoid("Amoxicillin", "amoxicillin 250"));
        check("hyphen", TextMatch.matchesAvoid("Amoxicillin-Clav", "amoxicillin"));
        check("part word", !TextMatch.matchesAvoid("Cetirizine", "Ceti"));
        check("blank", !TextMatch.matchesAvoid("Paracetamol", "  "));
        check("search", TextMatch.search("fever kumar", "High Fever", "Dr Kumar"));
        check("search miss", !TextMatch.search("cough", "Fever", null));
        check("empty search", TextMatch.search("", "anything"));
    }

    private static VaccineSchedule.Dose dose(long child, String name, int number,
            String given, String due) {
        VaccineSchedule.Dose dose = new VaccineSchedule.Dose();
        dose.childId = child;
        dose.name = name;
        dose.doseNumber = number;
        dose.dateGiven = given;
        dose.nextDue = due;
        return dose;
    }

    private static void vaccines() {
        List<VaccineSchedule.Dose> all = new ArrayList<VaccineSchedule.Dose>();
        all.add(dose(1, "Polio", 1, "2026-01-01", "2026-03-01"));
        all.add(dose(1, "polio ", 2, "2026-03-02", "2026-12-20"));
        all.add(dose(2, "Polio", 1, "2026-01-01", "2026-02-01"));
        all.add(dose(1, "MMR", 1, "2026-01-01", ""));
        List<VaccineSchedule.Dose> pending = VaccineSchedule.pending(all);
        equal("pending count", 2, pending.size());
        equal("most overdue first", 2L, pending.get(0).childId);
        all.add(dose(2, "Polio", 1, "2026-02-01", ""));
        equal("repeat dose follows up", 1, VaccineSchedule.pending(all).size());
        equal("overdue", VaccineSchedule.Status.OVERDUE,
                VaccineSchedule.status("2026-01-01", "2026-01-02"));
        equal("due today", VaccineSchedule.Status.DUE_TODAY,
                VaccineSchedule.status("2026-01-02", "2026-01-02"));
        equal("upcoming", VaccineSchedule.Status.UPCOMING,
                VaccineSchedule.status("2026-01-03", "2026-01-02"));
    }

    private static void reminders() {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        long onDay = ReminderPlanner.triggerAt("2026-12-20", ReminderPlanner.ON_DAY, utc);
        equal("9 AM", 1797757200000L, onDay);
        equal("day before", onDay - 86400000L,
                ReminderPlanner.triggerAt("2026-12-20", ReminderPlanner.DAY_BEFORE, utc));
        equal("both", 2, ReminderPlanner.upcoming("2026-12-20", 0, utc).size());
        equal("one left", 1,
                ReminderPlanner.upcoming("2026-12-20", onDay - 1, utc).size());
        equal("none left", 0, ReminderPlanner.upcoming("2026-12-20", onDay, utc).size());
        equal("missed today", ReminderPlanner.ON_DAY,
                ReminderPlanner.missedToday("2026-12-20", onDay + 3600000L, utc));
        equal("not yet", -1,
                ReminderPlanner.missedToday("2026-12-20", onDay - 3600000L, utc));
        equal("invalid", -1L, ReminderPlanner.triggerAt("", ReminderPlanner.ON_DAY, utc));
    }

    private static void edgeCases() throws IOException {
        // Avoid matching
        check("joined strength", TextMatch.matchesAvoid("Ibuprofen100mg", "ibuprofen"));
        check("joined entry", TextMatch.matchesAvoid("Ibuprofen", "ibuprofen100"));
        check("different number", !TextMatch.matchesAvoid("Vitamin B12", "Vitamin B6"));
        check("same number", TextMatch.matchesAvoid("vitamin b12", "B12"));
        check("punctuation only entry", !TextMatch.matchesAvoid("Paracetamol", "--"));
        check("null names", !TextMatch.matchesAvoid(null, null));

        // Late or cancelled alarms
        TimeZone utc = TimeZone.getTimeZone("UTC");
        long nine = ReminderPlanner.triggerAt("2026-12-20", ReminderPlanner.ON_DAY, utc);
        java.util.Set<String> set = new java.util.HashSet<String>();
        set.add(ReminderPlanner.key(7, ReminderPlanner.ON_DAY));
        equal("late alarm", ReminderPlanner.ON_DAY, ReminderPlanner.cancelledBeforeDelivery(
                "2026-12-20", 7, set, nine + 60000, utc));
        equal("never scheduled", -1, ReminderPlanner.cancelledBeforeDelivery(
                "2026-12-20", 8, set, nine + 60000, utc));
        equal("still in future", -1, ReminderPlanner.cancelledBeforeDelivery(
                "2026-12-20", 7, set, nine - 1, utc));
        equal("stale by a day", -1, ReminderPlanner.cancelledBeforeDelivery(
                "2026-12-20", 7, set, nine + 86400000L, utc));
        set.add(ReminderPlanner.key(7, ReminderPlanner.DAY_BEFORE));
        equal("late day-before", ReminderPlanner.DAY_BEFORE,
                ReminderPlanner.cancelledBeforeDelivery(
                        "2026-12-21", 7, set, nine + 60000, utc));

        // 9 AM stays 9 AM across a daylight saving change
        TimeZone london = TimeZone.getTimeZone("Europe/London");
        equal("dst gap", 23L * 3600000L,
                ReminderPlanner.triggerAt("2027-03-28", ReminderPlanner.ON_DAY, london)
                - ReminderPlanner.triggerAt("2027-03-28", ReminderPlanner.DAY_BEFORE, london));

        // Dates and validation
        equal("leap rollover", "2028-02-29", Dates.addDays("2028-03-01", -1));
        check("month 13", !Dates.isValid("2026-13-01"));
        equal("trailing text", "", Dates.fromDisplay("05-Jan-2026x"));
        check("weight limit", Validator.optionalNumber("250.01", 3, 250) != null);
        check("huge days", Validator.optionalWhole("9999999", 3, 3650) != null);
        check("due before given", Validator.nextDue("2026-01-01", "2026-01-02") != null);
        equal("large sample", 8, ImageMath.sampleSize(12000, 9000, 2048));

        // Backup: hostile or odd archives
        check("backslash traversal", !extracts(zip("photos/..\\evil"), "e1", 1000));
        check("nested folder", !extracts(zip("photos/a/b.jpg"), "e2", 1000));
        check("hidden file", !extracts(zip("photos/.x"), "e3", 1000));
        check("manifest not last", !extracts(zip("manifest.txt", "data.db"), "e4", 1000));
        File db = write("e5src/data.db", "database");
        new File(root, "e5src/photos").mkdirs();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BackupArchive.write(db, new File(root, "e5src/photos"), bytes);
        check("no photos", extracts(bytes.toByteArray(), "e5", 1000));

        // Interrupted after both items were moved but before commit
        File marker = new File(root, "e6/marker");
        File live = write("e6/live.db", "new");
        write("e6/live.db.before-restore", "old");
        write("e6/photos/new.jpg", "new");
        write("e6/photos.before-restore/old.jpg", "old");
        marker.createNewFile();
        new SwapTransaction(marker, live, new File(root, "e6/photos")).recover();
        equal("db rolled back", "old", read(live));
        check("photos rolled back", new File(root, "e6/photos/old.jpg").exists()
                && !new File(root, "e6/photos/new.jpg").exists());
    }

    private static void searchCharacters() {
        List<Entry> all = new ArrayList<Entry>();
        Entry entry = new Entry(Entry.Kind.RECORD, 1);
        entry.childId = 1;
        entry.title = "CBC 100% (repeat)_a";
        entry.date = "2026-01-05";
        entry.searchable("Dr O'Neil");
        all.add(entry);
        for (String query : new String[] {"100%", "(repeat)", "_a", "o'neil", "jan 2026"}) {
            equal("literal " + query, 1, Entry.filter(all, query, 0, null, false, null).size());
        }
        for (String query : new String[] {"%%", ".*", "c_c", "' OR 1=1 --", "[", "feb 2026"}) {
            equal("no wildcard " + query, 0,
                    Entry.filter(all, query, 0, null, false, null).size());
        }
        equal("other child", 0, Entry.filter(all, "", 2, null, false, null).size());
    }

    private static void images() {
        equal("no sampling", 1, ImageMath.sampleSize(2000, 1000, 2048));
        equal("sampled", 4, ImageMath.sampleSize(3000, 8000, 2048));
    }

    private static File write(String path, String text) throws IOException {
        File file = new File(root, path);
        file.getParentFile().mkdirs();
        FileOutputStream out = new FileOutputStream(file);
        out.write(text.getBytes("UTF-8"));
        out.close();
        return file;
    }

    private static String read(File file) throws IOException {
        return new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8");
    }

    private static boolean extracts(byte[] zip, String folder, long limit) {
        File dir = new File(root, folder);
        dir.mkdirs();
        try {
            BackupArchive.extract(new ByteArrayInputStream(zip), new File(dir, "data.db"),
                    new File(dir, "photos"), limit);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static byte[] zip(String... names) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ZipOutputStream zip = new ZipOutputStream(bytes);
        for (String name : names) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write('x');
            zip.closeEntry();
        }
        zip.close();
        return bytes.toByteArray();
    }

    private static void backup() throws IOException {
        File db = write("src/data.db", "database");
        write("src/photos/a.jpg", "photo");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BackupArchive.write(db, new File(root, "src/photos"), bytes);
        byte[] good = bytes.toByteArray();
        check("round trip", extracts(good, "out", 1000));
        equal("db content", "database", read(new File(root, "out/data.db")));
        equal("photo content", "photo", read(new File(root, "out/photos/a.jpg")));
        check("size limit", !extracts(good, "big", 5));
        check("truncated", !extracts(Arrays.copyOf(good, good.length / 2), "cut", 1000));
        check("not a zip", !extracts("hello".getBytes(), "junk", 1000));
        check("traversal", !extracts(zip("photos/../../evil"), "t1", 1000));
        check("absolute", !extracts(zip("/evil"), "t2", 1000));
        check("unknown entry", !extracts(zip("data.db", "other"), "t3", 1000));
        check("no manifest", !extracts(zip("data.db"), "t4", 1000));
        check("nothing escaped", !new File(root, "evil").exists());
        check("safe name", !BackupArchive.isSafeName("..") && !BackupArchive.isSafeName("a/b"));
    }

    private static void secrets() {
        byte[] salt = "salt".getBytes();
        equal("pbkdf2, 1 round",
                "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
                Secrets.hex(Secrets.pbkdf2("password".toCharArray(), salt, 1, 32)));
        equal("pbkdf2, 2 rounds",
                "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43",
                Secrets.hex(Secrets.pbkdf2("password".toCharArray(), salt, 2, 32)));
        check("hex round trip", Secrets.matches(salt, Secrets.unhex(Secrets.hex(salt))));
        String code = Secrets.recoveryCode();
        check("code form " + code, code.matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){2}"));
        check("codes differ", !code.equals(Secrets.recoveryCode()));
        equal("typed code", "ABCD2345", Secrets.normalizeCode(" abcd-23 45 "));
    }

    private static void lock() {
        check("pin lengths", LockPolicy.isPin("1234") && LockPolicy.isPin("123456"));
        check("bad pins", !LockPolicy.isPin("123") && !LockPolicy.isPin("1234567")
                && !LockPolicy.isPin("12a4") && !LockPolicy.isPin(null));
        equal("no early wait", 0L, LockPolicy.delayMillis(4));
        long last = 0;
        for (int failures = 5; failures < 12; failures++) {
            check("wait grows", LockPolicy.delayMillis(failures) >= last
                    && LockPolicy.delayMillis(failures) >= 30000);
            last = LockPolicy.delayMillis(failures);
        }
        equal("waiting", 20000L, LockPolicy.remainingMillis(5, 1000, 11000));
        equal("waited", 0L, LockPolicy.remainingMillis(5, 1000, 31000));
        equal("reboot restarts the wait", 30000L, LockPolicy.remainingMillis(5, 900000, 5000));

        LockSession session = new LockSession();
        check("locked at start", !session.isUnlocked());
        session.unlock();
        check("open after PIN", session.isUnlocked());
        session.background();
        check("locks in background", !session.isUnlocked());
        // Camera, file picker and share screen: the app is simply in the background, so
        // there is no grace period of any length.
        session.unlock();
        session.background();
        check("camera trip locks", !session.isUnlocked());
        session.unlock();
        session.background();
        session.background();
        check("stays locked", !session.isUnlocked());
    }

    private static byte[] seal(byte[] plain, String password) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BackupCrypto.Encryptor out = BackupCrypto.encrypt(bytes, password.toCharArray());
        // Uneven pieces, as a zip writer produces.
        for (int at = 0; at < plain.length; at += 5000) {
            out.write(plain, at, Math.min(5000, plain.length - at));
        }
        out.finish();
        return bytes.toByteArray();
    }

    /** The plain bytes, or null if the data was rejected. */
    private static byte[] open(byte[] sealed, String password) {
        try {
            java.io.InputStream in = BackupCrypto.decrypt(
                    new ByteArrayInputStream(sealed), password.toCharArray());
            ByteArrayOutputStream plain = new ByteArrayOutputStream();
            Files.copy(in, plain);
            return plain.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private static void encryption() throws IOException {
        int chunk = 64 * 1024;
        for (int size : new int[] {0, 1, chunk, chunk + 1, 3 * chunk + 7}) {
            byte[] plain = Secrets.random(size);
            check("round trip " + size,
                    Arrays.equals(plain, open(seal(plain, "pass word 1"), "pass word 1")));
        }
        byte[] plain = Secrets.random(2 * chunk + 100);
        byte[] sealed = seal(plain, "correct horse");
        check("wrong password", open(sealed, "correct horsf") == null);
        int header = 36;
        int full = 1 + 4 + chunk + 16;
        check("cut inside a chunk", open(Arrays.copyOf(sealed, sealed.length - 1),
                "correct horse") == null);
        check("last chunk removed", open(Arrays.copyOf(sealed, header + 2 * full),
                "correct horse") == null);
        check("header only", open(Arrays.copyOf(sealed, header), "correct horse") == null);
        check("extra data", open(Arrays.copyOf(sealed, sealed.length + 1),
                "correct horse") == null);
        for (int at : new int[] {0, 9, 15, 30, header, header + 6, header + full + 40,
                sealed.length - 1}) {
            byte[] changed = sealed.clone();
            changed[at] ^= 1;
            check("changed byte " + at, open(changed, "correct horse") == null);
        }
        byte[] marked = sealed.clone();
        marked[header] = 1;
        check("chunk marked as last", open(Arrays.copyOf(marked, header + full),
                "correct horse") == null);
        byte[] swapped = sealed.clone();
        System.arraycopy(sealed, header, swapped, header + full, full);
        System.arraycopy(sealed, header + full, swapped, header, full);
        check("chunks swapped", open(swapped, "correct horse") == null);
        check("recognised", BackupCrypto.isEncrypted(new PushbackInputStream(
                new ByteArrayInputStream(sealed), 16)));
        check("plain zip", !BackupCrypto.isEncrypted(new PushbackInputStream(
                new ByteArrayInputStream(zip("data.db")), 16)));

        // A whole backup: protected, restored, and rejected when cut after the zip entries.
        File db = write("enc/live.db", "database");
        File photo = write("enc/photos/a.jpg", "picture");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BackupCrypto.Encryptor out = BackupCrypto.encrypt(bytes, "password1".toCharArray());
        BackupArchive.write(db, photo.getParentFile(), out);
        out.finish();
        byte[] backup = bytes.toByteArray();
        BackupArchive.extract(BackupCrypto.decrypt(new ByteArrayInputStream(backup),
                "password1".toCharArray()), new File(root, "enc/out.db"),
                new File(root, "enc/out"), 1000);
        equal("database restored", "database", read(new File(root, "enc/out.db")));
        equal("photo restored", "picture", read(new File(root, "enc/out/a.jpg")));

        byte[] big = Secrets.random(chunk);
        ByteArrayOutputStream two = new ByteArrayOutputStream();
        ByteArrayOutputStream zipped = new ByteArrayOutputStream();
        BackupArchive.write(db, photo.getParentFile(), zipped);
        BackupCrypto.Encryptor padded = BackupCrypto.encrypt(two, "password1".toCharArray());
        padded.write(zipped.toByteArray());
        padded.write(big);
        padded.finish();
        // Keep only the first chunk, which holds every zip entry.
        byte[] cut = Arrays.copyOf(two.toByteArray(), header + full);
        try {
            BackupArchive.extract(BackupCrypto.decrypt(new ByteArrayInputStream(cut),
                    "password1".toCharArray()), new File(root, "enc/cut.db"),
                    new File(root, "enc/cut"), 1000);
            check("truncation after the entries", false);
        } catch (IOException expected) {
            check("truncation after the entries", true);
        }
    }

    private static void medicines() {
        TimeZone zone = TimeZone.getTimeZone("Asia/Kolkata");
        equal("times sorted", "[08:00, 20:30]",
                MedicinePlanner.times("20:30,08:00,20:30,25:00,x").toString());
        equal("display", "12:05 AM", MedicinePlanner.display("00:05"));
        equal("noon", "12:00 PM", MedicinePlanner.display("12:00"));
        equal("evening", "8:30 PM", MedicinePlanner.display("20:30"));
        long morning = MedicinePlanner.triggerAt("2026-12-16", "07:00", zone);
        long noon = MedicinePlanner.triggerAt("2026-12-16", "12:00", zone);
        equal("today", "2026-12-16", MedicinePlanner.nextDate(
                "2026-12-16", "2026-12-20", "08:00", morning, zone));
        equal("tomorrow", "2026-12-17", MedicinePlanner.nextDate(
                "2026-12-16", "2026-12-20", "08:00", noon, zone));
        equal("not started", "2027-01-01", MedicinePlanner.nextDate(
                "2027-01-01", "2027-01-02", "08:00", noon, zone));
        equal("finished", null, MedicinePlanner.nextDate(
                "2026-12-01", "2026-12-16", "08:00", noon, zone));
        equal("bad dates", null,
                MedicinePlanner.nextDate("", "2026-12-16", "08:00", noon, zone));
        check("active ends included",
                MedicinePlanner.isActive("2026-12-16", "2026-12-16", "2026-12-16")
                        && !MedicinePlanner.isActive("2026-12-17", "2026-12-18", "2026-12-16"));
        equal("missed today", "2026-12-16",
                MedicinePlanner.missedDate("2026-12-16", "08:00", noon, zone));
        equal("missed last night", "2026-12-15",
                MedicinePlanner.missedDate("2026-12-15", "23:00", morning, zone));
        equal("off for days shows the latest", "2026-12-16",
                MedicinePlanner.missedDate("2026-12-13", "08:00", noon, zone));
        equal("off for days, not yet due today", "2026-12-15",
                MedicinePlanner.missedDate("2026-12-13", "23:00", noon, zone));
        equal("armed for later is not missed", null,
                MedicinePlanner.missedDate("2026-12-17", "08:00", noon, zone));

        equal("backup age", 32L, BackupAge.days("2026-11-14", "2026-12-16"));
        equal("never", -1L, BackupAge.days("", "2026-12-16"));
        check("due when never", BackupAge.isDue("", "2026-12-16"));
        check("due at 30", BackupAge.isDue("2026-11-16", "2026-12-16"));
        check("not due at 29", !BackupAge.isDue("2026-11-17", "2026-12-16"));
    }

    /** A document that behaves like various storage providers. */
    private static final class Document implements SafeCopy.Target {
        byte[] content = "OLD BACKUP, LONGER THAN THE NEW ONE".getBytes();
        final List<String> supported;
        boolean truncates = true;
        int dropBytes;
        final List<String> tried = new ArrayList<String>();

        Document(String... modes) {
            supported = Arrays.asList(modes);
        }

        @Override
        public java.io.OutputStream openWrite(final String mode) throws IOException {
            tried.add(mode);
            if (!supported.contains(mode)) {
                throw new java.io.FileNotFoundException("mode " + mode);
            }
            return new ByteArrayOutputStream() {
                @Override
                public void close() {
                    byte[] written = Arrays.copyOf(buf, count - dropBytes);
                    if (!truncates && content.length > written.length) {
                        byte[] merged = content.clone();
                        System.arraycopy(written, 0, merged, 0, written.length);
                        written = merged;
                    }
                    content = written;
                }
            };
        }

        @Override
        public java.io.InputStream openRead() {
            return new ByteArrayInputStream(content);
        }
    }

    private static boolean copies(File source, Document target) {
        try {
            SafeCopy.write(source, target);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static void automaticBackup() throws IOException {
        equal("not set up", BackupDecision.NOT_SET_UP,
                BackupDecision.of(false, false, 2, 5, 1, true));
        equal("changed", BackupDecision.WRITE, BackupDecision.of(true, false, 2, 5, 4, false));
        equal("never saved", BackupDecision.WRITE,
                BackupDecision.of(true, false, 1, 0, -1, false));
        equal("unchanged", BackupDecision.UP_TO_DATE,
                BackupDecision.of(true, false, 2, 5, 5, false));
        equal("paused after restore", BackupDecision.PAUSED,
                BackupDecision.of(true, true, 2, 5, 4, false));
        equal("asked while paused", BackupDecision.WRITE,
                BackupDecision.of(true, true, 2, 5, 5, true));
        equal("empty database", BackupDecision.NOTHING_TO_SAVE,
                BackupDecision.of(true, false, 0, 5, 4, false));
        equal("empty database, asked", BackupDecision.NOTHING_TO_SAVE,
                BackupDecision.of(true, false, 0, 5, 4, true));

        File source = write("auto/new.bin", "new backup");
        Document good = new Document("rwt", "wt", "w");
        check("written", copies(source, good));
        equal("content", "new backup", new String(good.content));
        equal("first mode", "[rwt]", good.tried.toString());
        Document plain = new Document("w");
        check("fallback", copies(source, plain));
        equal("modes tried", "[rwt, wt, w]", plain.tried.toString());
        Document stale = new Document("w");
        stale.truncates = false;
        check("old bytes left behind", !copies(source, stale));
        Document cut = new Document("wt");
        cut.dropBytes = 1;
        check("incomplete write", !copies(source, cut));
        check("no mode", !copies(source, new Document()));
        Document kept = new Document("rwt");
        check("empty source refused", !copies(write("auto/empty.bin", ""), kept));
        check("old backup untouched", kept.tried.isEmpty());

        // A key kept for automatic backups opens with the password it came from.
        BackupCrypto.Key key = BackupCrypto.deriveKey("kept password".toCharArray());
        byte[] data = Secrets.random(70000);
        byte[][] files = new byte[2][];
        for (int i = 0; i < 2; i++) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            BackupCrypto.Encryptor out = BackupCrypto.encrypt(bytes, key);
            out.write(data);
            out.finish();
            files[i] = bytes.toByteArray();
            check("opens with password " + i,
                    Arrays.equals(data, open(files[i], "kept password")));
        }
        check("new nonce each time", !Arrays.equals(files[0], files[1]));
    }

    private static void swap() throws IOException {
        File marker = new File(root, "swap/marker");
        File db = write("swap/live.db", "old");
        File photo = write("swap/photos/old.jpg", "old");
        File photos = photo.getParentFile();
        SwapTransaction transaction = new SwapTransaction(marker, db, photos);

        File newDb = write("swap/new.db", "new");
        try {
            transaction.swap(newDb, new File(root, "swap/missing"));
            check("missing staged must fail", false);
        } catch (IOException expected) {
            equal("data kept", "old", read(db));
        }

        File newPhoto = write("swap/newphotos/new.jpg", "new");
        transaction.swap(newDb, newPhoto.getParentFile());
        equal("db replaced", "new", read(db));
        check("photos replaced", new File(photos, "new.jpg").exists() && !photo.exists());
        check("no leftovers", !new File(db.getPath() + ".before-restore").exists()
                && !marker.exists());

        // Simulate a process killed between the two renames.
        marker.createNewFile();
        db.renameTo(new File(db.getPath() + ".before-restore"));
        write("swap/live.db", "half restored");
        transaction.recover();
        equal("rolled back", "new", read(db));
        check("untouched item kept", new File(photos, "new.jpg").exists());
        check("marker removed", !marker.exists());
    }
}
