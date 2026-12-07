package br.com.fatecaracatuba.hangar.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.HangarRepository;
import br.com.fatecaracatuba.hangar.model.AircraftItem;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;

final class AircraftStatusDialog {
    private static final String[] STATES = {"ATIVA", "EM_MANUTENCAO", "INDISPONIVEL"};
    private static final String[] LABELS = {"Ativa", "Em manutenção", "Indisponível"};
    private static final String[] TYPES = {"PREVENTIVA", "CORRETIVA", "PREDITIVA"};

    static void show(Activity activity, HangarRepository repository, AircraftItem aircraft,
                     Runnable onSuccess) {
        LinearLayout form = new LinearLayout(activity);
        form.setPadding(24, 16, 24, 8);
        form.setOrientation(LinearLayout.VERTICAL);
        TextView current = new TextView(activity);
        current.setText("Status atual: " + label(aircraft.status));
        form.addView(current);
        Spinner state = field(activity, form, LABELS, "Novo status");
        EditText reason = new EditText(activity);
        reason.setHint("Motivo da alteração");
        form.addView(reason);
        Spinner type = field(activity, form, TYPES, "Tipo de manutenção");
        List<OptionItem> available = repository.listMechanics(null);
        Spinner mechanic = field(activity, form, available.toArray(new OptionItem[0]), "Mecânico");
        EditText date = new EditText(activity);
        date.setHint("Previsão de retorno: AAAA-MM-DD");
        date.setSingleLine(true);
        form.addView(date);
        TextView error = new TextView(activity);
        error.setTextColor(0xffb3261e);
        form.addView(error);
        state.setSelection(java.util.Arrays.asList(STATES).indexOf(aircraft.status));
        state.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                reason.setVisibility(position == 0 ? View.GONE : View.VISIBLE);
                type.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
                mechanic.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
                date.setVisibility(position == 2 ? View.VISIBLE : View.GONE);
                error.setText(position == 1 && available.isEmpty() ? "Cadastre um mecânico ativo." : "");
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Alterar status • " + aircraft.registration)
                .setView(scroll)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar status", null)
                .create();
        HangarActivity.showInputDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            OptionItem selected = (OptionItem) mechanic.getSelectedItem();
            OperationResult result = repository.changeAircraftStatus(aircraft.id,
                    SessionNavigation.userId(activity), aircraft.status,
                    STATES[state.getSelectedItemPosition()], reason.getText().toString(),
                    TYPES[type.getSelectedItemPosition()], selected == null ? null : selected.id,
                    date.getText().toString());
            if (result.isSuccess()) {
                dialog.dismiss();
                onSuccess.run();
            } else {
                error.setText(result.getMessage());
            }
        });
    }

    static String label(String status) {
        int index = java.util.Arrays.asList(STATES).indexOf(status);
        return index < 0 ? status : LABELS[index];
    }

    private static Spinner field(Activity activity, LinearLayout form, Object[] options, String description) {
        Spinner spinner = new Spinner(activity);
        spinner.setContentDescription(description);
        spinner.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, options));
        form.addView(spinner);
        return spinner;
    }
}
