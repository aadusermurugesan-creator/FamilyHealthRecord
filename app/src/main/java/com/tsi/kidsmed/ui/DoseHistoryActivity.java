package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.DoseHistory;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.NextDose;

/**
 * Taken and missed doses of the last 14 days, for one member or the whole family. It is built
 * from the reminders as they are set today and from the doses marked "Taken"; it does not know
 * about earlier changes of a reminder, so the screen says so.
 */
public class DoseHistoryActivity extends BaseActivity {
    /** One planned dose with its state, for the lines under a day. */
    private static final class Line {
        final String time;
        final String text;
        final boolean taken;
        final boolean missed;

        Line(String time, String text, boolean taken, boolean missed) {
            this.time = time;
            this.text = text;
            this.taken = taken;
            this.missed = missed;
        }
    }

    @Override
    void refresh() {
        final long childId = extra(CHILD_ID);
        Child child = childId == 0 ? null : repo.child(childId);
        long now = System.currentTimeMillis();
        String today = Dates.today();
        TimeZone zone = TimeZone.getDefault();
        List<DoseHistory.Day> days = new ArrayList<DoseHistory.Day>();
        List<List<Line>> lines = new ArrayList<List<Line>>();
        for (int back = 0; back < DoseHistory.DAYS; back++) {
            String date = Dates.addDays(today, -back);
            List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
            List<Line> dayLines = new ArrayList<Line>();
            for (Reminder r : repo.reminders()) {
                if ((childId != 0 && r.childId != childId)
                        || !MedicinePlanner.shows(r.paused, r.start, r.end, date)) {
                    continue;
                }
                for (String time : MedicinePlanner.times(r.times)) {
                    boolean taken = repo.isTaken(r.id, date, time);
                    long at = MedicinePlanner.triggerAt(date, time, zone);
                    slots.add(new NextDose.Slot(at, taken));
                    boolean missed = !taken && at < now - NextDose.LATE_WINDOW_MILLIS;
                    dayLines.add(new Line(time, (childId == 0 ? r.childName + ": " : "")
                            + r.medicine, taken, missed));
                }
            }
            if (!slots.isEmpty()) {
                days.add(DoseHistory.day(date, slots, now));
                java.util.Collections.sort(dayLines, new java.util.Comparator<Line>() {
                    @Override
                    public int compare(Line a, Line b) {
                        return a.time.compareTo(b.time);
                    }
                });
                lines.add(dayLines);
            }
        }
        titles(getString(R.string.dose_history),
                child == null ? getString(R.string.all_family) : child.name);
        content.removeAllViews();
        if (days.isEmpty()) {
            ui.emptyState(content, R.drawable.ic_bell, getString(R.string.dh_empty_title),
                    getString(R.string.dh_empty_text));
            return;
        }
        int[] totals = DoseHistory.totals(days);
        LinearLayout summary = ui.card(content, R.drawable.bg_card_static);
        if (totals[1] == 0) {
            ui.strong(summary, getString(R.string.dh_nothing_due));
        } else {
            ui.strong(summary, getString(R.string.dh_summary,
                    DoseHistory.percent(totals[0], totals[1]), DoseHistory.DAYS));
            ui.secondary(summary, getString(R.string.dh_counts, totals[0], totals[1]));
            ui.add(summary, ui.progressBar(R.drawable.bg_bar_track, R.drawable.bg_bar_fill,
                    DoseHistory.percent(totals[0], totals[1])), R.dimen.space_s,
                    LinearLayout.LayoutParams.MATCH_PARENT);
        }
        ui.secondary(summary, getString(R.string.dh_note));
        for (int i = 0; i < days.size(); i++) {
            DoseHistory.Day d = days.get(i);
            LinearLayout card = ui.card(content, (android.view.View.OnClickListener) null);
            String label = d.date.equals(today) ? getString(R.string.dh_today)
                    : Dates.display(d.date);
            ui.strong(card, label);
            StringBuilder counts = new StringBuilder(getString(R.string.home_progress,
                    d.taken, d.planned));
            if (d.missed > 0) {
                counts.append(" \u00b7 ").append(getString(R.string.dh_missed, d.missed));
            }
            ui.secondary(card, counts.toString());
            for (Line line : lines.get(i)) {
                String mark = line.taken ? "\u2713  " : (line.missed ? "\u2717  " : "\u2022  ");
                TextView view = ui.secondary(card, mark + Texts.time(this, line.time)
                        + "  " + line.text);
                if (line.taken) {
                    view.setTextColor(getResources().getColor(R.color.success));
                } else if (line.missed) {
                    view.setTextColor(getResources().getColor(R.color.danger));
                }
            }
        }
    }
}
