package br.com.fatecaracatuba.hangar.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;
import br.com.fatecaracatuba.hangar.model.ScheduleItem;

public final class FlightFormActivity extends SessionActivity {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String EXTRA_SCHEDULE_ID = "schedule_id";
    private static final String EXTRA_SCHEDULE_LABEL = "schedule_label";
    private static final String EXTRA_SCHEDULE_START = "schedule_start";
    private static final String EXTRA_SCHEDULE_END = "schedule_end";
    private HangarRepository repository;
    private Spinner aircraftSpinner;
    private Spinner pilotSpinner;
    private TextView errorText;
    private long scheduleId;

    static Intent forSchedule(Activity source, ScheduleItem item) {
        return SessionNavigation.to(source, FlightFormActivity.class)
                .putExtra(EXTRA_SCHEDULE_ID, item.id)
                .putExtra(EXTRA_SCHEDULE_LABEL, item.aircraft + "\nPiloto: " + item.pilot)
                .putExtra(EXTRA_SCHEDULE_START, item.start)
                .putExtra(EXTRA_SCHEDULE_END, item.end);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_flight_form);
        String profile = SessionNavigation.profile(this);
        if (!"ADMINISTRADOR".equals(profile) && !"PILOTO".equals(profile)) {
            finish();
            return;
        }
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        aircraftSpinner = findViewById(R.id.spinnerFlightAircraft);
        pilotSpinner = findViewById(R.id.spinnerFlightPilot);
        errorText = findViewById(R.id.textFlightError);
        scheduleId = getIntent().getLongExtra(EXTRA_SCHEDULE_ID, -1);
        boolean linked = scheduleId > 0;
        boolean showPilot = !linked && !"PILOTO".equals(profile);
        findViewById(R.id.labelFlightPilot).setVisibility(showPilot ? View.VISIBLE : View.GONE);
        pilotSpinner.setVisibility(showPilot ? View.VISIBLE : View.GONE);
        LocalDateTime now = LocalDateTime.now();
        String start = now.minusHours(2).format(FORMAT);
        String end = now.minusHours(1).format(FORMAT);
        if (linked) {
            aircraftSpinner.setVisibility(View.GONE);
            TextView summary = findViewById(R.id.textFlightSchedule);
            summary.setText(getIntent().getStringExtra(EXTRA_SCHEDULE_LABEL));
            summary.setVisibility(View.VISIBLE);
            start = toInputTime(getIntent().getStringExtra(EXTRA_SCHEDULE_START));
            end = toInputTime(getIntent().getStringExtra(EXTRA_SCHEDULE_END));
            String nowText = now.format(FORMAT);
            if (end.compareTo(nowText) > 0) end = nowText;
        } else {
            setOptions(aircraftSpinner, repository.listAircraftOptions(false));
            setOptions(pilotSpinner, repository.listPilots(
                    "PILOTO".equals(profile) ? SessionNavigation.userId(this) : null));
        }
        ((EditText) findViewById(R.id.inputFlightStart)).setText(start);
        ((EditText) findViewById(R.id.inputFlightEnd)).setText(end);
        findViewById(R.id.buttonFlightSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonFlightCancel).setOnClickListener(view -> finish());
    }

    private void save() {
        long author = SessionNavigation.userId(this);
        String start = text(R.id.inputFlightStart);
        String end = text(R.id.inputFlightEnd);
        String hours = text(R.id.inputFlightHours);
        OperationResult result;
        if (scheduleId > 0) {
            result = repository.completeSchedule(author, scheduleId, start, end, hours);
        } else {
            OptionItem aircraft = selected(aircraftSpinner);
            OptionItem pilot = selected(pilotSpinner);
            if (aircraft == null || pilot == null) {
                errorText.setText("Cadastre uma aeronave e um piloto válido.");
                return;
            }
            result = repository.createFlight(author, aircraft.id, pilot.id, start, end, hours);
        }
        if (result.isSuccess()) {
            Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        } else {
            errorText.setText(result.getMessage());
        }
    }

    private String toInputTime(String storedTime) {
        return storedTime == null || storedTime.length() < 16
                ? "" : storedTime.substring(0, 16).replace('T', ' ');
    }

    private void setOptions(Spinner spinner, List<OptionItem> options) {
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, options));
    }

    private OptionItem selected(Spinner spinner) {
        return spinner.getSelectedItem() instanceof OptionItem
                ? (OptionItem) spinner.getSelectedItem() : null;
    }

    private String text(int id) {
        return ((EditText) findViewById(id)).getText().toString();
    }
}
