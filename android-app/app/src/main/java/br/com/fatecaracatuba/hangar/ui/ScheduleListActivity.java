package br.com.fatecaracatuba.hangar.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.ScheduleItem;

public final class ScheduleListActivity extends SessionActivity {
    private static final DateTimeFormatter MINUTE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private HangarRepository repository;
    private LinearLayout container;
    private TextView emptyText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_collection);
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        container = findViewById(R.id.collectionContainer);
        emptyText = findViewById(R.id.textCollectionEmpty);
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Agenda de voos");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Veja os horários e evite conflitos de uso das aeronaves."
        );
        String profile = SessionNavigation.profile(this);
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Novo agendamento");
        addButton.setVisibility("ADMINISTRADOR".equals(profile) || "PILOTO".equals(profile)
                ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, ScheduleFormActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listSchedules());
    }

    private void render(List<ScheduleItem> items) {
        container.removeAllViews();
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        String profile = SessionNavigation.profile(this);
        long userId = SessionNavigation.userId(this);
        for (ScheduleItem item : items) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    item.aircraft + "\nPiloto: " + item.pilot
                            + "\nInício: " + item.start + "\nTérmino: " + item.end
                            + "\nRota: " + fallback(item.origin) + " → " + fallback(item.destination)
                            + "\nFinalidade: " + fallback(item.purpose)
                            + "\nPassageiros: " + item.passengerCount + "\nStatus: " + item.status
            );
            Button action = card.findViewById(R.id.buttonItemAction);
            boolean hasActions = "ATIVO".equals(item.status)
                    && ("ADMINISTRADOR".equals(profile)
                    || ("PILOTO".equals(profile) && item.pilotId == userId));
            action.setVisibility(hasActions ? View.VISIBLE : View.GONE);
            action.setText("Ver ações");
            action.setOnClickListener(view -> showActions(item, userId, profile));
            container.addView(card);
        }
    }

    private void showActions(ScheduleItem item, long userId, String profile) {
        boolean started = item.start.replace('T', ' ')
                .compareTo(LocalDateTime.now().format(MINUTE_FORMAT) + ":59") <= 0;
        String[] actions = started
                ? new String[]{"Registrar voo e concluir", "Cancelar agendamento"}
                : new String[]{"Cancelar agendamento"};
        new AlertDialog.Builder(this)
                .setTitle(item.aircraft)
                .setItems(actions, (dialog, choice) -> {
                    if (started && choice == 0) {
                        startActivity(FlightFormActivity.forSchedule(this, item));
                    } else {
                        confirmCancellation(item, userId, profile);
                    }
                })
                .show();
    }

    private void confirmCancellation(ScheduleItem item, long userId, String profile) {
        new AlertDialog.Builder(this)
                .setTitle("Cancelar este agendamento?")
                .setNegativeButton("Voltar", null)
                .setPositiveButton("Cancelar agendamento", (dialog, choice) -> {
                    OperationResult result = repository.cancelSchedule(item.id, userId, profile);
                    Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
                    render(repository.listSchedules());
                })
                .show();
    }

    private String fallback(String value) {
        return value == null || value.isEmpty() ? "Não informado" : value;
    }
}
