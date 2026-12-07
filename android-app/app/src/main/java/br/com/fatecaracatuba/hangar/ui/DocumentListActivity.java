package br.com.fatecaracatuba.hangar.ui;

import android.app.AlertDialog;
import android.widget.EditText;
import android.content.ActivityNotFoundException;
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

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.DocumentItem;
import br.com.fatecaracatuba.hangar.model.OperationResult;

public final class DocumentListActivity extends SessionActivity {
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
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Documentos");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Manuais, certificados e imagens vinculados às aeronaves."
        );
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Adicionar documento");
        addButton.setVisibility("ADMINISTRADOR".equals(SessionNavigation.profile(this))
                ? View.VISIBLE : View.GONE);
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, DocumentFormActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listDocuments());
    }

    private void render(List<DocumentItem> documents) {
        container.removeAllViews();
        emptyText.setVisibility(documents.isEmpty() ? View.VISIBLE : View.GONE);
        boolean administrator = "ADMINISTRADOR".equals(SessionNavigation.profile(this));
        for (DocumentItem document : documents) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    document.name + "\nAeronave: " + document.aircraft
                            + "\nTipo: " + document.mimeType
                            + "\nTamanho: " + (document.size / 1024) + " KB"
                            + "\nSituação: " + document.status
                            + (document.reason == null ? "" : "\nMotivo: " + document.reason)
            );
            Button action = card.findViewById(R.id.buttonItemAction);
            if (administrator && "PENDENTE".equals(document.status)) {
                action.setText("Analisar documento");
                action.setOnClickListener(view -> new AlertDialog.Builder(this)
                        .setTitle(document.name)
                        .setItems(new String[]{"Abrir", "Aprovar", "Rejeitar"}, (dialog, choice) -> {
                            if (choice == 0) open(document);
                            if (choice == 1) review(document, true, null);
                            if (choice == 2) reject(document);
                        }).show());
            } else {
                action.setText("Abrir documento");
                action.setOnClickListener(view -> open(document));
            }
            container.addView(card);
        }
    }

    private void reject(DocumentItem document) {
        EditText reason = new EditText(this);
        reason.setHint("Motivo da rejeição");
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Rejeitar documento")
                .setView(reason).setNegativeButton("Cancelar", null)
                .setPositiveButton("Confirmar rejeição", null).create();
        showInputDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (reason.getText().toString().trim().isEmpty()) {
                reason.setError("Informe o motivo.");
                return;
            }
            review(document, false, reason.getText().toString());
            dialog.dismiss();
        });
    }

    private void review(DocumentItem item, boolean valid, String reason) {
        OperationResult result = repository.validateDocument(SessionNavigation.userId(this), item.id, valid, reason);
        Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
        if (result.isSuccess()) render(repository.listDocuments());
    }

    private void open(DocumentItem document) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(document.uri));
            intent.setDataAndType(Uri.parse(document.uri), document.mimeType);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException exception) {
            Toast.makeText(this, "Não foi possível abrir o arquivo neste dispositivo.",
                    Toast.LENGTH_LONG).show();
        }
    }
}
