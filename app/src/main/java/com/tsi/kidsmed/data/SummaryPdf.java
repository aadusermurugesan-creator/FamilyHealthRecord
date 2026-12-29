package com.tsi.kidsmed.data;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.logic.Failure;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.StyleSpan;

import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Files;
import com.tsi.kidsmed.logic.ReportName;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Set;

/** Writes the chosen records of one child to an A4 PDF. Run off the main thread. */
public final class SummaryPdf {
    private static final int WIDTH = 595;
    private static final int HEIGHT = 842;
    private static final int MARGIN = 40;
    private static final int IMAGE_SIDE = 1200;
    private static final int MAX_PDF_PAGES = 10;
    /** The document keeps every picture in memory until it is written. */
    private static final int MAX_IMAGES = 40;
    public static final String PROFILE = "profile";
    /** Optional insurance details of the member, offered only when some are recorded. */
    public static final String INSURANCE = "insurance";

    private static final int TEAL = Color.parseColor("#0F766E");
    private static final int TEAL_LIGHT = Color.parseColor("#E6F4F1");
    private static final int GREY_TEXT = Color.parseColor("#5F6B7A");
    private static final int GREY_BOX = Color.parseColor("#F3F5F7");
    private static final int LINE = Color.parseColor("#D0D7DE");
    private static final int RED = Color.parseColor("#B42318");
    private static final int RED_BOX = Color.parseColor("#FDECEA");
    /** Text stops here; the footer sits below. */
    private static final int BOTTOM = HEIGHT - MARGIN - 14;

    private final Context context;
    private final Repo repo;
    private final PdfDocument document = new PdfDocument();
    private PdfDocument.Page page;
    private int y;
    private int pageNumber;
    private int images;
    private int skipped;
    private String footerName = "";

    private SummaryPdf(Context context) {
        this.context = Lang.wrap(context);
        this.repo = new Repo(context);
    }

    /**
     * Keys are {@link #PROFILE}, {@link #INSURANCE} or a type ("visit", "record", "vaccination")
     * followed by ':' and the id. Older generated files are removed first. The file is named
     * after the patient and the date, for example Priya_Sharma_2026-12-29.pdf.
     */
    public static File create(Context context, long childId, Set<String> keys, boolean photos)
            throws IOException {
        File dir = ShareProvider.directory(context);
        Files.delete(dir);
        dir = ShareProvider.directory(context);
        // Patient name, then date: the name the receiving app shows and saves.
        Child owner = new Repo(context).child(childId);
        File target = new File(dir, ReportName.fileName(owner == null ? "" : owner.name,
                Dates.today()));
        SummaryPdf pdf = new SummaryPdf(context);
        boolean done = false;
        try {
            pdf.write(childId, keys, photos);
            OutputStream out = new FileOutputStream(target);
            try {
                pdf.document.writeTo(out);
            } finally {
                out.close();
            }
            done = true;
        } finally {
            // close() throws while a page is open, which would hide the real error.
            if (pdf.page != null) {
                pdf.document.finishPage(pdf.page);
            }
            pdf.document.close();
            if (!done) {
                target.delete();
            }
        }
        return target;
    }

    private void write(long childId, Set<String> keys, boolean photos) throws IOException {
        Child child = repo.child(childId);
        if (child == null) {
            throw new Failure(Failure.Reason.MEMBER_GONE);
        }
        footerName = child.name;
        newPage();
        header(child);
        if (keys.contains(PROFILE)) {
            profile(child);
        }
        if (keys.contains(INSURANCE) && child.hasInsurance()) {
            insurance(child);
        }
        for (Visit v : repo.visits(childId)) {
            if (keys.contains("visit:" + v.id)) {
                visit(v, photos);
            }
        }
        for (Record r : repo.records(childId)) {
            if (keys.contains("record:" + r.id)) {
                bar(Texts.value(context, r.type) + ": "
                        + Texts.recordTitle(context, r.title, r.type));
                field(context.getString(R.string.date), Dates.display(r.date));
                line(r.description);
                attachments(Repo.RECORD, r.id, photos);
            }
        }
        for (Vaccination x : repo.vaccinations(childId)) {
            if (keys.contains("vaccination:" + x.id)) {
                bar(context.getString(R.string.vaccination_option, x.name, x.doseNumber));
                line(context.getString(R.string.pdf_given, Dates.display(x.dateGiven)));
                field(context.getString(R.string.next_due), Dates.display(x.nextDue));
                field(context.getString(R.string.notes), x.notes);
                attachments(Repo.VACCINATION, x.id, photos);
            }
        }
        if (skipped > 0) {
            line(context.getString(R.string.pdf_skipped, skipped));
        }
        document.finishPage(page);
        page = null;
    }

