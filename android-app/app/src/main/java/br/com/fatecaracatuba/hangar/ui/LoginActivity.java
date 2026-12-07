package br.com.fatecaracatuba.hangar.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.LoginResult;

public final class LoginActivity extends HangarActivity {
    private Spinner profileSpinner;
    private EditText identifierInput;
    private EditText passwordInput;
    private TextView errorText;
    private UserRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        repository = new UserRepository(DatabaseHelper.getInstance(this));
        profileSpinner = findViewById(R.id.spinnerPerfil);
        identifierInput = findViewById(R.id.inputIdentificador);
        passwordInput = findViewById(R.id.inputSenha);
        errorText = findViewById(R.id.textErro);
        Button loginButton = findViewById(R.id.buttonEntrar);
        Button firstAccessButton = findViewById(R.id.buttonPrimeiroAcesso);
        Button recoveryButton = findViewById(R.id.buttonRecuperar);

        String[] profiles = {"ADMINISTRADOR", "PILOTO", "MECANICO"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                profiles
        );
        profileSpinner.setAdapter(adapter);

        loginButton.setOnClickListener(view -> performLogin());
        firstAccessButton.setOnClickListener(view -> openFirstAccess());
        recoveryButton.setOnClickListener(view -> startActivity(
                new Intent(this, RecoveryActivity.class)
        ));
    }

    private void performLogin() {
        hideKeyboard();
        showError(null);
        String profile = profileSpinner.getSelectedItem().toString();
        String identifier = identifierInput.getText().toString();
        char[] password = passwordInput.getText().toString().toCharArray();

        LoginResult result = repository.authenticate(profile, identifier, password);
        Arrays.fill(password, '\0');
        passwordInput.setText("");

        if (!result.isSuccess()) {
            showError(result.getMessage());
            return;
        }

        SessionNavigation.start(this, result);
    }

    private void openFirstAccess() {
        if (repository.countAdministrators() > 0) {
            Toast.makeText(
                    this,
                    "Já existe um administrador. Entre com uma conta administrativa para cadastrar usuários.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }
        Intent registration = new Intent(this, RegisterActivity.class);
        registration.putExtra(RegisterActivity.EXTRA_FIRST_ACCESS, true);
        startActivity(registration);
    }

    private void showError(String message) {
        if (message == null || message.isEmpty()) {
            errorText.setVisibility(View.GONE);
            errorText.setText("");
        } else {
            errorText.setText(message);
            errorText.setVisibility(View.VISIBLE);
        }
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            manager.hideSoftInputFromWindow(focused.getWindowToken(), 0);
        }
    }
}
