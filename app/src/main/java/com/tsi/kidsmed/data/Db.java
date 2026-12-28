package com.tsi.kidsmed.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.tsi.kidsmed.logic.Schema;

/** Schema and the single shared database connection. */
public final class Db extends SQLiteOpenHelper {
    public static final String NAME = "kidsmed.db";
    public static final int VERSION = Schema.VERSION;
    /** Held by every data access, and by restore while files are swapped. */
    public static final Object LOCK = new Object();

    private static Db instance;

    private Db(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    static SQLiteDatabase open(Context context) {
        synchronized (LOCK) {
            if (instance == null) {
                instance = new Db(context);
            }
            return instance.getWritableDatabase();
        }
    }

    /** Closes the connection so that the database file can be replaced. */
    static void closeShared() {
        synchronized (LOCK) {
            if (instance != null) {
                instance.close();
                instance = null;
            }
        }
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
        // Keep everything in one file (Android 9+ may otherwise use WAL), so backup is complete.
        db.disableWriteAheadLogging();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        for (String statement : Schema.create()) {
            db.execSQL(statement);
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Runs inside a transaction: either every step is applied or none.
        for (String statement : Schema.upgrade(oldVersion)) {
            db.execSQL(statement);
        }
    }
}