    /** Coloured band with the patient's name, then the note that this is not a medical report. */
    private void header(Child child) {
        Canvas canvas = page.getCanvas();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(TEAL);
        canvas.drawRect(0, 0, WIDTH, 84, fill);
        TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        small.setColor(Color.WHITE);
        small.setTextSize(11);
        canvas.drawText(context.getString(R.string.pdf_header), MARGIN, 30, small);
        small.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(Dates.display(Dates.today()), WIDTH - MARGIN, 30, small);
        TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        big.setColor(Color.WHITE);
        big.setTextSize(22);
        big.setFakeBoldText(true);
        CharSequence name = TextUtils.ellipsize(child.name, big, WIDTH - 2 * MARGIN,
                TextUtils.TruncateAt.END);
        canvas.drawText(name, 0, name.length(), MARGIN, 64, big);
        y = 84 + 10;
        draw(context.getString(R.string.pdf_created, Dates.display(Dates.today())), 9,
                false, GREY_TEXT, MARGIN, WIDTH - 2 * MARGIN);
    }

    private void profile(Child child) {
        heading(context.getString(R.string.profile));
        String age = Texts.age(context, child.dob, Dates.today());
        facts(new String[][] {
            {context.getString(R.string.relationship), Texts.value(context, child.relationship)},
            {context.getString(R.string.dob), Dates.display(child.dob)
                    + (age.isEmpty() ? "" : " (" + age + ")")},
            {context.getString(R.string.gender), Texts.value(context, child.gender)},
            {context.getString(R.string.blood_group), Texts.value(context, child.bloodGroup)},
            {context.getString(R.string.height_cm), child.height},
            {context.getString(R.string.weight_kg), child.weight}});
        // The safety box is always shown, so a reader never has to guess whether it was left out.
        StringBuilder avoid = new StringBuilder();
        for (Avoid item : repo.avoidList(child.id)) {
            if (avoid.length() > 0) {
                avoid.append('\n');
            }
            avoid.append(item.name).append(item.reason.isEmpty() ? "" : " (" + item.reason + ")");
        }
        boolean any = !child.allergies.isEmpty() || avoid.length() > 0;
        StringBuilder text = new StringBuilder();
        text.append(context.getString(R.string.allergies)).append(": ")
                .append(child.allergies.isEmpty()
                        ? context.getString(R.string.none_recorded_lower) : child.allergies);
        if (avoid.length() > 0) {
            text.append('\n').append(context.getString(R.string.avoid_title)).append(": ")
                    .append(avoid.toString().replace("\n", "; "));
        }
        callout(context.getString(R.string.safety_information), text.toString(),
                any ? RED_BOX : GREY_BOX, any ? RED : Color.BLACK);
        if (!child.history.isEmpty()) {
            field(context.getString(R.string.medical_history), child.history);
        }
    }

    private void insurance(Child child) {
        heading(context.getString(R.string.insurance));
        field(context.getString(R.string.ins_provider), child.insProvider);
        field(context.getString(R.string.ins_policy), child.insPolicy);
        field(context.getString(R.string.ins_holder), child.insHolder);
        field(context.getString(R.string.ins_valid), Dates.display(child.insValidTill));
        field(context.getString(R.string.ins_helpline), child.insHelpline);
        field(context.getString(R.string.ins_notes), child.insNotes);
    }

    private void visit(Visit v, boolean photos) {
        bar(context.getString(R.string.visit_title, Dates.display(v.date))
                + (v.hospital.isEmpty() ? "" : ": " + v.hospital));
        field(context.getString(R.string.doctor), v.doctor);
        field(context.getString(R.string.symptoms), v.symptoms);
        field(context.getString(R.string.treatment), v.treatment);
        for (Medicine m : repo.medicines(v.id)) {
            medicineLine(m.name + " (" + Texts.value(context, m.type) + ")",
                    part(context.getString(R.string.part_dose), m.dose) + part(context.getString(R.string.part_frequency), m.frequency)
                    + part(context.getString(R.string.part_days), m.days) + part(context.getString(R.string.part_for), m.purpose)
                    + part(context.getString(R.string.tamil_note), m.tamilNote) + part(context.getString(R.string.part_notes), m.notes)
                    + ", " + (m.bought ? context.getString(R.string.pdf_bought) : context.getString(R.string.pdf_not_bought)));
        }
        attachments(Repo.PRESCRIPTION, v.id, photos);
        for (Purchase p : repo.purchases(v.id)) {
            line(context.getString(R.string.pharmacy_purchase) + " " + Dates.display(p.date)
                    + part(context.getString(R.string.part_note), p.note));
            attachments(Repo.PURCHASE, p.id, photos);
        }
    }

    private static String part(String label, String value) {
        return value.isEmpty() ? "" : ", " + label + ": " + value;
    }

