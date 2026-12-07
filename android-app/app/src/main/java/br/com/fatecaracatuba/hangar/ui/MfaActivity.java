package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;

public final class MfaActivity extends SessionActivity {
    private UserRepository repository;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_mfa);
        repository = new UserRepository(DatabaseHelper.getInstance(this));
        statusText = findViewById(R.id.textMfaStatus);
        generateCode();
        findViewById(R.id.buttonMfaGenerate).setOnClickListener(view -> generateCode());
        findViewById(R.id.buttonMfaConfirm).setOnClickListener(view -> confirm());
        findViewById(R.id.buttonMfaCancel).setOnClickListener(view -> finish());
    }

    private void generateCode() {
        OperationResult result = repository.createMfaChallenge(SessionNavigation.userId(this));
        statusText.setText(result.getMessage());
    }

    private void confirm() {
        String code = ((EditText) findViewById(R.id.inputMfaCode)).getText().toString();
        OperationResult result = repository.verifyMfa(SessionNavigation.userId(this), code);
        statusText.setText(result.getMessage());
        if (!result.isSuccess()) return;
        SessionNavigation.completeMfa(this);
    }

    @Override
    boolean requiresPendingMfa() {
        return true;
    }
}
