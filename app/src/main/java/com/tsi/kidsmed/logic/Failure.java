package com.tsi.kidsmed.logic;

import java.io.IOException;

/** An expected failure. The screens translate the reason; the logic layer holds no wording. */
public class Failure extends IOException {
    public enum Reason {
        FILE_HAS_CONTENT, LOCATION_NOT_ALLOWED, CHANGED_DURING_BACKUP, BACKUP_INTERRUPTED,
        ACCESS_WITHDRAWN, WRITE_FAILED, RESTORE_FOLDER, BACKUP_TOO_LARGE, NOT_A_BACKUP,
        BACKUP_COMPLETE_ALREADY, PROTECT_FAILED, BACKUP_INCOMPLETE, WRONG_PASSWORD,
        BACKUP_DAMAGED, NOTHING_TO_WRITE, CANNOT_OPEN_WRITING, NOT_SAVED_COMPLETELY,
        RESTORE_FILES_MISSING, RESTORE_CANNOT_START, RESTORE_CANNOT_FINISH,
        RESTORE_CANNOT_MOVE, NEEDS_PASSWORD, CANNOT_OPEN_BACKUP, BAD_DATABASE,
        CANNOT_WRITE_CHOSEN, KEY_PROTECT, KEY_UNREADABLE, PDF_DAMAGED, UNSUPPORTED_SOURCE,
        CANNOT_OPEN_FILE, FILE_TOO_LARGE, NOT_AN_IMAGE, PHOTO_NOT_SAVED, MEMBER_GONE,
        PHOTO_KEY_LOST, PHOTO_DAMAGED, PHOTO_NOT_VERIFIED, FOLDER_UNUSABLE, BACKUP_NOT_VERIFIED
    }

    private static final long serialVersionUID = 1L;

    public final Reason reason;

    public Failure(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Failure(Reason reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }
}
