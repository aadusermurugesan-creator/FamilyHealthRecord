package com.tsi.kidsmed.ui;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;

/**
 * Hands a recorded medicine's name to the phone's browser. The app itself has no internet
 * permission: nothing is downloaded or shown here, and only the name is in the address.
 */
final class OnlineLookup {
    /** The search behind the box on medlineplus.gov. */
    private static final String MEDLINEPLUS =
            "https://vsearch.nlm.nih.gov/vivisimo/cgi-bin/query-meta";
    private static final String WEB = "https://www.google.com/search";

    private OnlineLookup() { }

    static void ask(final BaseActivity activity, String medicineName) {
        final String name = medicineName.trim();
        if (!online(activity)) {
            new SecureBuilder(activity)
                    .setTitle(R.string.needs_internet_title)
                    .setMessage(R.string.needs_internet_text)
                    .setPositiveButton(activity.getString(R.string.ok), null)
                    .show();
            return;
        }
        Ui ui = activity.ui;
        LinearLayout body = ui.column();
        int pad = ui.size(R.dimen.space_xl);
        body.setPadding(pad, 0, pad, 0);
        ui.body(body, activity.getString(R.string.lookup_text, name));
        final AlertDialog dialog = new SecureBuilder(activity)
                .setTitle(R.string.lookup_title)
                .setView(body)
                .setNegativeButton(activity.getString(R.string.cancel), null)
                .create();
        ui.primary(body, activity.getString(R.string.lookup_medline), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                open(activity, Uri.parse(MEDLINEPLUS).buildUpon()
                        .appendQueryParameter("v:project", "medlineplus")
                        .appendQueryParameter("v:sources", "medlineplus-bundle")
                        .appendQueryParameter("query", name)
                        .build());
            }
        });
        ui.secondaryButton(body, activity.getString(R.string.lookup_web),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        open(activity, Uri.parse(WEB).buildUpon()
                                .appendQueryParameter("q", name)
                                .build());
                    }
                });
        Ui.secure(activity, dialog).show();
    }

    /** Whether the phone has a connection; needs only the network state permission. */
    @SuppressWarnings("deprecation")
    private static boolean online(Context context) {
        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo network = manager == null ? null : manager.getActiveNetworkInfo();
        return network != null && network.isConnected();
    }

    /** Leaving for the browser is leaving the app: with app lock on, the PIN is asked again. */
    private static void open(BaseActivity activity, Uri uri) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, uri)
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException | SecurityException e) {
            activity.toast(activity.getString(R.string.no_browser));
        }
    }
}
