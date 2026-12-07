package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;

public final class DashboardActivity extends SessionActivity {
    private UserRepository repository;
    private TextView aircraftText;
    private TextView schedulesText;
    private TextView maintenanceText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_dashboard);

        repository = new UserRepository(DatabaseHelper.getInstance(this));
        String name = SessionNavigation.name(this);
        String profile = SessionNavigation.profile(this);

        TextView welcomeText = findViewById(R.id.textBoasVindas);
        TextView profileText = findViewById(R.id.textPerfil);
        aircraftText = findViewById(R.id.textAeronaves);
        schedulesText = findViewById(R.id.textAgendamentos);
        maintenanceText = findViewById(R.id.textManutencoes);
        Button registerButton = findViewById(R.id.buttonCadastrarUsuario);
        Button aircraftButton = findViewById(R.id.buttonAeronaves);
        Button schedulesButton = findViewById(R.id.buttonAgendamentos);
        Button maintenanceButton = findViewById(R.id.buttonManutencoes);
        Button flightsButton = findViewById(R.id.buttonVoos);
        Button alertsButton = findViewById(R.id.buttonAlertas);
        Button documentsButton = findViewById(R.id.buttonDocumentos);
        Button settingsButton = findViewById(R.id.buttonPreferencias);
        Button logoutButton = findViewById(R.id.buttonSair);

        welcomeText.setText("Olá, " + firstName(name));
        profileText.setText("Perfil: " + friendlyProfile(profile));
        registerButton.setVisibility(
                "ADMINISTRADOR".equals(profile) ? View.VISIBLE : View.GONE
        );
        registerButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, UserListActivity.class)
        ));
        aircraftButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, AircraftListActivity.class)
        ));
        schedulesButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, ScheduleListActivity.class)
        ));
        maintenanceButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, MaintenanceListActivity.class)
        ));
        flightsButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, FlightListActivity.class)
        ));
        alertsButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, AlertListActivity.class)
        ));
        documentsButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, DocumentListActivity.class)
        ));
        settingsButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, SettingsActivity.class)
        ));
        logoutButton.setOnClickListener(view -> SessionNavigation.returnToLogin(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        aircraftText.setText("Aeronaves cadastradas\n" + repository.countAircraft());
        schedulesText.setText("Agendamentos ativos\n" + repository.countActiveSchedules());
        maintenanceText.setText("Manutenções em aberto\n" + repository.countOpenMaintenance());
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "usuário";
        }
        return fullName.trim().split("\\s+")[0];
    }

    private String friendlyProfile(String profile) {
        if ("MECANICO".equals(profile)) {
            return "Mecânico";
        }
        if ("PILOTO".equals(profile)) {
            return "Piloto";
        }
        return "Administrador";
    }
}