    private void attachments(String type, long id, boolean include) {
        if (!include) {
            return;
        }
        for (Photo photo : repo.photos(type, id)) {
            File file = PhotoStore.file(context, photo.file);
            if (file == null) {
                continue;
            }
            if (!PhotoStore.isPdf(photo.file)) {
                if (roomForImage()) {
                    image(PhotoStore.decode(context, file, IMAGE_SIDE));
                }
                continue;
            }
            int pages = PhotoStore.pdfPageCount(context, file);
            for (int i = 0; i < Math.min(pages, MAX_PDF_PAGES); i++) {
                if (roomForImage()) {
                    image(PhotoStore.renderPdf(context, file, i, IMAGE_SIDE));
                }
            }
            if (pages > MAX_PDF_PAGES) {
                line(context.getString(R.string.pdf_pages_limit, MAX_PDF_PAGES, pages));
            }
        }
    }

    private boolean roomForImage() {
        if (images < MAX_IMAGES) {
            images++;
            return true;
        }
        skipped++;
        return false;
    }

    private void newPage() {
        if (page != null) {
            document.finishPage(page);
        }
        page = document.startPage(
                new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++pageNumber).create());
        y = MARGIN;
        footer();
    }

    /** A thin rule, the patient's name and the page number at the foot of every page. */
    private void footer() {
        Canvas canvas = page.getCanvas();
        Paint rule = new Paint();
        rule.setColor(LINE);
        canvas.drawRect(MARGIN, HEIGHT - 34, WIDTH - MARGIN, HEIGHT - 33, rule);
        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(GREY_TEXT);
        text.setTextSize(9);
        CharSequence left = TextUtils.ellipsize(
                context.getString(R.string.pdf_footer, footerName), text,
                WIDTH - 2 * MARGIN - 70, TextUtils.TruncateAt.END);
        canvas.drawText(left, 0, left.length(), MARGIN, HEIGHT - 20, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(context.getString(R.string.pdf_page, pageNumber), WIDTH - MARGIN,
                HEIGHT - 20, text);
    }

    /** Section title in the brand colour with a rule under it. */
    private void heading(String text) {
        if (y + 40 > BOTTOM) {
            newPage();
        }
        y += 12;
        draw(text, 14, true, TEAL, MARGIN, WIDTH - 2 * MARGIN);
        Paint rule = new Paint();
        rule.setColor(TEAL);
        page.getCanvas().drawRect(MARGIN, y, WIDTH - MARGIN, y + 1.5f, rule);
        y += 8;
    }

    /** Shaded title for one visit, record or vaccination. */
    private void bar(String text) {
        if (y + 60 > BOTTOM) {
            newPage();
        }
        y += 12;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(12);
        TextPaint measure = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        measure.setTextSize(12);
        measure.setFakeBoldText(true);
        int pad = 6;
        StaticLayout layout = new StaticLayout(text, measure, WIDTH - 2 * MARGIN - 2 * pad,
                Layout.Alignment.ALIGN_NORMAL, 1.25f, 0f, false);
        int height = layout.getHeight() + 2 * pad;
        paint.setColor(TEAL_LIGHT);
        page.getCanvas().drawRect(MARGIN, y, WIDTH - MARGIN, y + height, paint);
        paint.setColor(TEAL);
        page.getCanvas().drawRect(MARGIN, y, MARGIN + 3, y + height, paint);
        measure.setColor(Color.BLACK);
        page.getCanvas().save();
        page.getCanvas().translate(MARGIN + pad + 3, y + pad);
        layout.draw(page.getCanvas());
        page.getCanvas().restore();
        y += height + 6;
    }

    /** Key facts in two columns on a light panel; empty values are left out. */
    private void facts(String[][] pairs) {
        java.util.List<String[]> shown = new java.util.ArrayList<String[]>();
        for (String[] pair : pairs) {
            if (!pair[1].isEmpty()) {
                shown.add(pair);
            }
        }
        if (shown.isEmpty()) {
            return;
        }
        int rows = (shown.size() + 1) / 2;
        int rowHeight = 36;
        int height = rows * rowHeight + 10;
        if (y + height > BOTTOM) {
            newPage();
        }
        Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        box.setColor(GREY_BOX);
        page.getCanvas().drawRoundRect(new RectF(MARGIN, y, WIDTH - MARGIN, y + height), 6, 6, box);
        int cell = (WIDTH - 2 * MARGIN) / 2;
        TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        label.setTextSize(9);
        label.setColor(GREY_TEXT);
        TextPaint value = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        value.setTextSize(12);
        value.setFakeBoldText(true);
        value.setColor(Color.BLACK);
        for (int i = 0; i < shown.size(); i++) {
            int x = MARGIN + 10 + (i % 2) * cell;
            int top = y + 6 + (i / 2) * rowHeight;
            CharSequence name = TextUtils.ellipsize(shown.get(i)[0], label, cell - 20,
                    TextUtils.TruncateAt.END);
            CharSequence text = TextUtils.ellipsize(shown.get(i)[1], value, cell - 20,
                    TextUtils.TruncateAt.END);
            page.getCanvas().drawText(name, 0, name.length(), x, top + 12, label);
            page.getCanvas().drawText(text, 0, text.length(), x, top + 28, value);
        }
        y += height + 8;
    }

    /** A tinted box with a small title and text; used for the allergy and avoid information. */
    private void callout(String title, String text, int background, int foreground) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(11);
        paint.setColor(foreground);
        SpannableStringBuilder body = new SpannableStringBuilder(title.toUpperCase() + "\n");
        body.setSpan(new StyleSpan(Typeface.BOLD), 0, body.length(), 0);
        body.append(text);
        int pad = 10;
        // A little extra line height so that Tamil glyphs are not cut off.
        StaticLayout layout = new StaticLayout(body, paint, WIDTH - 2 * MARGIN - 2 * pad,
                Layout.Alignment.ALIGN_NORMAL, 1.3f, 0f, false);
        int height = layout.getHeight() + 2 * pad;
        if (y + height > BOTTOM) {
            newPage();
        }
        Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        box.setColor(background);
        page.getCanvas().drawRoundRect(new RectF(MARGIN, y, WIDTH - MARGIN, y + height), 6, 6, box);
        page.getCanvas().save();
        page.getCanvas().translate(MARGIN + pad, y + pad);
        layout.draw(page.getCanvas());
        page.getCanvas().restore();
        y += height + 8;
    }

    private void line(String text) {
        draw(text, 11, false, Color.BLACK, MARGIN, WIDTH - 2 * MARGIN);
    }

    /** "Label: value" with the label in bold. Empty values are left out. */
    private void field(String label, String value) {
        if (value.isEmpty()) {
            return;
        }
        SpannableStringBuilder text = new SpannableStringBuilder(label + ": ");
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, text.length(), 0);
        text.append(value);
        draw(text, 11, false, Color.BLACK, MARGIN, WIDTH - 2 * MARGIN);
    }

    /** A medicine as an indented bullet with the name in bold. */
    private void medicineLine(String name, String rest) {
        SpannableStringBuilder text = new SpannableStringBuilder("\u2022 " + name);
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, text.length(), 0);
        text.append(rest);
        draw(text, 11, false, Color.BLACK, MARGIN + 8, WIDTH - 2 * MARGIN - 8);
    }

    /**
     * Wraps text to the given width and continues on new pages as needed. StaticLayout only
     * decides where lines break. Each line is then drawn with room of its own and no clipping:
     * Tamil glyphs are taller than the Latin font's line height. Bold spans are kept.
     */
    private void draw(CharSequence text, int size, boolean bold, int color, int x, int width) {
        if (text.length() == 0) {
            return;
        }
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setFakeBoldText(bold);
        paint.setColor(color);
        StaticLayout layout = new StaticLayout(text, paint, width,
                Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
        boolean tall = hasTamil(text.toString());
        int height = Math.round(size * (tall ? 1.7f : 1.35f));
        for (int i = 0; i < layout.getLineCount(); i++) {
            int start = layout.getLineStart(i);
            int end = layout.getLineEnd(i);
            while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
                end--;
            }
            if (end <= start) {
                continue;
            }
            if (y + height > BOTTOM) {
                newPage();
            }
            // One line at a time, so that every line can take the room it needs.
            StaticLayout one = new StaticLayout(text.subSequence(start, end), paint, width + 8,
                    Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
            page.getCanvas().save();
            page.getCanvas().translate(x, y + Math.max(0, (height - one.getHeight()) / 2f));
            one.draw(page.getCanvas());
            page.getCanvas().restore();
            y += height;
        }
    }

    private static boolean hasTamil(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.UnicodeBlock.of(text.charAt(i)) == Character.UnicodeBlock.TAMIL) {
                return true;
            }
        }
        return false;
    }

    private void image(Bitmap bitmap) {
        if (bitmap == null) {
            line(context.getString(R.string.pdf_image_unreadable));
            return;
        }
        float scale = Math.min((float) (WIDTH - 2 * MARGIN) / bitmap.getWidth(),
                (float) (BOTTOM - MARGIN) / bitmap.getHeight());
        int width = Math.round(bitmap.getWidth() * scale);
        int height = Math.round(bitmap.getHeight() * scale);
        if (y + 8 + height > BOTTOM) {
            newPage();
        } else {
            y += 8;
        }
        page.getCanvas().drawBitmap(bitmap, null, new Rect(MARGIN, y, MARGIN + width, y + height),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        y += height;
    }
}
