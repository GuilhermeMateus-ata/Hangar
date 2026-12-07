package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;

public final class RecoveryActivity extends HangarActivity {
    private UserRepository repository;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recovery);
        repository = new UserRepository(DatabaseHelper.getInstance(this));
        statusText = findViewById(R.id.textRecoveryStatus);
        findViewById(R.id.buttonRecoveryCode).setOnClickListener(view -> generateCode());
        findViewById(R.id.buttonRecoveryReset).setOnClickListener(view -> resetPassword());
        findViewById(R.id.buttonRecoveryBack).setOnClickListener(view -> finish());
    }

    private void generateCode() {
        OperationResult result = repository.requestPasswordRecovery(text(R.id.inputRecoveryIdentifier));
        statusText.setText(result.getMessage());
    }

    private void resetPassword() {
        OperationResult result = repository.resetPassword(
                text(R.id.inputRecoveryIdentifier), text(R.id.inputRecoveryCode),
                text(R.id.inputRecoveryPassword)
        );
        statusText.setText(result.getMessage());
        if (result.isSuccess()) {
            Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private String text(int id) {
        return ((EditText) findViewById(id)).getText().toString();
    }
}
