package com.tsi.kidsmed.data;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.logic.Failure;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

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

    private final Context context;
    private final Repo repo;
    private final PdfDocument document = new PdfDocument();
    private PdfDocument.Page page;
    private int y;
    private int pageNumber;
    private int images;
    private int skipped;

    private SummaryPdf(Context context) {
        this.context = Lang.wrap(context);
        this.repo = new Repo(context);
    }

    /**
     * Keys are {@link #PROFILE} or a type ("visit", "record", "vaccination") followed by ':' and
     * the id. Older generated files are removed first.
     */
    public static File create(Context context, long childId, Set<String> keys, boolean photos)
            throws IOException {
        File dir = ShareProvider.directory(context);
        Files.delete(dir);
        dir = ShareProvider.directory(context);
        File target = new File(dir, "health-summary-" + Dates.today() + "-"
                + UUID.randomUUID().toString().substring(0, 8) + ".pdf");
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
        newPage();
        heading(context.getString(R.string.pdf_title, child.name), 18);
        line(context.getString(R.string.pdf_created, Dates.display(Dates.today())));
        if (keys.contains(PROFILE)) {
            profile(child);
        }
        for (Visit v : repo.visits(childId)) {
            if (keys.contains("visit:" + v.id)) {
                visit(v, photos);
            }
        }
        for (Record r : repo.records(childId)) {
            if (keys.contains("record:" + r.id)) {
                heading(Texts.value(context, r.type) + ": "
                        + Texts.recordTitle(context, r.title, r.type), 13);
                line(Dates.display(r.date));
                line(r.description);
                attachments(Repo.RECORD, r.id, photos);
            }
        }
        for (Vaccination x : repo.vaccinations(childId)) {
            if (keys.contains("vaccination:" + x.id)) {
                heading(context.getString(R.string.vaccination_option, x.name, x.doseNumber), 13);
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

    private void profile(Child child) {
        heading(context.getString(R.string.profile), 13);
        field(context.getString(R.string.relationship), Texts.value(context, child.relationship));
        field(context.getString(R.string.dob), Dates.display(child.dob));
        field(context.getString(R.string.gender), Texts.value(context, child.gender));
        field(context.getString(R.string.blood_group), Texts.value(context, child.bloodGroup));
        field(context.getString(R.string.height_cm), child.height);
        field(context.getString(R.string.weight_kg), child.weight);
        field(context.getString(R.string.allergies), child.allergies.isEmpty()
                ? context.getString(R.string.none_recorded_lower) : child.allergies);
        for (Avoid avoid : repo.avoidList(child.id)) {
            field(context.getString(R.string.avoid_title),
                    avoid.name + (avoid.reason.isEmpty() ? "" : " (" + avoid.reason + ")"));
        }
        field(context.getString(R.string.medical_history), child.history);
    }

    private void visit(Visit v, boolean photos) {
        heading(context.getString(R.string.visit_title, Dates.display(v.date)) + ": " + v.hospital, 13);
        field(context.getString(R.string.doctor), v.doctor);
        field(context.getString(R.string.symptoms), v.symptoms);
        field(context.getString(R.string.treatment), v.treatment);
        for (Medicine m : repo.medicines(v.id)) {
            line("- " + m.name + " (" + Texts.value(context, m.type) + ")"
                    + part(context.getString(R.string.part_dose), m.dose) + part(context.getString(R.string.part_frequency), m.frequency)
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
    }

    private void heading(String text, int size) {
        y += 12;
        draw(text, size, true);
    }

    private void line(String text) {
        draw(text, 11, false);
    }

    private void field(String label, String value) {
        if (!value.isEmpty()) {
            line(label + ": " + value);
        }
    }

    /** Wraps text to the page width and continues on new pages as needed. */
    private void draw(String text, int size, boolean bold) {
        if (text.isEmpty()) {
            return;
        }
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setFakeBoldText(bold);
        paint.setColor(Color.BLACK);
        // StaticLayout only decides where lines break. Each line is then drawn with room of its
        // own and no clipping: Tamil glyphs are taller than the Latin font's line height.
        StaticLayout layout = new StaticLayout(text, paint, WIDTH - 2 * MARGIN,
                Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
        boolean tall = hasTamil(text);
        int height = Math.round(size * (tall ? 1.7f : 1.35f));
        int baseline = Math.round(size * (tall ? 1.2f : 1f));
        for (int i = 0; i < layout.getLineCount(); i++) {
            int start = layout.getLineStart(i);
            int end = layout.getLineEnd(i);
            while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
                end--;
            }
            if (y + height > HEIGHT - MARGIN) {
                newPage();
            }
            page.getCanvas().drawText(text, start, end, MARGIN, y + baseline, paint);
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
                (float) (HEIGHT - 2 * MARGIN) / bitmap.getHeight());
        int width = Math.round(bitmap.getWidth() * scale);
        int height = Math.round(bitmap.getHeight() * scale);
        if (y + 8 + height > HEIGHT - MARGIN) {
            newPage();
        } else {
            y += 8;
        }
        page.getCanvas().drawBitmap(bitmap, null, new Rect(MARGIN, y, MARGIN + width, y + height),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        y += height;
    }
}
