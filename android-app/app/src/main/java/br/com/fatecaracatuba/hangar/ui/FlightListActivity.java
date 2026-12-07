package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.FlightItem;

public final class FlightListActivity extends SessionActivity {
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
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Registro de voos");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Registre voos concluídos para atualizar as horas do motor."
        );
        String profile = SessionNavigation.profile(this);
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Registrar voo concluído");
        addButton.setVisibility("ADMINISTRADOR".equals(profile) || "PILOTO".equals(profile)
                ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, FlightFormActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listFlights());
    }

    private void render(List<FlightItem> flights) {
        container.removeAllViews();
        emptyText.setVisibility(flights.isEmpty() ? View.VISIBLE : View.GONE);
        for (FlightItem flight : flights) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    flight.aircraft + "\nPiloto: " + flight.pilot
                            + "\nInício: " + flight.start + "\nTérmino: " + flight.end
                            + "\nHoras adicionadas: "
                            + String.format(Locale.getDefault(), "%.1f", flight.engineHours)
                            + "\nStatus: " + flight.status
            );
            card.findViewById(R.id.buttonItemAction).setVisibility(View.GONE);
            container.addView(card);
        }
    }
}
