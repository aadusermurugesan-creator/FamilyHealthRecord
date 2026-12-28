package com.tsi.kidsmed;

import android.app.Application;

import com.tsi.kidsmed.data.AutoBackup;
import com.tsi.kidsmed.data.BackupService;
import com.tsi.kidsmed.data.PhotoStore;
import com.tsi.kidsmed.data.ShareProvider;
import com.tsi.kidsmed.security.AppLock;

import java.io.File;

/** Runs before any screen or receiver. */
public class App extends Application {
    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    @Override
    public void onCreate() {
        super.onCreate();
        AppLock.watch(this, new Runnable() {
            @Override
            public void run() {
                AutoBackup.scheduleIfNeeded(App.this);
            }
        });
        BackupService.recoverInterruptedRestore(this);
        removeOldFiles(PhotoStore.cameraDirectory(this));
        // Plain copies of PDFs made for viewing are deleted at once; this removes any left by a kill.
        PhotoStore.clearPlainCache(this);
        PhotoStore.clearLeftovers(this);
        // Shared summaries hold health data: do not keep them longer than needed.
        removeOldFiles(ShareProvider.directory(this));
    }

    private static void removeOldFiles(File directory) {
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (System.currentTimeMillis() - file.lastModified() > DAY_MILLIS) {
                    file.delete();
                }
            }
        }
    }
}
