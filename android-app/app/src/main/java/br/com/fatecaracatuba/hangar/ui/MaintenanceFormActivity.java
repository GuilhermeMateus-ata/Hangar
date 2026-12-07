package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;

public final class MaintenanceFormActivity extends SessionActivity {
    private HangarRepository repository;
    private Spinner aircraftSpinner;
    private Spinner mechanicSpinner;
    private Spinner typeSpinner;
    private TextView errorText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_maintenance_form);
        String profile = SessionNavigation.profile(this);
        if (!"ADMINISTRADOR".equals(profile) && !"MECANICO".equals(profile)) {
            finish();
            return;
        }
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        aircraftSpinner = findViewById(R.id.spinnerMaintenanceAircraft);
        mechanicSpinner = findViewById(R.id.spinnerMaintenanceMechanic);
        typeSpinner = findViewById(R.id.spinnerMaintenanceType);
        errorText = findViewById(R.id.textMaintenanceError);
        setOptions(aircraftSpinner, repository.listAircraftOptions(false));
        setOptions(mechanicSpinner, repository.listMechanics(
                "MECANICO".equals(profile) ? SessionNavigation.userId(this) : null
        ));
        typeSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"PREVENTIVA", "CORRETIVA", "PREDITIVA"}));
        TextView mechanicLabel = findViewById(R.id.labelMaintenanceMechanic);
        mechanicLabel.setVisibility("MECANICO".equals(profile) ? View.GONE : View.VISIBLE);
        mechanicSpinner.setVisibility("MECANICO".equals(profile) ? View.GONE : View.VISIBLE);
        ((EditText) findViewById(R.id.inputMaintenanceDate)).setText(LocalDate.now().toString());
        findViewById(R.id.buttonMaintenanceSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonMaintenanceCancel).setOnClickListener(view -> finish());
    }

    private void save() {
        OptionItem aircraft = selected(aircraftSpinner);
        OptionItem mechanic = selected(mechanicSpinner);
        if (aircraft == null || mechanic == null) {
            errorText.setText("Cadastre uma aeronave e um mecânico antes de registrar a manutenção.");
            return;
        }
        OperationResult result = repository.createMaintenance(
                aircraft.id, mechanic.id, SessionNavigation.userId(this),
                typeSpinner.getSelectedItem().toString(), text(R.id.inputMaintenanceDate),
                text(R.id.inputMaintenanceIssue), text(R.id.inputMaintenanceDescription)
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
