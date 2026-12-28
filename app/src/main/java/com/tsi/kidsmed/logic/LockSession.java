package com.tsi.kidsmed.logic;

/**
 * Decides when the app must ask for the PIN again: at process start and every time the app goes
 * to the background. There is no grace period, also not for trips to the camera, a file picker or
 * a share screen that the app opened itself: coming back from them asks for the PIN (or the
 * fingerprint) like any other return. The screen that was open stays in the task underneath the
 * lock screen, so typed form values and a photo just taken are still there afterwards.
 */
public final class LockSession {
    private boolean unlocked;

    public void unlock() {
        unlocked = true;
    }

    public boolean isUnlocked() {
        return unlocked;
    }

    /** The last screen of the app left the foreground, for whatever reason. */
    public void background() {
        unlocked = false;
    }
}
