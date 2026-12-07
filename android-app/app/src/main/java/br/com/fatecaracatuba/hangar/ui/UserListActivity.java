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

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.UserItem;

public final class UserListActivity extends SessionActivity {
    private UserRepository repository;
    private LinearLayout container;
    private TextView emptyText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        if (!"ADMINISTRADOR".equals(SessionNavigation.profile(this))) {
            finish();
            return;
        }
        setContentView(R.layout.activity_collection);
        repository = new UserRepository(DatabaseHelper.getInstance(this));
        container = findViewById(R.id.collectionContainer);
        emptyText = findViewById(R.id.textCollectionEmpty);
        ((TextView) findViewById(R.id.textCollectionTitle)).setText("Usuários");
        ((TextView) findViewById(R.id.textCollectionSubtitle)).setText(
                "Cadastre usuários e controle o acesso ao aplicativo."
        );
        Button addButton = findViewById(R.id.buttonCollectionAdd);
        addButton.setText("Cadastrar usuário");
        addButton.setOnClickListener(view -> startActivity(
                SessionNavigation.to(this, RegisterActivity.class)
        ));
        findViewById(R.id.buttonCollectionBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        render(repository.listUsers());
    }

    private void render(List<UserItem> users) {
        container.removeAllViews();
        emptyText.setVisibility(users.isEmpty() ? View.VISIBLE : View.GONE);
        long currentUser = SessionNavigation.userId(this);
        for (UserItem user : users) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_collection, container, false);
            ((TextView) card.findViewById(R.id.textItemContent)).setText(
                    user.name + "\n" + user.email + "\nPerfil: " + user.profile
                            + "\nSituação: " + (user.active ? "ATIVO" : "INATIVO")
            );
            Button action = card.findViewById(R.id.buttonItemAction);
            action.setText("Ver ações");
            action.setOnClickListener(view -> {
                String[] choices = user.id == currentUser ? new String[]{"Editar cadastro"}
                        : new String[]{"Editar cadastro", user.active ? "Desativar usuário" : "Reativar usuário"};
                new AlertDialog.Builder(this).setTitle(user.name).setItems(choices, (dialog, choice) -> {
                    if (choice == 0) {
                        startActivity(SessionNavigation.to(this, RegisterActivity.class)
                                .putExtra(RegisterActivity.EXTRA_EDIT_USER, user.id));
                    } else {
                        OperationResult result = repository.toggleUserActive(user.id, currentUser);
                        Toast.makeText(this, result.getMessage(), Toast.LENGTH_LONG).show();
                        if (result.isSuccess()) render(repository.listUsers());
                    }
                }).show();
            });
            container.addView(card);
        }
    }
}
