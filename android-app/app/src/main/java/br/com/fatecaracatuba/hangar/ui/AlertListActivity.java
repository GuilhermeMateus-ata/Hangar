package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.AlertItem;

public final class AlertListActivity extends SessionActivity {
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
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Alertas do motor");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Alertas automáticos gerados ao atingir 90%, 95% e 100% do limite."
        );
        findViewById(R.id.buttonCollectionAdd).setVisibility(View.GONE);
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        List<AlertItem> alerts = repository.listAlerts();
        container.removeAllViews();
        emptyText.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
        for (AlertItem alert : alerts) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    alert.level + " • " + alert.aircraft
                            + "\nPercentual: " + String.format(Locale.getDefault(), "%.1f%%", alert.percentage)
                            + "\nHoras restantes: "
                            + String.format(Locale.getDefault(), "%.1f", alert.hoursRemaining)
                            + "\nGerado em: " + alert.createdAt
            );
            card.findViewById(R.id.buttonItemAction).setVisibility(View.GONE);
            container.addView(card);
        }
    }
}
