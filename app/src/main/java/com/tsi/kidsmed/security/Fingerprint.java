package com.tsi.kidsmed.security;

import com.tsi.kidsmed.R;
import android.content.Context;
import android.hardware.fingerprint.FingerprintManager;
import android.os.CancellationSignal;

/**
 * Fingerprint unlock through FingerprintManager, the only biometric API in the SDK this app is
 * built with. It accepts any fingerprint enrolled on the phone. The PIN always works too.
 */
@SuppressWarnings("deprecation")
public final class Fingerprint {
    /** Outcome of listening; both calls arrive on the main thread. */
    public interface Result {
        void unlocked();
        void message(String text);
    }

    private Fingerprint() { }

    public static boolean available(Context context) {
        try {
            FingerprintManager manager =
                    (FingerprintManager) context.getSystemService(Context.FINGERPRINT_SERVICE);
            return manager != null && manager.isHardwareDetected()
                    && manager.hasEnrolledFingerprints();
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Listens until success, an error, or cancel() on the returned signal. */
    public static CancellationSignal listen(final Context context, final Result result) {
        CancellationSignal cancel = new CancellationSignal();
        try {
            FingerprintManager manager =
                    (FingerprintManager) context.getSystemService(Context.FINGERPRINT_SERVICE);
            manager.authenticate(null, cancel, 0, new FingerprintManager.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(
                        FingerprintManager.AuthenticationResult ignored) {
                    result.unlocked();
                }

                @Override
                public void onAuthenticationFailed() {
                    result.message(context.getString(R.string.fingerprint_failed));
                }

                @Override
                public void onAuthenticationError(int code, CharSequence text) {
                    // Code 5: cancelled by the app itself.
                    if (code != 5) {
                        result.message(context.getString(R.string.fingerprint_error, text));
                    }
                }
            }, null);
        } catch (SecurityException e) {
            result.message(context.getString(R.string.fingerprint_unavailable));
        }
        return cancel;
    }
}
