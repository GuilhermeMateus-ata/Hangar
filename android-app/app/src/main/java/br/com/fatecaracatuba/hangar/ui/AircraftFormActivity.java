package br.com.fatecaracatuba.hangar.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.AircraftItem;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;

public final class AircraftFormActivity extends SessionActivity {
    static final String EXTRA_AIRCRAFT_ID = "aircraft_id";
    private long aircraftId;
    private HangarRepository repository;
    private TextView errorText;
    private Spinner qualificationSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_aircraft_form);
        if (!"ADMINISTRADOR".equals(SessionNavigation.profile(this))) {
            finish();
            return;
        }
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        errorText = findViewById(R.id.textAircraftError);
        setupSpinner(R.id.spinnerAircraftEngine,
                new String[]{"PISTAO", "TURBOELICE", "TURBOJATO", "TURBOFAN"});
        setupSpinner(R.id.spinnerAircraftFuel, new String[]{"AVGAS", "QAV"});
        qualificationSpinner = findViewById(R.id.spinnerAircraftQualification);
        List<OptionItem> qualifications = new ArrayList<>();
        qualifications.add(new OptionItem(0, "Sem habilitação definida"));
        qualifications.addAll(repository.listQualifications());
        qualificationSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, qualifications));
        aircraftId = getIntent().getLongExtra(EXTRA_AIRCRAFT_ID, -1);
        if (aircraftId > 0) {
            AircraftItem item = repository.listAircraft().stream()
                    .filter(row -> row.id == aircraftId).findFirst().orElse(null);
            if (item == null) { finish(); return; }
            ((TextView) findViewById(R.id.textAircraftTitle)).setText("Editar aeronave");
            field(R.id.inputAircraftRegistration).setText(item.registration);
            field(R.id.inputAircraftModel).setText(item.model);
            field(R.id.inputAircraftManufacturer).setText(item.manufacturer);
            field(R.id.inputAircraftManual).setText(item.manual);
            field(R.id.inputAircraftPhoto).setText(item.photo);
            field(R.id.inputAircraftYear).setText(Integer.toString(item.year));
            field(R.id.inputAircraftHours).setText(Double.toString(item.engineHours));
            field(R.id.inputAircraftHours).setEnabled(false);
            field(R.id.inputAircraftLimit).setText(Double.toString(item.engineLimit));
            select(R.id.spinnerAircraftEngine, item.engineType);
            select(R.id.spinnerAircraftFuel, item.fuelType);
            for (int i = 0; i < qualifications.size(); i++) {
                if (qualifications.get(i).id == item.qualificationId) qualificationSpinner.setSelection(i);
            }
        }
        findViewById(R.id.pickManual).setOnClickListener(v -> pick(1, "application/pdf"));
        findViewById(R.id.pickPhoto).setOnClickListener(v -> pick(2, "image/*"));
        findViewById(R.id.buttonAircraftSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonAircraftCancel).setOnClickListener(view -> finish());
    }

    private void setupSpinner(int id, String[] values) {
        Spinner spinner = findViewById(id);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
    }

    private void save() {
        OptionItem qualification = (OptionItem) qualificationSpinner.getSelectedItem();
        OperationResult result = repository.saveAircraft(
                SessionNavigation.userId(this), aircraftId, text(R.id.inputAircraftRegistration),
                text(R.id.inputAircraftModel), text(R.id.inputAircraftManufacturer),
                text(R.id.inputAircraftManual), text(R.id.inputAircraftPhoto), text(R.id.inputAircraftYear),
                selected(R.id.spinnerAircraftEngine), selected(R.id.spinnerAircraftFuel),
                text(R.id.inputAircraftHours), text(R.id.inputAircraftLimit), qualification.id
        );
        if (result.isSuccess()) {
            Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        } else {
            errorText.setText(result.getMessage());
        }
    }

    private void select(int id, String value) {
        Spinner spinner = findViewById(id);
        for (int i = 0; i < spinner.getCount(); i++) {
            if (value.equals(spinner.getItemAtPosition(i))) spinner.setSelection(i);
        }
    }

    private void pick(int request, String type) {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType(type)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), request);
        } catch (android.content.ActivityNotFoundException e) {
            errorText.setText("Seletor de arquivos indisponível.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            field(request == 1 ? R.id.inputAircraftManual : R.id.inputAircraftPhoto).setText(uri.toString());
            errorText.setText("");
        } catch (SecurityException e) {
            errorText.setText("Selecione um arquivo que permita acesso permanente.");
        }
    }

    private EditText field(int id) {
        return findViewById(id);
    }

    private String text(int id) {
        return ((EditText) findViewById(id)).getText().toString();
    }

    private String selected(int id) {
        return ((Spinner) findViewById(id)).getSelectedItem().toString();
    }
}
