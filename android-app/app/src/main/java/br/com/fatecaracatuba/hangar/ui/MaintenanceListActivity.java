package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.MaintenanceItem;
import br.com.fatecaracatuba.hangar.model.OperationResult;

public final class MaintenanceListActivity extends SessionActivity {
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
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Manutenções");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Registre falhas e acompanhe o andamento dos serviços."
        );
        String profile = SessionNavigation.profile(this);
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Registrar manutenção");
        addButton.setVisibility("ADMINISTRADOR".equals(profile) || "MECANICO".equals(profile)
                ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, MaintenanceFormActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listMaintenance());
    }

    private void render(List<MaintenanceItem> items) {
        container.removeAllViews();
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        String profile = SessionNavigation.profile(this);
        boolean canManage = "ADMINISTRADOR".equals(profile) || "MECANICO".equals(profile);
        for (MaintenanceItem item : items) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    item.aircraft + "\nMecânico: " + item.mechanic
                            + "\nTipo: " + item.type + " • Data: " + item.date
                            + "\nFalha/motivo: " + item.issue
                            + "\nServiço: " + fallback(item.description)
                            + "\nSituação: " + item.status
            );
            Button action = card.findViewById(R.id.buttonItemAction);
            boolean open = "REGISTRADA".equals(item.status) || "EM_EXECUCAO".equals(item.status);
            action.setVisibility(canManage && open ? View.VISIBLE : View.GONE);
            action.setText("REGISTRADA".equals(item.status) ? "Iniciar serviço" : "Concluir serviço");
            action.setOnClickListener(view -> {
                OperationResult result = repository.advanceMaintenance(
                        item.id, SessionNavigation.userId(this)
                );
                Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
                if (result.isSuccess()) render(repository.listMaintenance());
            });
            container.addView(card);
        }
    }

    private String fallback(String value) {
        return value == null || value.isEmpty() ? "Não informado" : value;
    }
}
