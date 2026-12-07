package br.com.fatecaracatuba.hangar.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.model.AircraftStatusChange;

final class AircraftHistoryDialog {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/uuuu 'às' HH:mm", Locale.ROOT);

    private AircraftHistoryDialog() {}

    static void show(Activity activity, String registration, List<AircraftStatusChange> changes) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.aircraft_history_title, registration))
                .setPositiveButton(R.string.aircraft_history_close, null);
        if (changes.isEmpty()) {
            dialog.setMessage(R.string.aircraft_history_empty).show();
            return;
        }

        LayoutInflater inflater = activity.getLayoutInflater();
        View content = inflater.inflate(R.layout.dialog_aircraft_history, null);
        LinearLayout entries = content.findViewById(R.id.historyEntries);
        for (AircraftStatusChange change : changes) {
            View card = inflater.inflate(R.layout.item_aircraft_history, entries, false);
            ((TextView) card.findViewById(R.id.historyTransition)).setText(
                    activity.getString(R.string.aircraft_history_transition,
                            AircraftStatusDialog.label(change.previousStatus),
                            AircraftStatusDialog.label(change.newStatus)));
            ((TextView) card.findViewById(R.id.historyDate)).setText(formatTimestamp(change.changedAt));
            ((TextView) card.findViewById(R.id.historyAuthor)).setText(
                    activity.getString(R.string.aircraft_history_author, change.author));
            TextView reason = card.findViewById(R.id.historyReason);
            if (change.reason != null && !change.reason.trim().isEmpty()) {
                reason.setText(activity.getString(R.string.aircraft_history_reason, change.reason));
                reason.setVisibility(View.VISIBLE);
            }
            TextView expected = card.findViewById(R.id.historyExpectedReturn);
            if (change.expectedReturn != null && !change.expectedReturn.trim().isEmpty()) {
                expected.setText(activity.getString(R.string.aircraft_history_return,
                        formatDate(change.expectedReturn)));
                expected.setVisibility(View.VISIBLE);
            }
            entries.addView(card);
        }
        dialog.setView(content).show();
    }

    private static String formatTimestamp(String value) {
        try {
            return Instant.parse(value).atZone(ZoneId.systemDefault()).format(DATE_TIME);
        } catch (DateTimeParseException ignored) {
            return value;
        }
    }

    private static String formatDate(String value) {
        try {
            return LocalDate.parse(value).format(DATE);
        } catch (DateTimeParseException ignored) {
            return value;
        }
    }
}
