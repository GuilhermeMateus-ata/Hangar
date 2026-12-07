package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;

public final class ScheduleFormActivity extends SessionActivity {
    private HangarRepository repository;
    private Spinner aircraftSpinner;
    private Spinner pilotSpinner;
    private TextView errorText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_schedule_form);
        String profile = SessionNavigation.profile(this);
        if (!"ADMINISTRADOR".equals(profile) && !"PILOTO".equals(profile)) {
            finish();
            return;
        }
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        aircraftSpinner = findViewById(R.id.spinnerScheduleAircraft);
        pilotSpinner = findViewById(R.id.spinnerSchedulePilot);
        errorText = findViewById(R.id.textScheduleError);
        setOptions(aircraftSpinner, repository.listAircraftOptions(true));
        setOptions(pilotSpinner, repository.listPilots(
                "PILOTO".equals(profile) ? SessionNavigation.userId(this) : null
        ));
        TextView pilotLabel = findViewById(R.id.labelSchedulePilot);
        pilotLabel.setVisibility("PILOTO".equals(profile) ? View.GONE : View.VISIBLE);
        pilotSpinner.setVisibility("PILOTO".equals(profile) ? View.GONE : View.VISIBLE);
        findViewById(R.id.buttonScheduleSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonScheduleCancel).setOnClickListener(view -> finish());
    }

    private void save() {
        OptionItem aircraft = selected(aircraftSpinner);
        OptionItem pilot = selected(pilotSpinner);
        if (aircraft == null || pilot == null) {
            errorText.setText("Cadastre uma aeronave ativa e um piloto válido antes de agendar.");
            return;
        }
        OperationResult result = repository.createSchedule(
                SessionNavigation.userId(this), aircraft.id, pilot.id, text(R.id.inputScheduleStart), text(R.id.inputScheduleEnd),
                text(R.id.inputSchedulePurpose), text(R.id.inputScheduleOrigin),
                text(R.id.inputScheduleDestination), text(R.id.inputSchedulePassengers)
        );
        if (result.isSuccess()) {
            Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        } else {
            errorText.setText(result.getMessage());
        }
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
