package br.com.fatecaracatuba.hangar.ui;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;

public final class DocumentFormActivity extends SessionActivity {
    private static final int REQUEST_DOCUMENT = 41;
    private HangarRepository repository;
    private Spinner aircraftSpinner;
    private TextView fileText;
    private TextView errorText;
    private Uri selectedUri;
    private String selectedName;
    private String selectedMime;
    private long selectedSize;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        if (!"ADMINISTRADOR".equals(SessionNavigation.profile(this))) {
            finish();
            return;
        }
        setContentView(R.layout.activity_document_form);
        repository = new HangarRepository(DatabaseHelper.getInstance(this));
        aircraftSpinner = findViewById(R.id.spinnerDocumentAircraft);
        fileText = findViewById(R.id.textDocumentFile);
        errorText = findViewById(R.id.textDocumentError);
        if (savedInstanceState != null && savedInstanceState.getString("document_uri") != null) {
            selectedUri = Uri.parse(savedInstanceState.getString("document_uri"));
            selectedName = savedInstanceState.getString("document_name");
            selectedMime = savedInstanceState.getString("document_mime");
            selectedSize = savedInstanceState.getLong("document_size");
            displaySelection();
        }
        List<OptionItem> aircraft = repository.listAircraftOptions(false);
        aircraftSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, aircraft));
        findViewById(R.id.buttonDocumentSelect).setOnClickListener(view -> selectFile());
        findViewById(R.id.buttonDocumentSave).setOnClickListener(view -> save());
        findViewById(R.id.buttonDocumentCancel).setOnClickListener(view -> finish());
    }

    private void selectFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/pdf", "image/jpeg", "image/png"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_DOCUMENT);
        } catch (android.content.ActivityNotFoundException e) {
            errorText.setText("O seletor de arquivos não está disponível.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_DOCUMENT || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;
        selectedUri = data.getData();
        selectedName = "documento";
        selectedSize = -1;
        try (Cursor cursor = getContentResolver().query(
                selectedUri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null, null, null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                if (!cursor.isNull(0)) selectedName = cursor.getString(0);
                if (!cursor.isNull(1)) selectedSize = cursor.getLong(1);
            }
        } catch (SecurityException e) {
            selectionFailed();
            return;
        }
        try {
            selectedMime = getContentResolver().getType(selectedUri);
            if (selectedSize < 0) {
                try (android.content.res.AssetFileDescriptor file =
                             getContentResolver().openAssetFileDescriptor(selectedUri, "r")) {
                    if (file != null) selectedSize = file.getLength();
                }
            }
            if (selectedSize < 0) {
                selectionFailed();
                errorText.setText("Não foi possível verificar o tamanho do arquivo. Selecione uma cópia local.");
                return;
            }
            getContentResolver().takePersistableUriPermission(
                    selectedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            );
        } catch (java.io.IOException | SecurityException e) {
            selectionFailed();
            return;
        }
        displaySelection();
        errorText.setText("");
    }

    private void selectionFailed() {
        selectedUri = null;
        fileText.setText("Nenhum documento selecionado");
        errorText.setText("Não foi possível manter o acesso ao arquivo. Selecione outro.");
    }

    private void displaySelection() {
        fileText.setText(selectedName + " • " + Math.max(selectedSize / 1024, 0) + " KB");
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (selectedUri == null) return;
        state.putString("document_uri", selectedUri.toString());
        state.putString("document_name", selectedName);
        state.putString("document_mime", selectedMime);
        state.putLong("document_size", selectedSize);
    }

    private void save() {
        Object selected = aircraftSpinner.getSelectedItem();
        if (!(selected instanceof OptionItem) || selectedUri == null) {
            errorText.setText("Selecione uma aeronave e um arquivo.");
            return;
        }
        OperationResult result = repository.addDocument(
                ((OptionItem) selected).id, SessionNavigation.userId(this), selectedName,
                selectedUri.toString(), selectedMime, selectedSize
        );
        if (result.isSuccess()) {
            Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        } else {
            errorText.setText(result.getMessage());
        }
    }
}
