package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;

public final class SettingsActivity extends SessionActivity {
    private UserRepository repository;
    private CheckBox pushCheck;
    private CheckBox emailCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_settings);
        repository = new UserRepository(DatabaseHelper.getInstance(this));
        pushCheck = findViewById(R.id.checkPush);
        emailCheck = findViewById(R.id.checkEmail);
        ((TextView) findViewById(R.id.textSettingsUser)).setText(
                SessionNavigation.name(this)
                        + " • " + SessionNavigation.profile(this)
        );
        boolean[] preferences = repository.getNotificationPreferences(
                SessionNavigation.userId(this)
        );
        pushCheck.setChecked(preferences[0]);
        emailCheck.setChecked(preferences[1]);
        findViewById(R.id.buttonSettingsSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonSettingsBack).setOnClickListener(view -> finish());
    }

    private void save() {
        OperationResult result = repository.saveNotificationPreferences(
                SessionNavigation.userId(this), pushCheck.isChecked(), emailCheck.isChecked()
        );
        Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
        if (result.isSuccess()) finish();
    }
}
