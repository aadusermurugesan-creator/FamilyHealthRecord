package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import android.content.Context;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.AutoBackup;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.PhotoStore;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Entry;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.security.AppLock;

import java.util.List;

/** Common screen layout: a scrolling column, plus refresh and busy handling. */
public abstract class BaseActivity extends Activity {
    static final String CHILD_ID = "child_id";
    static final String VISIT_ID = "visit_id";
    static final String ID = "id";

    Repo repo;
    Ui ui;
    /** The column that screens add their views to. */
    LinearLayout content;
    /** The gradient header: top row (back button, eyebrow, action buttons), title and line. */
    private LinearLayout headerBox;
    private LinearLayout headerRow;
    private TextView headerEyebrow;
    private TextView headerTitle;
    private TextView headerLine;
    /** Room under the line for a progress bar or an avatar row; empty by default. */
    LinearLayout headerExtra;
    private LinearLayout rootColumn;
    private android.widget.FrameLayout scrollFrame;
    private ProgressDialog progress;
    /** Form values as first shown; null on screens without a form. */
    private String original;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AppLock.applySecureFlag(this);
        repo = new Repo(this);
        ui = new Ui(this);
        content = ui.column();
        int pad = ui.size(R.dimen.screen_pad);
        content.setPadding(pad, ui.size(R.dimen.space_s), pad, ui.size(R.dimen.space_bottom));
        ScrollView scroll = new ScrollView(this);
        scroll.setId(1);
        scroll.addView(content);
        LinearLayout root = ui.column();
        rootColumn = root;
        buildHeader(root);
        // The frame lets a screen float a button (extended FAB) over the scrolling content.
        scrollFrame = new android.widget.FrameLayout(this);
        scrollFrame.addView(scroll, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(scrollFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        if (tab() >= 0) {
            addNavigation(root);
        }
        setContentView(root);
        Insets.apply(root);
    }

    /**
     * Builds the gradient header (design language of 5.3). It wraps its content, so it grows with
     * the font size, and every button in it is 48dp.
     */
    private void buildHeader(LinearLayout root) {
        headerBox = ui.column();
        headerBox.setBackgroundResource(R.drawable.bg_header);
        int side = ui.size(R.dimen.space_l);
        headerBox.setPadding(side, ui.size(R.dimen.space_s), side, ui.size(R.dimen.space_xl));
        headerRow = new LinearLayout(this);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setMinimumHeight(ui.size(R.dimen.header_button));
        if (tab() < 0 && !(this instanceof MainActivity)) {
            headerRow.addView(headerButton(R.drawable.ic_back, getString(R.string.back),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            leave(true);
                        }
                    }));
        }
        headerEyebrow = new TextView(this, null, 0, R.style.Text_HeaderEyebrow);
        headerEyebrow.setPadding(ui.size(R.dimen.space_xs), 0, ui.size(R.dimen.space_s), 0);
        if (Ui.isTamil(this)) {
            headerEyebrow.setLetterSpacing(0f);
        } else {
            headerEyebrow.setLetterSpacing(0.08f);
        }
        headerTitle = new TextView(this, null, 0, R.style.Text_HeaderTitle);
        headerTitle.setPadding(ui.size(R.dimen.space_xs), 0, ui.size(R.dimen.space_xs), 0);
        headerLine = new TextView(this, null, 0, R.style.Text_HeaderLine);
        headerLine.setPadding(ui.size(R.dimen.space_xs), 0, ui.size(R.dimen.space_xs), 0);
        headerLine.setVisibility(View.GONE);
        if (this instanceof MainActivity) {
            // Home: date line, then the large status title below the button row.
            headerRow.addView(headerEyebrow, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            headerBox.addView(headerRow);
            ui.add(headerBox, headerTitle, R.dimen.space_m);
            ui.add(headerBox, headerLine, R.dimen.space_xs);
        } else {
            // Other screens: back button, title and subtitle share one row (compact header).
            LinearLayout texts = ui.column();
            texts.setPadding(ui.size(R.dimen.space_xs), 0, ui.size(R.dimen.space_s), 0);
            texts.addView(headerTitle);
            texts.addView(headerLine);
            headerRow.addView(texts, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            headerBox.addView(headerRow);
        }
        headerExtra = ui.column();
        headerExtra.setPadding(ui.size(R.dimen.space_xs), 0, ui.size(R.dimen.space_xs), 0);
        headerExtra.setVisibility(View.GONE);
        ui.add(headerBox, headerExtra, R.dimen.space_m);
        root.addView(headerBox);
    }

    /** A 48dp button with a 44dp translucent white circle and a white icon. */
    ImageButton headerButton(int icon, String description, View.OnClickListener onClick) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setColorFilter(0xFFFFFFFF);
        button.setBackgroundResource(R.drawable.bg_header_button);
        button.setContentDescription(description);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ui.size(R.dimen.header_button), ui.size(R.dimen.header_button)));
        button.setOnClickListener(onClick);
        return button;
    }

    /** Adds a button at the end of the header's top row. */
    void headerAction(int icon, String description, View.OnClickListener onClick) {
        ImageButton button = headerButton(icon, description, onClick);
        button.setTag("action");
        headerRow.addView(button);
    }

    /** Removes the action buttons added with {@link #headerAction} (the back button stays). */
    void clearHeaderActions() {
        for (int i = headerRow.getChildCount() - 1; i >= 0; i--) {
            if ("action".equals(headerRow.getChildAt(i).getTag())) {
                headerRow.removeViewAt(i);
            }
        }
    }

    /** Floats a view at the bottom end of the screen, above the content. */
    void floating(View view) {
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        int margin = ui.size(R.dimen.screen_pad);
        params.setMargins(margin, margin, margin, margin);
        scrollFrame.addView(view, params);
    }

    /** A white bar under the scrolling content (for the Save button); add views to the result. */
    LinearLayout dockBar() {
        LinearLayout bar = ui.column();
        bar.setBackgroundResource(R.drawable.bg_nav);
        int pad = ui.size(R.dimen.screen_pad);
        bar.setPadding(pad, ui.size(R.dimen.space_s), pad, ui.size(R.dimen.space_s));
        rootColumn.addView(bar, rootColumn.getChildCount());
        return bar;
    }

    /** Small capital line above the title (the date on Home). */
    void eyebrow(String text) {
        headerEyebrow.setText(text);
    }

    /** The larger title of the home screen. */
    void bigTitle() {
        headerTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.text_header_home));
    }

    /** Once, after there is a family member to protect. */
    void offerAutoBackup() {
        final SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (prefs.getBoolean("backup_offered", false) || AutoBackup.isSetUp(this)
                || repo.children().isEmpty()) {
            return;
        }
        prefs.edit().putBoolean("backup_offered", true).apply();
        new SecureBuilder(this)
                .setTitle(getString(R.string.offer_backup_title))
                .setMessage(getString(R.string.offer_backup_text))
                .setPositiveButton(getString(R.string.set_up), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startActivity(new Intent(BaseActivity.this, AutoBackupActivity.class));
                    }
                })
                .setNegativeButton(getString(R.string.skip), null)
                .show();
    }

    /** Index in the bottom navigation, or -1 for screens without it. */
    int tab() {
        return -1;
    }

    private void addNavigation(LinearLayout root) {
        final Class<?>[] screens = {MainActivity.class, TimelineActivity.class,
                ReportsActivity.class, MoreActivity.class};
        String[] labels = {getString(R.string.nav_home), getString(R.string.nav_timeline),
                getString(R.string.nav_reports), getString(R.string.nav_more)};
        int[] icons = {R.drawable.ic_home, R.drawable.ic_timeline, R.drawable.ic_reports,
                R.drawable.ic_more};
        View.OnClickListener[] clicks = new View.OnClickListener[screens.length];
        for (int i = 0; i < screens.length; i++) {
            final int index = i;
            clicks[i] = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index != tab()) {
                        switchTab(screens[index]);
                    }
                }
            };
        }
        ui.navigation(root, labels, icons, clicks, tab());
    }

    /** Home stays at the bottom of the stack with at most one other tab above it. */
    void switchTab(Class<?> screen) {
        Intent intent = new Intent(this, screen);
        if (screen == MainActivity.class) {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        startActivity(intent);
        if (!(this instanceof MainActivity)) {
            finish();
        }
        overridePendingTransition(0, 0);
    }

    /** Receives the child picked in {@link #chooseChild}. */
    interface ChildChoice {
        void chosen(long childId);
    }

    /** Asks which child, unless there is only one. */
    void chooseChild(String title, final ChildChoice choice) {
        final List<Child> children = repo.children();
        if (children.isEmpty()) {
            toast(getString(R.string.add_member_first));
            startActivity(new Intent(this, ChildFormActivity.class));
        } else if (children.size() == 1) {
            choice.chosen(children.get(0).id);
        } else {
            // The last entry creates a new member, so nobody has to leave the picker to add one.
            String[] names = new String[children.size() + 1];
            for (int i = 0; i < children.size(); i++) {
                names[i] = children.get(i).name;
            }
            names[children.size()] = getString(R.string.add_member_option);
            new SecureBuilder(this)
                    .setTitle(title)
                    .setItems(names, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            if (which >= children.size()) {
                                startActivity(new Intent(BaseActivity.this,
                                        ChildFormActivity.class));
                            } else {
                                choice.chosen(children.get(which).id);
                            }
                        }
                    })
                    .show();
        }
    }

    /** Opens the screen that shows one timeline, report or search entry. */
    void open(Entry entry) {
        switch (entry.kind) {
            case RECORD:
                startActivity(intent(RecordDetailActivity.class, ID, entry.id));
                break;
            case MEDICINE:
                startActivity(intent(MedicineDetailActivity.class, ID, entry.id));
                break;
            case VISIT:
                startActivity(intent(VisitActivity.class, VISIT_ID, entry.id));
                break;
            case VACCINE:
                startActivity(intent(VaccinationFormActivity.class, ID, entry.id));
                break;
            default:
                startActivity(intent(PurchaseFormActivity.class, ID, entry.id));
                break;
        }
    }

    /** Form state held outside the standard inputs, for the unsaved-changes check. */
    String extraFormValue() {
        return "";
    }

    /** Reload data shown on screen. Called on resume and when a background task ends. */
    void refresh() { }

    @Override
    protected void onResume() {
        super.onResume();
        Tasks.current = this;
        AppLock.applySecureFlag(this);
        // Every screen is gated here: nothing is shown until the PIN has been entered.
        boolean locked = AppLock.isLocked(this);
        findViewById(android.R.id.content)
                .setVisibility(locked ? View.INVISIBLE : View.VISIBLE);
        if (locked) {
            startActivity(new Intent(this, LockActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } else {
            // Photos from app 5.0 are encrypted once, with a progress message.
            PhotoProtection.startIfNeeded(this);
            if (Tasks.busyMessage != null) {
                showProgress();
            } else {
                refresh();
            }
        }
    }

    @Override
    protected void onPause() {
        if (Tasks.current == this) {
            Tasks.current = null;
        }
        dismissProgress();
        super.onPause();
    }

    void onTaskFinished(boolean goHome) {
        if (Tasks.busyMessage == null) {
            dismissProgress();
            if (goHome) {
                startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            } else if (!AppLock.isLocked(this)) {
                refresh();
            }
        }
    }

    /**
     * Opens a camera, file picker or share screen. Coming back from it asks for the PIN like any
     * other return; this screen stays underneath the lock screen with everything on it.
     * Returns false if no app can handle it.
     */
    boolean openOutside(Intent intent, int request) {
        try {
            startActivityForResult(intent, request);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    /** For tasks started from a dialog, when onResume will not run again. */
    void showProgress() {
        if (Tasks.busyMessage != null && progress == null) {
            ProgressDialog dialog = new ProgressDialog(this);
            dialog.setMessage(Tasks.busyMessage);
            dialog.setIndeterminate(true);
            dialog.setCancelable(false);
            progress = dialog;
            Ui.secure(this, dialog);
            dialog.show();
        }
    }

    /** Updates the text of the progress dialog that is showing. */
    void progressText(String message) {
        if (progress != null) {
            progress.setMessage(message);
        }
    }

    /** Why a photo or PDF cannot be shown: a lost key is named, anything else is generic. */
    String unreadableMessage() {
        String problem = PhotoStore.keyProblem(this);
        return problem != null ? problem : getString(R.string.photo_unreadable);
    }

    private void dismissProgress() {
        if (progress != null) {
            progress.dismiss();
            progress = null;
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            leave(true);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        leave(false);
    }

    /** Form screens call this once their fields are filled, and again after saving. */
    void trackChanges() {
        original = formValues();
        // Started from the "Delete" action of a bottom sheet: ask the usual confirmation at once.
        if (deleteButton != null && !askedDelete
                && getIntent().getBooleanExtra(ASK_DELETE, false)) {
            askedDelete = true;
            content.post(new Runnable() {
                @Override
                public void run() {
                    deleteButton.performClick();
                }
            });
        }
    }

    /** Set by a form to its delete button; see {@link #ASK_DELETE}. */
    View deleteButton;
    private boolean askedDelete;

    /** Extra that makes a form open its existing delete confirmation when it starts. */
    static final String ASK_DELETE = "ask_delete";

    /**
     * Bottom sheet with Edit and Delete for the item a form screen edits. Delete opens that form
     * with its own confirmation dialog, so deleting works exactly as before.
     */
    void editDeleteSheet(String title, final Intent edit) {
        BottomSheet.show(this, ui, title,
                new BottomSheet.Item(R.drawable.ic_edit, getString(R.string.edit), false,
                        new Runnable() {
                            @Override
                            public void run() {
                                startActivity(edit);
                            }
                        }),
                new BottomSheet.Item(R.drawable.ic_delete, getString(R.string.delete), true,
                        new Runnable() {
                            @Override
                            public void run() {
                                startActivity(new Intent(edit).putExtra(ASK_DELETE, true));
                            }
                        }));
    }

    private String formValues() {
        StringBuilder values = new StringBuilder();
        for (View input : ui.inputs) {
            if (input instanceof CompoundButton) {
                values.append(((CompoundButton) input).isChecked());
            } else if (input instanceof Spinner) {
                values.append(((Spinner) input).getSelectedItemPosition());
            } else {
                values.append(Ui.value((EditText) input));
            }
            values.append('\u0000');
        }
        return values.append(extraFormValue()).toString();
    }

    /** Back or up: asks first if typed changes would be lost. */
    private void leave(final boolean up) {
        final Runnable go = new Runnable() {
            @Override
            public void run() {
                // Opened from a notification: "up" leads to the home screen.
                if (up && isTaskRoot()) {
                    startActivity(new Intent(BaseActivity.this, MainActivity.class));
                }
                finish();
            }
        };
        if (original == null || original.equals(formValues())) {
            go.run();
        } else {
            new SecureBuilder(this)
                    .setTitle(getString(R.string.discard_title))
                    .setMessage(getString(R.string.discard_text))
                    .setPositiveButton(getString(R.string.discard), new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            go.run();
                        }
                    })
                    .setNegativeButton(getString(R.string.keep_editing), null)
                    .show();
        }
    }

    /**
     * Puts a screen's own layout under the header in place of the scrolling column. Calling
     * setContentView after super.onCreate would drop the header and its back button.
     */
    void replaceBody(View body) {
        scrollFrame.removeAllViews();
        scrollFrame.addView(body, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
    }

    /** Sets the app bar title and a second line, typically the child's name. */
    void titles(String title, String subtitle) {
        setTitle(title);
        headerTitle.setText(title);
        boolean any = subtitle != null && !subtitle.isEmpty();
        headerLine.setText(any ? subtitle : "");
        headerLine.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    Intent intent(Class<?> screen, String key, long value) {
        return new Intent(this, screen).putExtra(key, value);
    }

    long extra(String key) {
        return getIntent().getLongExtra(key, 0);
    }

    void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    void confirm(String title, String message, String action, final Runnable onYes) {
        new SecureBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(action, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        onYes.run();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }
}
