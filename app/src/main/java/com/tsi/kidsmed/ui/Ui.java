package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.security.AppLock;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.ProfileText;
import com.tsi.kidsmed.logic.TextMatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Builds the widgets used across screens. Look and spacing come from res/values (styles, colors,
 * dimens) and res/drawable.
 */
final class Ui {
    static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    static final int NAME = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
    static final int MULTILINE = TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    static final int DECIMAL =
            InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    static final int WHOLE = InputType.TYPE_CLASS_NUMBER;

    /** Meaning of a status chip. */
    enum Tone {
        DANGER(R.drawable.bg_chip_danger, R.color.danger),
        WARNING(R.drawable.bg_chip_warning, R.color.warning),
        SUCCESS(R.drawable.bg_chip_success, R.color.success),
        NEUTRAL(R.drawable.bg_chip_neutral, R.color.text),
        INFO(R.drawable.bg_chip_info, R.color.primary_dark);

        final int background;
        final int text;

        Tone(int background, int text) {
            this.background = background;
            this.text = text;
        }
    }

    /** A dashboard or action tile. */
    static final class Tile {
        final int icon;
        final String label;
        /** Second line, such as a count ("3 visits"); null for none. */
        final String detail;
        /** Index into {@link #TINTS}. */
        final int tint;
        /** Small amber pill beside the icon ("2 due"); null for none. */
        String pill;
        final View.OnClickListener onClick;

        Tile(int icon, String label, View.OnClickListener onClick) {
            this(icon, label, null, 0, onClick);
        }

        Tile(int icon, String label, String detail, int tint, View.OnClickListener onClick) {
            this.icon = icon;
            this.label = label;
            this.detail = detail;
            this.tint = tint;
            this.onClick = onClick;
        }
    }

    /** Tinted icon containers: {container colour, icon colour}. */
    static final int[][] TINTS = {
        {R.color.primary_container, R.color.primary},
        {R.color.tint_blue, R.color.type_record},
        {R.color.tint_purple, R.color.type_vaccine},
        {R.color.tint_orange, R.color.type_purchase},
        {R.color.tint_green, R.color.type_visit}};

    private final Context context;
    /** Form inputs in creation order, used to detect unsaved changes. */
    final List<View> inputs = new ArrayList<View>();
    /** Sequential ids let Android restore typed values after screen recreation. */
    private int nextId = 1000;

    Ui(Context context) {
        this.context = context;
    }

    int size(int dimen) {
        return context.getResources().getDimensionPixelSize(dimen);
    }

    private int color(int id) {
        return context.getResources().getColor(id);
    }

    // ---- Containers ----

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    /** Adds a full-width view with a top margin taken from dimens (0 for none). */
    <T extends View> T add(LinearLayout parent, T view, int marginDimen) {
        return add(parent, view, marginDimen, LinearLayout.LayoutParams.MATCH_PARENT);
    }

