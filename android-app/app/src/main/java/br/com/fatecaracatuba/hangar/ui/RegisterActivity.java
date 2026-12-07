package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.RegistrationRequest;

public final class RegisterActivity extends SessionActivity {
    static final String EXTRA_EDIT_USER = "edit_user";
    private long editId;
    private boolean firstAccess;
    public static final String EXTRA_FIRST_ACCESS = "first_access";

    @Override
    boolean requiresSession() {
        return !getIntent().getBooleanExtra(EXTRA_FIRST_ACCESS, false);
    }

    private Spinner profileSpinner;
    private LinearLayout administratorGroup;
    private LinearLayout pilotGroup;
    private LinearLayout mechanicGroup;
    private TextView errorText;
    private UserRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_register);

        repository = new UserRepository(DatabaseHelper.getInstance(this));
        profileSpinner = findViewById(R.id.spinnerCadastroPerfil);
        administratorGroup = findViewById(R.id.groupAdministrador);
        pilotGroup = findViewById(R.id.groupPiloto);
        mechanicGroup = findViewById(R.id.groupMecanico);
        errorText = findViewById(R.id.textCadastroErro);

        firstAccess = getIntent().getBooleanExtra(EXTRA_FIRST_ACCESS, false);
        editId = getIntent().getLongExtra(EXTRA_EDIT_USER, -1);
        if (!firstAccess && !"ADMINISTRADOR".equals(SessionNavigation.profile(this))) { finish(); return; }
        RegistrationRequest current = editId > 0
                ? repository.loadUserForEdit(SessionNavigation.userId(this), editId) : null;
        if (editId > 0 && current == null) {
            Toast.makeText(this, "Sem permissão para editar esta conta.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        String[] profiles = current != null ? new String[]{current.profile}
                : firstAccess ? new String[]{"ADMINISTRADOR"}
                : repository.isMaster(SessionNavigation.userId(this))
                    ? new String[]{"PILOTO", "MECANICO", "ADMINISTRADOR"}
                    : new String[]{"PILOTO", "MECANICO"};
        if (current != null) {
            fill(current);
            findViewById(R.id.inputSenhaCadastro).setVisibility(View.GONE);
            ((TextView) findViewById(R.id.textCadastroTitle)).setText("Editar usuário");
        }
        profileSpinner.setAdapter(new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                profiles
        ));
        profileSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateProfileFields(parent.getItemAtPosition(position).toString());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                updateProfileFields("ADMINISTRADOR");
            }
        });

        findViewById(R.id.buttonSalvarCadastro).setOnClickListener(view -> save());
        findViewById(R.id.buttonCancelarCadastro).setOnClickListener(view -> finish());
    }

    private void updateProfileFields(String profile) {
        administratorGroup.setVisibility(editId <= 0 && "ADMINISTRADOR".equals(profile) ? View.VISIBLE : View.GONE);
        pilotGroup.setVisibility("PILOTO".equals(profile) ? View.VISIBLE : View.GONE);
        mechanicGroup.setVisibility("MECANICO".equals(profile) ? View.VISIBLE : View.GONE);
        showError(null);
    }

    private void save() {
        RegistrationRequest request = new RegistrationRequest();
        request.profile = profileSpinner.getSelectedItem().toString();
        request.name = text(R.id.inputNome);
        request.email = text(R.id.inputEmail);
        request.phone = text(R.id.inputTelefone);
        request.username = text(R.id.inputNomeUsuario);
        request.password = ((EditText) findViewById(R.id.inputSenhaCadastro)).getText().toString();

        if ("ADMINISTRADOR".equals(request.profile)) {
            request.hangarName = text(R.id.inputHangarNome);
            request.hangarLocation = text(R.id.inputHangarLocalizacao);
        } else if ("PILOTO".equals(request.profile)) {
            request.cpf = text(R.id.inputPilotoCpf);
            request.birthDate = text(R.id.inputPilotoNascimento);
            request.license = text(R.id.inputPilotoLicenca);
            request.licenseCategory = text(R.id.inputPilotoCategoria);
            request.licenseExpiration = text(R.id.inputPilotoValidade);
            request.flightHours = text(R.id.inputPilotoHoras);
            request.qualifications = text(R.id.inputPilotoHabilitacoes);
        } else {
            request.cpf = text(R.id.inputMecanicoCpf);
            request.creaAnac = text(R.id.inputMecanicoCrea);
            request.certificateUri = text(R.id.inputMecanicoCertificado);
            request.certificateExpiration = text(R.id.inputMecanicoValidade);
            request.experienceYears = text(R.id.inputMecanicoExperiencia);
            request.specializations = text(R.id.inputMecanicoEspecializacoes);
        }

        OperationResult result = editId > 0
                ? repository.editUser(SessionNavigation.userId(this), editId, request)
                : repository.register(request, SessionNavigation.userId(this), firstAccess);
        if (!result.isSuccess()) {
            showError(result.getMessage());
            return;
        }

        Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
        finish();
    }

    private void fill(RegistrationRequest r) {
        fill(R.id.inputNome, r.name);
        fill(R.id.inputEmail, r.email);
        fill(R.id.inputTelefone, r.phone);
        fill(R.id.inputNomeUsuario, r.username);
        fill(R.id.inputPilotoCpf, r.cpf);
        fill(R.id.inputPilotoNascimento, r.birthDate);
        fill(R.id.inputPilotoLicenca, r.license);
        fill(R.id.inputPilotoCategoria, r.licenseCategory);
        fill(R.id.inputPilotoValidade, r.licenseExpiration);
        fill(R.id.inputPilotoHoras, r.flightHours);
        fill(R.id.inputPilotoHabilitacoes, r.qualifications);
        fill(R.id.inputMecanicoCpf, r.cpf);
        fill(R.id.inputMecanicoCrea, r.creaAnac);
        fill(R.id.inputMecanicoCertificado, r.certificateUri);
        fill(R.id.inputMecanicoValidade, r.certificateExpiration);
        fill(R.id.inputMecanicoExperiencia, r.experienceYears);
        fill(R.id.inputMecanicoEspecializacoes, r.specializations);
    }

    private void fill(int id, String value) {
        ((EditText) findViewById(id)).setText(value);
    }

    private String text(int viewId) {
        EditText input = findViewById(viewId);
        return input.getText().toString().trim();
    }

    private void showError(String message) {
        if (message == null || message.isEmpty()) {
            errorText.setText("");
            errorText.setVisibility(View.GONE);
        } else {
            errorText.setText(message);
            errorText.setVisibility(View.VISIBLE);
        }
    }
}
