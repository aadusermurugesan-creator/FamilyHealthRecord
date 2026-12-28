package com.tsi.kidsmed.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tsi.kidsmed.R;

/**
 * A modal bottom sheet built from a plain Dialog (the Material library is not used): it sits at
 * the bottom edge, has rounded top corners and lists actions with an icon. Like every dialog of
 * the app it is hidden from screenshots while app lock is on.
 */
final class BottomSheet {
    private BottomSheet() { }

    /** One action in the sheet. A destructive one is drawn in the error colour. */
    static final class Item {
        final int icon;
        final String label;
        final boolean destructive;
        final Runnable action;

        Item(int icon, String label, boolean destructive, Runnable action) {
            this.icon = icon;
            this.label = label;
            this.destructive = destructive;
            this.action = action;
        }
    }

    static void show(Context context, Ui ui, String title, Item... items) {
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = ui.column();
        sheet.setBackgroundResource(R.drawable.bg_sheet);
        int pad = ui.size(R.dimen.space_l);
        sheet.setPadding(pad, pad, pad, ui.size(R.dimen.space_l));
        if (title != null && !title.isEmpty()) {
            TextView heading = new TextView(context, null, 0, R.style.Text_Strong);
            heading.setText(title);
            sheet.addView(heading, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        for (final Item item : items) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(ui.size(R.dimen.touch) + ui.size(R.dimen.space_xs));
            row.setBackgroundResource(R.drawable.bg_button_text);
            row.setFocusable(true);
            ImageView icon = new ImageView(context);
            icon.setImageResource(item.icon);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(icon, new LinearLayout.LayoutParams(
                    ui.size(R.dimen.icon), ui.size(R.dimen.icon)));
            TextView label = new TextView(context, null, 0, R.style.Text_Strong);
            label.setText(item.label);
            if (item.destructive) {
                label.setTextColor(context.getResources().getColor(R.color.danger));
            }
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            labelParams.leftMargin = ui.size(R.dimen.space_l);
            row.addView(label, labelParams);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    item.action.run();
                }
            });
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = ui.size(R.dimen.space_xs);
            sheet.addView(row, rowParams);
        }
        // Scrolls on small screens or with large fonts instead of being cut off.
        ScrollView scroll = new ScrollView(context);
        scroll.addView(sheet);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setGravity(Gravity.BOTTOM);
        dialog.setCanceledOnTouchOutside(true);
        Ui.secure(context, dialog).show();
    }
}