    <T extends View> T add(LinearLayout parent, T view, int marginDimen, int width) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                width, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = marginDimen == 0 ? 0 : size(marginDimen);
        parent.addView(view, params);
        return view;
    }

    private LinearLayout box(LinearLayout parent, int background) {
        LinearLayout box = column();
        box.setBackgroundResource(background);
        int pad = size(R.dimen.space_l);
        box.setPadding(pad, size(R.dimen.space_m), pad, pad);
        return add(parent, box, R.dimen.space_m);
    }

    /** A rounded card; pass a click listener to make it tappable (with ripple), or null. */
    LinearLayout card(LinearLayout parent, View.OnClickListener onClick) {
        LinearLayout card = box(parent,
                onClick == null ? R.drawable.bg_card_static : R.drawable.bg_card);
        card.setMinimumHeight(size(R.dimen.touch));
        if (onClick != null) {
            card.setOnClickListener(onClick);
            card.setFocusable(true);
        }
        return card;
    }

    /** Card with a bold title and optional detail lines (empty lines are skipped). */
    LinearLayout card(LinearLayout parent, String title, View.OnClickListener onClick,
            String... lines) {
        LinearLayout card = card(parent, onClick);
        strong(card, title);
        for (String line : lines) {
            if (line != null && !line.isEmpty()) {
                body(card, line);
            }
        }
        return card;
    }

    /** Coloured box for allergies (red) or cautions (amber). */
    LinearLayout banner(LinearLayout parent, boolean danger) {
        return box(parent,
                danger ? R.drawable.bg_banner_danger : R.drawable.bg_banner_warning);
    }

    // ---- Text ----

    private TextView styled(LinearLayout parent, int style, CharSequence value, int margin) {
        TextView view = new TextView(context, null, 0, style);
        view.setText(value);
        return add(parent, view, margin);
    }

    TextView title(LinearLayout parent, String value) {
        return styled(parent, R.style.Text_Title, value, 0);
    }

    TextView body(LinearLayout parent, String value) {
        return styled(parent, R.style.Text_Body, value, R.dimen.space_xs);
    }

    TextView strong(LinearLayout parent, String value) {
        return styled(parent, R.style.Text_Strong, value, R.dimen.space_xs);
    }

    TextView secondary(LinearLayout parent, String value) {
        return styled(parent, R.style.Text_Secondary, value, R.dimen.space_xs);
    }

    /** Section heading. */
    TextView section(LinearLayout parent, String value) {
        TextView view = styled(parent, R.style.Text_Section, value, R.dimen.space_xl);
        if (isTamil(context)) {
            // Tamil has no capitals, and letter spacing breaks its joined letters.
            view.setAllCaps(false);
            view.setLetterSpacing(0f);
        }
        view.setPadding(0, 0, 0, size(R.dimen.space_xs));
        return view;
    }

    TextView error(LinearLayout parent, String value) {
        return styled(parent, R.style.Text_Error, value, R.dimen.space_xs);
    }

    /** Label with its value below; skipped when the value is empty. */
    void detail(LinearLayout parent, String label, String value) {
        if (!value.isEmpty()) {
            styled(parent, R.style.Text_Label, label, R.dimen.space_s);
            styled(parent, R.style.Text_Body, value, 0);
        }
    }

    /** Limits long free text in list cards. */
    static void maxLines(TextView view, int lines) {
        view.setMaxLines(lines);
        view.setEllipsize(TextUtils.TruncateAt.END);
    }

    TextView chip(LinearLayout parent, String value, Tone tone) {
        TextView view = new TextView(context, null, 0, R.style.Text_Chip);
        view.setText(value);
        view.setBackgroundResource(tone.background);
        view.setTextColor(color(tone.text));
        return add(parent, view, R.dimen.space_s, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    // ---- Buttons, icons and tiles ----

    private Button button(LinearLayout parent, int style, String label,
            View.OnClickListener onClick) {
        Button button = new Button(context, null, 0, style);
        button.setText(label);
        button.setOnClickListener(onClick);
        return add(parent, button, R.dimen.space_m);
    }

    Button primary(LinearLayout parent, String label, View.OnClickListener onClick) {
        return button(parent, R.style.Button_Primary, label, onClick);
    }

    Button secondaryButton(LinearLayout parent, String label, View.OnClickListener onClick) {
        return button(parent, R.style.Button_Secondary, label, onClick);
    }

    Button destructive(LinearLayout parent, String label, View.OnClickListener onClick) {
        return button(parent, R.style.Button_Destructive, label, onClick);
    }

    Button textButton(LinearLayout parent, String label, View.OnClickListener onClick) {
        return button(parent, R.style.Button_Text, label, onClick);
    }

    /** Decorative icon; the text next to it carries the meaning for screen readers. */
    private ImageView icon(int drawable, int dimen) {
        ImageView view = new ImageView(context);
        view.setImageResource(drawable);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.setLayoutParams(new LinearLayout.LayoutParams(size(dimen), size(dimen)));
        return view;
    }

    /** A card headline with a three-dot button at its end. */
    TextView headline(LinearLayout parent, String value, String menuDescription,
            View.OnClickListener onMenu) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context, null, 0, R.style.Text_Title);
        title.setText(value);
        row.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(overflowButton(menuDescription, onMenu));
        add(parent, row, 0);
        return title;
    }

    /** A white icon in a filled circle (the pill in the Next dose card). */
    View circleIcon(int drawable, int fillColor, int sizeDimen) {
        FrameLayout box = new FrameLayout(context);
        android.graphics.drawable.GradientDrawable oval = new android.graphics.drawable.GradientDrawable();
        oval.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        oval.setColor(color(fillColor));
        box.setBackground(oval);
        ImageView image = icon(drawable, R.dimen.icon);
        image.setColorFilter(0xFFFFFFFF);
        box.addView(image, new FrameLayout.LayoutParams(
                size(R.dimen.icon), size(R.dimen.icon), Gravity.CENTER));
        box.setLayoutParams(new LinearLayout.LayoutParams(size(sizeDimen), size(sizeDimen)));
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return box;
    }

    /** Small bold capital label; Tamil keeps its case and letter spacing. */
    TextView overline(LinearLayout parent, String value, int colorRes) {
        TextView view = styled(parent, R.style.Text_Section, value, 0);
        view.setTextColor(color(colorRes));
        if (isTamil(context)) {
            view.setAllCaps(false);
            view.setLetterSpacing(0f);
        }
        return view;
    }

    /** A horizontal bar: fill is 0 to 100 percent of the track. */
    LinearLayout progressBar(int trackBackground, int fillBackground, int percent) {
        LinearLayout track = new LinearLayout(context);
        track.setBackgroundResource(trackBackground);
        View fill = new View(context);
        fill.setBackgroundResource(fillBackground);
        track.addView(fill, new LinearLayout.LayoutParams(0, size(R.dimen.bar), percent));
        track.addView(new View(context), new LinearLayout.LayoutParams(
                0, size(R.dimen.bar), 100 - percent));
        return track;
    }

    /** A 24dp icon inside a tinted 40dp rounded container (one of {@link #TINTS}). */
    View badge(int drawable, int tint) {
        FrameLayout box = new FrameLayout(context);
        box.setBackgroundResource(R.drawable.bg_badge);
        box.setBackgroundTintList(ColorStateList.valueOf(color(TINTS[tint][0])));
        ImageView image = icon(drawable, R.dimen.icon);
        image.setColorFilter(color(TINTS[tint][1]));
        box.addView(image, new FrameLayout.LayoutParams(
                size(R.dimen.icon), size(R.dimen.icon), Gravity.CENTER));
        box.setLayoutParams(new LinearLayout.LayoutParams(
                size(R.dimen.badge), size(R.dimen.badge)));
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return box;
    }

    /** A drawable tinted for use as a compound icon. */
    android.graphics.drawable.Drawable tinted(int drawable, int colorRes) {
        android.graphics.drawable.Drawable d =
                context.getResources().getDrawable(drawable).mutate();
        d.setTint(color(colorRes));
        return d;
    }

    /** Filled tonal button with a leading icon, at least 48dp high ("Mark taken"). */
    Button tonal(String label, int icon, View.OnClickListener onClick) {
        Button button = new Button(context, null, 0, R.style.Button_Tonal);
        button.setText(label);
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(
                tinted(icon, R.color.on_action_container), null, null, null);
        button.setCompoundDrawablePadding(size(R.dimen.space_s));
        button.setMinHeight(size(R.dimen.touch));
        button.setMinimumHeight(size(R.dimen.touch));
        button.setOnClickListener(onClick);
        return button;
    }

    /** Small status pill with an optional leading icon, drawn from the status tokens. */
    TextView statusPill(String text, Tone tone, int icon) {
        TextView view = new TextView(context, null, 0, R.style.Text_Chip);
        view.setText(text);
        view.setBackgroundResource(tone.background);
        view.setTextColor(color(tone.text));
        view.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != 0) {
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    tinted(icon, tone.text), null, null, null);
            view.setCompoundDrawablePadding(size(R.dimen.space_xs));
        }
        return view;
    }

    /** Wraps a small view so that its tappable area is at least 48dp high. */
    View touchTarget(View inner, View.OnClickListener onClick) {
        FrameLayout box = new FrameLayout(context);
        box.setMinimumHeight(size(R.dimen.touch));
        box.setMinimumWidth(size(R.dimen.touch));
        box.addView(inner, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        if (onClick != null) {
            box.setOnClickListener(onClick);
            box.setFocusable(true);
            box.setForeground(context.getResources().getDrawable(R.drawable.fg_ripple));
        }
        return box;
    }

    /** The three-dot button at the end of a card. Its description names what it opens. */
    ImageButton overflowButton(String description, View.OnClickListener onClick) {
        ImageButton button = new ImageButton(context);
        button.setImageResource(R.drawable.ic_more_vert);
        button.setBackgroundResource(R.drawable.bg_button_text);
        button.setContentDescription(description);
        button.setMinimumWidth(size(R.dimen.touch));
        button.setMinimumHeight(size(R.dimen.touch));
        button.setLayoutParams(new LinearLayout.LayoutParams(
                size(R.dimen.touch), size(R.dimen.touch)));
        button.setOnClickListener(onClick);
        return button;
    }

    /** A 48dp icon button (pencil, ...) with a spoken description. */
    ImageButton overflowButtonIcon(int icon, String description, View.OnClickListener onClick) {
        ImageButton button = overflowButton(description, onClick);
        button.setImageResource(icon);
        return button;
    }

    /** A label with an M3-style switch at its end; part of the unsaved-changes check. */
    Switch toggle(LinearLayout parent, String label, boolean checked) {
        Switch view = new Switch(context, null, 0, R.style.Switch_M3);
        view.setId(nextId++);
        view.setText(label);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                context.getResources().getDimension(R.dimen.text_body));
        view.setTextColor(color(R.color.text));
        view.setMinHeight(size(R.dimen.touch));
        view.setChecked(checked);
        inputs.add(view);
        return add(parent, view, R.dimen.space_s);
    }

    /** Receives a chip that was switched on or off. */
    interface Toggled {
        void toggled(int index, boolean on);
    }

    /**
     * A scrolling row of chips that can each be on or off. Returns the chips so that the caller
     * can set their state with {@link #setChip}.
     */
    TextView[] toggleChips(LinearLayout parent, final String[] labels, boolean[] on,
            final Toggled listener) {
        final TextView[] chips = new TextView[labels.length];
        FlowLayout flow = new FlowLayout(context, size(R.dimen.space_s));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final TextView chip = new TextView(context, null, 0, R.style.Text_Chip);
            chip.setTag(labels[i]);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(size(R.dimen.touch));
            chip.setFocusable(true);
            styleOption(chip, on[i]);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.toggled(index, !chip.isSelected());
                }
            });
            flow.addView(chip);
            chips[i] = chip;
        }
        add(parent, flow, R.dimen.space_s);
        return chips;
    }

    /** Option chip of a form: selected ones are filled light teal, outlined, and carry a check. */
    private void styleOption(TextView chip, boolean on) {
        String label = (String) chip.getTag();
        chip.setText(on ? "\u2713 " + label : label);
        chip.setBackgroundResource(on ? R.drawable.bg_chip_option_on
                : R.drawable.bg_chip_option_off);
        chip.setTextColor(color(on ? R.color.on_action_container : R.color.text));
        chip.setSelected(on);
        chip.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        int pad = size(R.dimen.space_l) - size(R.dimen.space_xs) / 2;
        chip.setPadding(pad, 0, pad, 0);
    }

    void setChip(TextView chip, boolean on) {
        styleOption(chip, on);
    }

    /**
     * Members as chips ("Name - age") in one scrolling row that never wraps. With an allLabel there
     * is a first "All" chip (index -1) and a tapped selected chip goes back to everyone; with an
     * onAdd there is a dashed round "+" button at the end.
     */
    void memberChips(LinearLayout parent, final String[] labels, int selected,
            final Selection select, final String allLabel, String addDescription,
            View.OnClickListener onAdd) {
        final LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        LinearLayout outer = new LinearLayout(context);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        int total = labels.length + (allLabel != null ? 1 : 0);
        for (int i = 0; i < total; i++) {
            boolean isAll = allLabel != null && i == 0;
            final int index = allLabel != null ? i - 1 : i;
            TextView chip = new TextView(context, null, 0, R.style.Text_Chip);
            chip.setText(isAll ? allLabel : labels[index]);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(size(R.dimen.touch));
            chip.setFocusable(true);
            styleChip(chip, index == selected);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    select.selected(allLabel != null && v.isSelected() ? -1 : index);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.rightMargin = size(R.dimen.space_s);
            row.addView(chip, params);
        }
        if (onAdd != null) {
            ImageButton add = new ImageButton(context);
            add.setImageDrawable(tinted(R.drawable.ic_add, R.color.primary));
            add.setBackgroundResource(R.drawable.bg_chip_add);
            add.setContentDescription(addDescription);
            add.setOnClickListener(onAdd);
            // Pinned at the end of the row: never scrolled out of sight.
            LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                    size(R.dimen.touch), size(R.dimen.touch));
            addParams.leftMargin = size(R.dimen.space_xs);
            outer.addView(add, addParams);
        }
        add(parent, outer, R.dimen.space_s);
    }

    /**
     * A drop-down style selector for three or more members: avatar (or family icon), the caption
     * "Showing", the current choice and an arrow, with an always visible round "+" beside it.
     */
    void memberSelector(LinearLayout parent, String caption, String current, boolean everyone,
            View.OnClickListener onOpen, String addDescription, View.OnClickListener onAdd) {
        LinearLayout outer = new LinearLayout(context);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout box = new LinearLayout(context);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        int pad = size(R.dimen.space_m);
        box.setPadding(pad, size(R.dimen.space_s), pad, size(R.dimen.space_s));
        box.setMinimumHeight(size(R.dimen.touch) + size(R.dimen.space_s));
        View lead = everyone ? badge(R.drawable.ic_person, 0) : avatar(current);
        LinearLayout.LayoutParams leadParams = new LinearLayout.LayoutParams(
                size(R.dimen.badge), size(R.dimen.badge));
        leadParams.rightMargin = pad;
        box.addView(lead, leadParams);
        LinearLayout text = column();
        secondary(text, caption);
        strong(text, current);
        box.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(icon(R.drawable.ic_expand, R.dimen.icon));
        box.setOnClickListener(onOpen);
        box.setFocusable(true);
        box.setContentDescription(caption + ": " + current);
        outer.addView(box, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        ImageButton add = new ImageButton(context);
        add.setImageDrawable(tinted(R.drawable.ic_add, R.color.primary));
        add.setBackgroundResource(R.drawable.bg_chip_add);
        add.setContentDescription(addDescription);
        add.setOnClickListener(onAdd);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                size(R.dimen.touch), size(R.dimen.touch));
        addParams.leftMargin = size(R.dimen.space_s);
        outer.addView(add, addParams);
        add(parent, outer, R.dimen.space_s);
    }

    /** Compact red-container pill with the allergies and medicines to avoid; nothing if empty. */
    void allergyPill(LinearLayout parent, String allergies, List<Avoid> avoid) {
        if (allergies.isEmpty() && avoid.isEmpty()) {
            return;
        }
        StringBuilder text = new StringBuilder();
        if (!allergies.isEmpty()) {
            text.append(context.getString(R.string.allergies_line, allergies));
        }
        for (Avoid entry : avoid) {
            text.append(text.length() == 0 ? "" : "\n")
                    .append(context.getString(R.string.avoid_line, describe(entry)));
        }
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_banner_danger);
        int pad = size(R.dimen.space_m);
        row.setPadding(pad, pad, pad, pad);
        row.addView(icon(R.drawable.ic_warning, R.dimen.icon));
        TextView view = new TextView(context, null, 0, R.style.Text_Strong);
        view.setText(text);
        view.setTextColor(color(R.color.danger));
        view.setPadding(size(R.dimen.space_s), 0, 0, 0);
        row.addView(view, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.setContentDescription(context.getString(R.string.check_before) + ": " + text);
        add(parent, row, R.dimen.space_s);
    }

    /** Two or more outlined action cards side by side, each with an icon (camera, gallery). */
    void outlinedActions(LinearLayout parent, Tile... tiles) {
        Configuration config = context.getResources().getConfiguration();
        boolean stacked = config.fontScale > 1.3f || config.screenWidthDp < 320;
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        add(parent, row, R.dimen.space_m);
        for (int i = 0; i < tiles.length; i++) {
            LinearLayout card = column();
            card.setBackgroundResource(R.drawable.bg_card_outlined);
            card.setGravity(Gravity.CENTER);
            card.setMinimumHeight(size(R.dimen.tile));
            int pad = size(R.dimen.space_m);
            card.setPadding(pad, pad, pad, pad);
            card.setOnClickListener(tiles[i].onClick);
            card.setFocusable(true);
            card.addView(icon(tiles[i].icon, R.dimen.icon_tile));
            TextView label = styled(card, R.style.Text_Strong, tiles[i].label, R.dimen.space_xs);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams params = stacked
                    ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            if (i > 0) {
                if (stacked) {
                    params.topMargin = size(R.dimen.space_s);
                } else {
                    params.leftMargin = size(R.dimen.space_m);
                }
            }
            row.addView(card, params);
        }
    }

    /** Menu cards, two per row (one with large fonts), each with a tinted icon badge. */
    void tiles(LinearLayout parent, Tile... tiles) {
        Configuration config = context.getResources().getConfiguration();
        int columns = config.fontScale > 1.3f || config.screenWidthDp < 340 ? 1 : 2;
        LinearLayout row = null;
        for (int i = 0; i < tiles.length; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(context);
                row.setBaselineAligned(false);
                add(parent, row, R.dimen.space_m);
            }
            LinearLayout tile = column();
            tile.setBackgroundResource(R.drawable.bg_card);
            tile.setMinimumHeight(size(R.dimen.tile));
            int pad = size(R.dimen.space_m);
            tile.setPadding(pad, pad, pad, pad);
            tile.setOnClickListener(tiles[i].onClick);
            tile.setFocusable(true);
            if (tiles[i].pill != null) {
                LinearLayout top = new LinearLayout(context);
                top.addView(badge(tiles[i].icon, tiles[i].tint));
                View gap = new View(context);
                top.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
                top.addView(statusPill(tiles[i].pill, Tone.WARNING, 0));
                tile.addView(top, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            } else {
                tile.addView(badge(tiles[i].icon, tiles[i].tint));
            }
            strong(tile, tiles[i].label).setTextColor(color(R.color.text));
            if (tiles[i].detail != null && !tiles[i].detail.isEmpty()) {
                secondary(tile, tiles[i].detail);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            params.leftMargin = i % columns == 0 ? 0 : size(R.dimen.space_m);
            row.addView(tile, params);
        }
    }

    /** Circle with the child's initials. Sized in dp so that large fonts do not overflow it. */
    private TextView avatar(String name) {
        TextView view = new TextView(context, null, 0, R.style.Text_Strong);
        view.setText(ProfileText.initials(name));
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size(R.dimen.avatar_text));
        view.setTextColor(color(R.color.primary_dark));
        view.setBackgroundResource(R.drawable.bg_avatar);
        view.setGravity(Gravity.CENTER);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    /** Avatar beside a name and a line of detail. */
    void person(LinearLayout parent, String name, String detail) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams avatar =
                new LinearLayout.LayoutParams(size(R.dimen.avatar), size(R.dimen.avatar));
        avatar.rightMargin = size(R.dimen.space_m);
        row.addView(avatar(name), avatar);
        LinearLayout text = column();
        title(text, name);
        secondary(text, detail);
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        add(parent, row, 0);
    }

    /** Icon, heading and explanation for a list with nothing in it. */
    void emptyState(LinearLayout parent, int drawable, String heading, String message) {
        emptyState(parent, drawable, heading, message, null, null);
    }

    /** As above, with one primary action ("Add a hospital visit") when a label is given. */
    void emptyState(LinearLayout parent, int drawable, String heading, String message,
            String actionLabel, View.OnClickListener action) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = size(R.dimen.space_xl);
        box.setPadding(pad, pad, pad, pad);
        ImageView image = icon(drawable, R.dimen.icon_empty);
        image.setAlpha(0.8f);
        box.addView(image);
        title(box, heading).setGravity(Gravity.CENTER);
        secondary(box, message).setGravity(Gravity.CENTER);
        if (actionLabel != null && action != null) {
            Button button = primary(box, actionLabel, action);
            ((LinearLayout.LayoutParams) button.getLayoutParams()).topMargin =
                    size(R.dimen.space_l);
        }
        add(parent, box, R.dimen.space_m);
    }

    // ---- Dashboard, lists and navigation ----

    /** Teal gradient card for the vaccination status. */
    void statusCard(LinearLayout parent, String heading, String status, String note,
            View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_hero);
        int pad = size(R.dimen.space_l);
        row.setPadding(pad, pad, pad, pad);
        ImageView image = icon(R.drawable.ic_shield, R.dimen.avatar);
        ((LinearLayout.LayoutParams) image.getLayoutParams()).rightMargin = pad;
        row.addView(image);
        LinearLayout text = column();
        secondary(text, heading).setTextColor(color(R.color.primary_dark));
        title(text, status).setTextColor(color(R.color.primary_dark));
        secondary(text, note).setTextColor(color(R.color.primary_dark));
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (onClick != null) {
            row.setOnClickListener(onClick);
            row.setFocusable(true);
            row.setForeground(context.getResources().getDrawable(R.drawable.fg_ripple));
        }
        add(parent, row, R.dimen.space_m);
    }

    /** Horizontally scrolling circles, one per family member, ending with an "Add" circle. */
    LinearLayout avatarStrip(LinearLayout parent) {
        LinearLayout row = new LinearLayout(context);
        row.setBaselineAligned(false);
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.addView(row);
        add(parent, scroll, R.dimen.space_s);
        return row;
    }

    /** A null name draws the "Add" circle. */
    void avatarItem(LinearLayout strip, String name, String detail,
            View.OnClickListener onClick) {
        LinearLayout item = column();
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setMinimumWidth(size(R.dimen.avatar_large) + size(R.dimen.space_xl));
        item.setPadding(size(R.dimen.space_xs), size(R.dimen.space_xs),
                size(R.dimen.space_xs), size(R.dimen.space_xs));
        LinearLayout.LayoutParams circle = new LinearLayout.LayoutParams(
                size(R.dimen.avatar_large), size(R.dimen.avatar_large));
        if (name == null) {
            ImageView add = icon(R.drawable.ic_add, R.dimen.avatar_large);
            add.setBackgroundResource(R.drawable.bg_avatar);
            add.setScaleType(ImageView.ScaleType.CENTER);
            item.addView(add, circle);
        } else {
            item.addView(avatar(name), circle);
        }
        TextView label = strong(item, name == null ? context.getString(R.string.add) : name);
        label.setMaxWidth(size(R.dimen.tile));
        label.setGravity(Gravity.CENTER);
        secondary(item, detail).setGravity(Gravity.CENTER);
        item.setOnClickListener(onClick);
        item.setFocusable(true);
        strip.addView(item);
    }

    /**
     * Shortcuts with a tinted icon badge and a short label: four across on a wide screen at normal
     * font size, otherwise two by two so that no label is squeezed.
     */
    void actions(LinearLayout parent, Tile... tiles) {
        Configuration config = context.getResources().getConfiguration();
        int columns = 2; // the design uses a 2-column grid
        LinearLayout row = null;
        for (int i = 0; i < tiles.length; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(context);
                row.setBaselineAligned(false);
                add(parent, row, R.dimen.space_s);
            }
            LinearLayout tile = column();
            tile.setBackgroundResource(R.drawable.bg_card);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setMinimumHeight(size(R.dimen.tile));
            int pad = size(R.dimen.space_s);
            tile.setPadding(pad, size(R.dimen.space_m), pad, pad);
            tile.setOnClickListener(tiles[i].onClick);
            tile.setFocusable(true);
            tile.addView(badge(tiles[i].icon, tiles[i].tint));
            TextView label = styled(tile, R.style.Text_Label, tiles[i].label, R.dimen.space_s);
            label.setTextColor(color(R.color.text));
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            params.leftMargin = i % columns == 0 ? 0 : size(R.dimen.space_s);
            if (i >= columns) {
                params.topMargin = 0;
            }
            row.addView(tile, params);
        }
    }

    /** Receives the index of the tapped filter chip. */
    interface Selection {
        void selected(int index);
    }

    /** A scrolling row of filter chips with one selected. */
    void filterChips(LinearLayout parent, final String[] labels, int selected,
            final Selection listener) {
        final LinearLayout row = new LinearLayout(context);
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView chip = new TextView(context, null, 0, R.style.Text_Chip);
            chip.setText(labels[i]);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(size(R.dimen.touch));
            chip.setFocusable(true);
            styleChip(chip, i == selected);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    for (int j = 0; j < row.getChildCount(); j++) {
                        styleChip((TextView) row.getChildAt(j), j == index);
                    }
                    listener.selected(index);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.rightMargin = size(R.dimen.space_s);
            row.addView(chip, params);
        }
        add(parent, scroll, R.dimen.space_s);
    }

    void styleChip(TextView chip, boolean on) {
        chip.setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(color(on ? R.color.on_action_container : R.color.text));
        chip.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        chip.setSelected(on);
        int pad = size(R.dimen.space_l);
        chip.setPadding(pad, 0, pad, 0);
    }

    /**
     * A tappable list card: optional colour dot, picture, two text lines and a chevron. The
     * returned view is the picture, for the caller to fill.
     */
    ImageView row(LinearLayout parent, int dotColor, int iconRes, String title, String detail,
            View.OnClickListener onClick) {
        LinearLayout card = card(parent, onClick);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int pad = size(R.dimen.space_m);
        card.setPadding(pad, pad, pad, pad);
        // Leading picture: a tinted rounded square with the icon; a photo replaces it in lists.
        int tint = tintFor(dotColor);
        ImageView picture = new ImageView(context);
        picture.setImageResource(iconRes);
        picture.setBackgroundResource(R.drawable.bg_badge);
        picture.setBackgroundTintList(ColorStateList.valueOf(color(TINTS[tint][0])));
        picture.setColorFilter(color(TINTS[tint][1]));
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int inset = size(R.dimen.space_m);
        picture.setPadding(inset, inset, inset, inset);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams pictureParams = new LinearLayout.LayoutParams(
                size(R.dimen.row_picture), size(R.dimen.row_picture));
        pictureParams.rightMargin = pad;
        card.addView(picture, pictureParams);
        LinearLayout text = column();
        strong(text, title);
        secondary(text, detail);
        card.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(icon(R.drawable.ic_chevron, R.dimen.icon));
        return picture;
    }

    /** A small bold link aligned to the end of the row (for example "Manage family members"). */
    TextView linkEnd(LinearLayout parent, String label, View.OnClickListener onClick) {
        TextView link = new TextView(context, null, 0, R.style.Text_Chip);
        link.setText(label);
        link.setTextColor(color(R.color.text_action));
        link.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        link.setMinHeight(size(R.dimen.touch));
        link.setFocusable(true);
        link.setOnClickListener(onClick);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        parent.addView(link, params);
        return link;
    }

    /**
     * A family member as a card: avatar, name and relationship with age, small status chips
     * (blood group, allergy, insurance) and a menu button for the other actions. Nothing
     * destructive sits on the card itself; delete is inside the menu.
     */
    void memberCard(LinearLayout parent, String name, String detail, String[] chipTexts,
            Tone[] chipTones, View.OnClickListener onOpen, String menuDescription,
            View.OnClickListener onMenu) {
        LinearLayout card = card(parent, onOpen);
        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lead = new LinearLayout.LayoutParams(
                size(R.dimen.row_picture), size(R.dimen.row_picture));
        lead.rightMargin = size(R.dimen.space_m);
        top.addView(avatar(name), lead);
        LinearLayout text = column();
        strong(text, name);
        if (detail != null && !detail.isEmpty()) {
            secondary(text, detail);
        }
        top.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(overflowButton(menuDescription, onMenu));
        card.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (chipTexts.length > 0) {
            FlowLayout flow = new FlowLayout(context, size(R.dimen.space_s));
            for (int i = 0; i < chipTexts.length; i++) {
                TextView chip = new TextView(context, null, 0, R.style.Text_Chip);
                chip.setText(chipTexts[i]);
                chip.setBackgroundResource(chipTones[i].background);
                chip.setTextColor(color(chipTones[i].text));
                flow.addView(chip);
            }
            add(card, flow, R.dimen.space_m);
        }
    }

    /** Index into {@link #TINTS} for a record-type colour (0 = brand teal). */
    private static int tintFor(int typeColor) {
        if (typeColor == R.color.type_record) {
            return 1;
        } else if (typeColor == R.color.type_vaccine) {
            return 2;
        } else if (typeColor == R.color.type_purchase) {
            return 3;
        } else if (typeColor == R.color.type_visit) {
            return 4;
        }
        return 0;
    }

    /**
     * A full-width tile in the style of the action tiles: tinted icon badge, bold title, detail
     * lines and a chevron. Used for status cards such as the next vaccine.
     */
    void infoTile(LinearLayout parent, int iconRes, int tint, String title, String detail,
            View.OnClickListener onClick) {
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setBackgroundResource(R.drawable.bg_card);
        int pad = size(R.dimen.space_m);
        tile.setPadding(pad, pad, pad, pad);
        tile.setMinimumHeight(size(R.dimen.tile) / 2 + size(R.dimen.space_l));
        View badge = badge(iconRes, tint);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                size(R.dimen.row_picture), size(R.dimen.row_picture));
        badgeParams.rightMargin = pad;
        tile.addView(badge, badgeParams);
        LinearLayout text = column();
        strong(text, title);
        if (detail != null && !detail.isEmpty()) {
            secondary(text, detail);
        }
        tile.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        tile.addView(icon(R.drawable.ic_chevron, R.dimen.icon));
        if (onClick != null) {
            tile.setOnClickListener(onClick);
            tile.setFocusable(true);
        }
        add(parent, tile, R.dimen.space_s);
    }

    /** Large dashed box that starts an upload. */
    void uploadBox(LinearLayout parent, int iconRes, String title, String detail,
            View.OnClickListener onClick) {
        LinearLayout box = column();
        box.setBackgroundResource(R.drawable.bg_upload);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = size(R.dimen.space_l);
        box.setPadding(pad, pad, pad, pad);
        box.addView(icon(iconRes, R.dimen.icon_empty));
        strong(box, title).setGravity(Gravity.CENTER);
        secondary(box, detail).setGravity(Gravity.CENTER);
        box.setOnClickListener(onClick);
        box.setFocusable(true);
        add(parent, box, R.dimen.space_m);
    }

    /** Bottom navigation bar with a pill behind the icon of the selected item. */
    void navigation(LinearLayout root, String[] labels, int[] icons,
            View.OnClickListener[] clicks, int selected) {
        LinearLayout bar = new LinearLayout(context);
        bar.setBaselineAligned(false);
        bar.setBackgroundResource(R.drawable.bg_nav);
        for (int i = 0; i < labels.length; i++) {
            boolean on = i == selected;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setMinimumHeight(size(R.dimen.nav));
            item.setPadding(0, size(R.dimen.space_s), 0, size(R.dimen.space_s));
            item.setBackgroundResource(R.drawable.fg_ripple);
            FrameLayout indicator = new FrameLayout(context);
            if (on) {
                indicator.setBackgroundResource(R.drawable.bg_nav_indicator);
            }
            ImageView image = icon(icons[i], R.dimen.icon);
            image.setColorFilter(color(on ? R.color.nav_icon : R.color.text_secondary));
            indicator.addView(image, new FrameLayout.LayoutParams(
                    size(R.dimen.icon), size(R.dimen.icon), Gravity.CENTER));
            item.addView(indicator, new LinearLayout.LayoutParams(
                    size(R.dimen.nav_indicator_w), size(R.dimen.nav_indicator_h)));
            TextView label = styled(item, R.style.Text_Label, labels[i], R.dimen.space_xs);
            label.setGravity(Gravity.CENTER);
            label.setTextColor(color(on ? R.color.header_start : R.color.text_secondary));
            label.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
            item.setSelected(on);
            item.setContentDescription(labels[i]);
            item.setOnClickListener(clicks[i]);
            item.setFocusable(true);
            bar.addView(item, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(bar);
    }

    // ---- Allergies and medicines to avoid ----

    /** Banner heading with a warning icon. */
    void bannerTitle(LinearLayout banner, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView image = icon(R.drawable.ic_warning, R.dimen.icon);
        ((LinearLayout.LayoutParams) image.getLayoutParams()).rightMargin =
                size(R.dimen.space_s);
        row.addView(image);
        TextView title = new TextView(context, null, 0, R.style.Text_Section);
        title.setText(value);
        title.setTextColor(color(R.color.danger));
        row.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        add(banner, row, 0);
    }

    /** Shows allergies and medicines to avoid. Adds nothing when neither is recorded. */
    void safetyBox(LinearLayout parent, String allergies, List<Avoid> avoid) {
        if (allergies.isEmpty() && avoid.isEmpty()) {
            return;
        }
        LinearLayout box = banner(parent, true);
        bannerTitle(box, context.getString(R.string.check_before));
        if (!allergies.isEmpty()) {
            strong(box, context.getString(R.string.allergies_line, allergies));
        }
        for (Avoid entry : avoid) {
            strong(box, context.getString(R.string.avoid_line, describe(entry)));
        }
    }

    static String describe(Avoid entry) {
        return entry.reason.isEmpty() ? entry.name : entry.name + " (" + entry.reason + ")";
    }

    /** Warning lines for a medicine name; empty when nothing matches (which is not "safe"). */
    String avoidWarning(String medicine, List<Avoid> avoid) {
        StringBuilder result = new StringBuilder();
        for (Avoid entry : avoid) {
            if (TextMatch.matchesAvoid(medicine, entry.name)) {
                if (result.length() > 0) {
                    result.append('\n');
                }
                result.append(context.getString(R.string.matches_avoid, describe(entry)));
            }
        }
        return result.toString();
    }

    // ---- Rows and pills ----

    /** A small button for the end of a row. */
    Button pill(String label, boolean filled, View.OnClickListener onClick) {
        Button button = new Button(context, null, 0,
                filled ? R.style.Button_Primary : R.style.Button_Secondary);
        button.setText(label);
        button.setMinHeight(size(R.dimen.pill));
        button.setMinimumHeight(size(R.dimen.pill));
        button.setOnClickListener(onClick);
        return button;
    }

    /** A title and a detail line, with a button or state word at the end. */
    void line(LinearLayout parent, String title, String detail, View trailing) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout text = column();
        strong(text, title);
        secondary(text, detail);
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams end = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        end.leftMargin = size(R.dimen.space_m);
        row.addView(trailing, end);
        add(parent, row, R.dimen.space_s);
    }

    /** Label at the start and value at the end of one line. */
    void pair(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(context, null, 0, R.style.Text_Secondary);
        name.setText(label);
        row.addView(name, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView text = new TextView(context, null, 0, R.style.Text_Strong);
        text.setText(value);
        text.setGravity(Gravity.END);
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 2));
        add(parent, row, R.dimen.space_s);
    }

    /** A card with one of the special borders or colours. */
    LinearLayout card(LinearLayout parent, int background) {
        LinearLayout card = card(parent, (View.OnClickListener) null);
        card.setBackgroundResource(background);
        return card;
    }

    // ---- Form inputs ----

    private void label(LinearLayout parent, String value, View target) {
        TextView label = styled(parent, R.style.Text_Label, value, R.dimen.space_m);
        label.setLabelFor(target.getId());
    }

    /** Labelled text field with a hidden error line underneath (see {@link #showError}). */
    EditText field(LinearLayout parent, String label, int inputType, String value) {
        EditText edit = new EditText(context, null, 0, R.style.Input);
        edit.setId(nextId++);
        label(parent, label, edit);
        edit.setInputType(inputType);
        edit.setText(value);
        add(parent, edit, R.dimen.space_xs);
        final TextView error = error(parent, "");
        error.setVisibility(View.GONE);
        edit.setTag(error);
        final EditText input = edit;
        onTextChanged(edit, new Runnable() {
            @Override
            public void run() {
                showError(input, null);
            }
        });
        inputs.add(edit);
        return edit;
    }

    /** Shows or (with null) clears the message under a field made by {@link #field}. */
    static void showError(EditText edit, String message) {
        TextView error = (TextView) edit.getTag();
        if (message == null && error.getVisibility() == View.GONE) {
            return;
        }
        error.setText(message);
        error.setVisibility(message == null ? View.GONE : View.VISIBLE);
        edit.setBackgroundResource(
                message == null ? R.drawable.bg_input : R.drawable.bg_input_error);
    }

    /** Read-only field that opens a date picker. Read it with {@link #date}. */
    EditText dateField(LinearLayout parent, String label, String iso) {
        final EditText edit = field(parent, label, InputType.TYPE_CLASS_TEXT, Dates.display(iso));
        edit.setFocusable(false);
        edit.setHint(context.getString(R.string.tap_date));
        edit.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_calendar, 0);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String current = date(edit);
                int[] p = Dates.parse(current.isEmpty() ? Dates.today() : current);
                secure(context, new DatePickerDialog(context, new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int day) {
                        edit.setText(Dates.display(Dates.iso(year, month + 1, day)));
                    }
                }, p[0], p[1] - 1, p[2])).show();
            }
        });
        return edit;
    }

    static String date(EditText dateField) {
        return Dates.fromDisplay(value(dateField));
    }

    /** True when the app language (not the phone's) is Tamil. */
    static boolean isTamil(Context context) {
        return "ta".equals(context.getResources().getConfiguration().locale
                .getLanguage());
    }

    static String value(EditText edit) {
        return edit.getText().toString().trim();
    }

    Spinner spinner(LinearLayout parent, String label, String[] options, String selected) {
        Spinner spinner = new Spinner(context);
        spinner.setId(nextId++);
        label(parent, label, spinner);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                context, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setBackgroundResource(R.drawable.bg_spinner);
        spinner.setPadding(size(R.dimen.space_xs), 0, size(R.dimen.space_xl) * 2, 0);
        spinner.setMinimumHeight(size(R.dimen.input));
        spinner.setSelection(Math.max(0, Arrays.asList(options).indexOf(selected)));
        inputs.add(spinner);
        return add(parent, spinner, R.dimen.space_xs);
    }

    /** Blocks screenshots of a dialog while app lock is on, like the screens themselves. */
    static <T extends android.app.Dialog> T secure(Context context, T dialog) {
        if (AppLock.isEnabled(context)) {
            dialog.getWindow().addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
        return dialog;
    }

    /** A spinner over fixed stored values, shown in the chosen language; read by position. */
    Spinner choice(LinearLayout parent, String label, String[] stored, String selected) {
        String[] shown = new String[stored.length];
        for (int i = 0; i < stored.length; i++) {
            shown[i] = Texts.value(context, stored[i]);
        }
        int position = Math.max(0, Arrays.asList(stored).indexOf(selected));
        return spinner(parent, label, shown, shown[position]);
    }

    CheckBox checkBox(LinearLayout parent, String label, boolean checked) {
        CheckBox box = new CheckBox(context);
        box.setId(nextId++);
        box.setText(label);
        box.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                context.getResources().getDimension(R.dimen.text_body));
        box.setMinHeight(size(R.dimen.touch));
        box.setChecked(checked);
        inputs.add(box);
        return add(parent, box, R.dimen.space_s);
    }

    static void onTextChanged(EditText edit, final Runnable action) {
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                action.run();
            }
        });
    }
}
