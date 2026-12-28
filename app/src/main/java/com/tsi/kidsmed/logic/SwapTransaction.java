package com.tsi.kidsmed.logic;

import java.io.File;
import java.io.IOException;

/**
 * Replaces live files or folders with staged ones, all or nothing. A marker file exists while the
 * swap is in progress; if the process dies, {@link #recover} restores the originals on next start.
 */
public final class SwapTransaction {
    private final File marker;
    private final File[] live;

    public SwapTransaction(File marker, File... live) {
        this.marker = marker;
        this.live = live;
    }

    /** staged[i] replaces live[i]. On failure the originals are put back and this throws. */
    public void swap(File... staged) throws IOException {
        recover();
        for (int i = 0; i < live.length; i++) {
            if (!staged[i].exists() || !live[i].exists()) {
                throw new Failure(Failure.Reason.RESTORE_FILES_MISSING);
            }
        }
        if (!marker.createNewFile()) {
            throw new Failure(Failure.Reason.RESTORE_CANNOT_START);
        }
        boolean done = false;
        try {
            for (int i = 0; i < live.length; i++) {
                rename(live[i], backupOf(live[i]));
                rename(staged[i], live[i]);
            }
            // Deleting the marker is the commit point.
            if (!marker.delete()) {
                throw new Failure(Failure.Reason.RESTORE_CANNOT_FINISH);
            }
            done = true;
        } finally {
            if (!done) {
                recover();
            }
        }
        recover();
    }

    /** Rolls back an unfinished swap, or removes left-over copies of a finished one. */
    public void recover() throws IOException {
        boolean unfinished = marker.exists();
        for (File file : live) {
            File backup = backupOf(file);
            if (!backup.exists()) {
                continue;
            }
            if (unfinished) {
                Files.delete(file);
                rename(backup, file);
            } else {
                Files.delete(backup);
            }
        }
        marker.delete();
    }

    private static File backupOf(File file) {
        return new File(file.getPath() + ".before-restore");
    }

    private static void rename(File from, File to) throws IOException {
        if (!from.renameTo(to)) {
            throw new Failure(Failure.Reason.RESTORE_CANNOT_MOVE);
        }
    }
}
