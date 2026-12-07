package br.com.fatecaracatuba.hangar.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.AircraftItem;

public final class AircraftListActivity extends SessionActivity {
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
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Aeronaves");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Consulte disponibilidade, status e horas do motor."
        );
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Cadastrar aeronave");
        addButton.setVisibility("ADMINISTRADOR".equals(SessionNavigation.profile(this))
                ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, AircraftFormActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listAircraft());
    }

    private void render(List<AircraftItem> items) {
        container.removeAllViews();
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        for (AircraftItem item : items) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            TextView text = card.findViewById(R.id.textItemContent);
            double percentage = item.engineLimit == 0 ? 0 : item.engineHours * 100 / item.engineLimit;
            text.setText(item.registration + " • " + item.model
                    + "\n" + item.manufacturer + " • " + item.year
                    + "\nStatus: " + AircraftStatusDialog.label(item.status)
                    + "\nMotor: " + format(item.engineHours) + " / " + format(item.engineLimit)
                    + " h (" + String.format(Locale.getDefault(), "%.1f", percentage) + "%)"
                    + "\n" + friendly(item.engineType) + " • " + item.fuelType);
            Button action = card.findViewById(R.id.buttonItemAction);
            action.setText("Ver ações");
            action.setOnClickListener(view -> showActions(item));
            container.addView(card);
        }
    }

    private void showActions(AircraftItem item) {
        String profile = SessionNavigation.profile(this);
        List<String> names = new java.util.ArrayList<>();
        List<Runnable> actions = new java.util.ArrayList<>();
        names.add("Ver histórico de status");
        actions.add(() -> AircraftHistoryDialog.show(this, item.registration,
                repository.listAircraftHistory(item.id)));
        names.add("Abrir manual");
        actions.add(() -> openAttachment(item.manual));
        if (item.photo != null) {
            names.add("Abrir foto");
            actions.add(() -> openAttachment(item.photo));
        }
        if ("ADMINISTRADOR".equals(profile) || "MECANICO".equals(profile)) {
            names.add("Alterar status");
            actions.add(() -> AircraftStatusDialog.show(this, repository, item,
                    () -> render(repository.listAircraft())));
        }
        if ("ADMINISTRADOR".equals(profile)) {
            names.add("Editar cadastro");
            actions.add(() -> startActivity(SessionNavigation.to(this, AircraftFormActivity.class)
                    .putExtra(AircraftFormActivity.EXTRA_AIRCRAFT_ID, item.id)));
        }
        new AlertDialog.Builder(this).setTitle(item.registration + " • " + item.model)
                .setItems(names.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .show();
    }

    private void openAttachment(String value) {
        if (br.com.fatecaracatuba.hangar.BuildConfig.DEBUG && openDemoAttachment(value)) return;
        Uri uri = Uri.parse(value);
        String scheme = uri.getScheme();
        if ("content".equals(scheme) || "https".equals(scheme) || "http".equals(scheme)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                return;
            } catch (android.content.ActivityNotFoundException | SecurityException ignored) {}
        }
        Toast.makeText(this, "Arquivo indisponível. Confirme o link ou selecione um arquivo no cadastro.",
                Toast.LENGTH_LONG).show();
    }

    private boolean openDemoAttachment(String value) {
        if ("content://hangar/manuais/pt-tcc.pdf".equals(value)) {
            new AlertDialog.Builder(this)
                    .setTitle("Manual de demonstração • PT-TCC")
                    .setMessage("Ficha de exemplo do Cessna 172S cadastrado no Hangar. "
                            + "Anexe o PDF oficial no cadastro para usar o manual da sua aeronave.")
                    .setPositiveButton("Fechar", null)
                    .show();
            return true;
        }
        if (!"content://hangar/fotos/pt-tcc.jpg".equals(value)) return false;
        try (java.io.InputStream file = getAssets().open("demo_aircraft.webp")) {
            android.graphics.Bitmap photo = android.graphics.BitmapFactory.decodeStream(file);
            if (photo == null) return false;
            android.widget.ImageView preview = new android.widget.ImageView(this);
            preview.setImageBitmap(photo);
            preview.setAdjustViewBounds(true);
            preview.setContentDescription("Imagem ilustrativa de uma aeronave dentro de um hangar");
            new AlertDialog.Builder(this)
                    .setTitle("Foto ilustrativa • PT-TCC")
                    .setView(preview)
                    .setPositiveButton("Fechar", null)
                    .show();
            return true;
        } catch (java.io.IOException ignored) {
            return false;
        }
    }

    private String format(double value) {
        return String.format(Locale.getDefault(), "%.1f", value);
    }

    private String friendly(String value) {
        return value.replace('_', ' ').toLowerCase(Locale.getDefault());
    }
}
