package br.com.fatecaracatuba.hangar.data;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Spinner;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import br.com.fatecaracatuba.hangar.R;
import br.com.fatecaracatuba.hangar.model.LoginResult;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.RegistrationRequest;
import br.com.fatecaracatuba.hangar.ui.AircraftListActivity;
import br.com.fatecaracatuba.hangar.ui.DashboardActivity;
import br.com.fatecaracatuba.hangar.ui.FlightFormActivity;
import br.com.fatecaracatuba.hangar.ui.LoginActivity;
import br.com.fatecaracatuba.hangar.ui.MfaActivity;
import br.com.fatecaracatuba.hangar.ui.RegisterActivity;
import br.com.fatecaracatuba.hangar.ui.ScheduleListActivity;
import br.com.fatecaracatuba.hangar.ui.SettingsActivity;

public final class HangarSmokeTest extends Instrumentation {
    private static final String PASS = "1234";
    private static final String NEW_ACCOUNT_PASSWORD = "SomenteTeste2026";
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private boolean firstAccess;
    private boolean flows;

    @Override
    public void onCreate(Bundle args) {
        super.onCreate(args);
        firstAccess = args != null && "true".equals(args.getString("first_access"));
        flows = args != null && "true".equals(args.getString("flows"));
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            if (flows) {
                new HangarFlowTest(this).run();
                result.putString("stream", "\nHangar OK: auditoria das ações de navegação e gravação.\n");
            } else if (firstAccess) {
                exerciseFirstAccess();
                result.putString("stream", "\nHangar OK: instalação limpa, primeiro acesso, administrador master e login com MFA.\n");
            } else {
                exerciseDatabase();
                verifyVersion2Upgrade();
                exerciseAndroidScreens();
                exerciseAdministratorScreens();
                result.putString("stream", "\nHangar OK: migrações, aeronaves, manutenções, agenda, passageiros, voos, alertas, documentos, perfis, MFA, recuperação e sessões.\n");
            }
            finish(Activity.RESULT_OK, result);
        } catch (Throwable e) {
            result.putString("stream", android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void exerciseFirstAccess() {
        DatabaseHelper helper = DatabaseHelper.getInstance(getTargetContext());
        SQLiteDatabase db = helper.getWritableDatabase();
        check(count(db, "SELECT count(*) FROM usuario") == 0, "A instalação sem dados de demonstração está vazia");
        ActivityMonitor registerMonitor = addMonitor(RegisterActivity.class.getName(), null, false);
        ActivityMonitor mfaMonitor = addMonitor(MfaActivity.class.getName(), null, false);
        ActivityMonitor dashboardMonitor = addMonitor(DashboardActivity.class.getName(), null, false);
        Activity login = startActivitySync(new Intent(getTargetContext(), LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        runOnMainSync(() -> login.findViewById(R.id.buttonPrimeiroAcesso).performClick());
        Activity register = waitForMonitorWithTimeout(registerMonitor, 8000);
        check(register != null, "Tela de primeiro acesso disponível");
        String email = "primeiro@hangar.test";
        runOnMainSync(() -> {
            check(((Spinner) register.findViewById(R.id.spinnerCadastroPerfil)).getCount() == 1,
                    "Primeiro acesso permite cadastrar administrador");
            enterText(register, R.id.inputNome, "Administrador de Teste");
            enterText(register, R.id.inputEmail, email);
            enterText(register, R.id.inputTelefone, "+5518999990001");
            enterText(register, R.id.inputSenhaCadastro, NEW_ACCOUNT_PASSWORD);
            enterText(register, R.id.inputHangarNome, "Hangar de Teste");
            enterText(register, R.id.inputHangarLocalizacao, "Araçatuba");
            register.findViewById(R.id.buttonSalvarCadastro).performClick();
        });
        waitForIdleSync();
        check(count(db, "SELECT count(*) FROM administrador WHERE administrador_master = 1") == 1,
                "Primeiro usuário é administrador master");
        runOnMainSync(() -> {
            enterText(login, R.id.inputIdentificador, email);
            enterText(login, R.id.inputSenha, NEW_ACCOUNT_PASSWORD);
            login.findViewById(R.id.buttonEntrar).performClick();
        });
        Activity mfa = waitForMonitorWithTimeout(mfaMonitor, 8000);
        check(mfa != null, "Primeiro administrador passa por MFA");
        confirmMfa(mfa);
        check(waitForMonitorWithTimeout(dashboardMonitor, 8000) != null, "Primeiro administrador chega ao painel");
    }

    private void enterText(Activity activity, int field, String value) {
        ((EditText) activity.findViewById(field)).setText(value);
    }

    private void exerciseDatabase() throws Exception {
        Context context = getTargetContext();
        String name = "hangar_test_" + UUID.randomUUID() + ".db";
        try {
            try (SQLiteDatabase version1 = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)) {
                asset(context, version1, "001_initial_schema.sql");
                asset(context, version1, "demo.sql");
                version1.setVersion(1);
            }
            try (DatabaseHelper helper = new DatabaseHelper(context, name)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                check(db.getVersion() == 3 && count(db, "SELECT count(*) FROM usuario") == 3,
                        "Migração preserva usuários existentes");
                HangarRepository hangar = new HangarRepository(helper);
                UserRepository users = new UserRepository(helper);
                long admin = users.authenticate("ADMINISTRADOR", "admin", PASS.toCharArray()).getUserId();
                long pilot = users.authenticate("PILOTO", "piloto", PASS.toCharArray()).getUserId();
                long mechanic = users.authenticate("MECANICO", "mecanico", PASS.toCharArray()).getUserId();
                check(admin > 0 && pilot > 0 && mechanic > 0, "Autenticação por perfil");
                long aircraft = hangar.listAircraft().get(0).id;
                ok(hangar.saveAircraft(admin, aircraft, "PT-TCC", "Cessna Teste", "Cessna",
                        "https://example.test/manual.pdf", null, "2018", "PISTAO", "AVGAS", "900", "1000"));
                check(hangar.listAircraft().get(0).engineHours == 890.0, "Edição não altera horas contabilizadas");
                refused(hangar.changeAircraftStatus(aircraft, pilot, "ATIVA", "INDISPONIVEL", "Inspeção", null, null, "2027-01-01"));
                refused(hangar.changeAircraftStatus(aircraft, admin, "ATIVA", "INDISPONIVEL", "", null, null, "2027-01-01"));
                ok(hangar.changeAircraftStatus(aircraft, admin, "ATIVA", "INDISPONIVEL", "Inspeção", null, null, "2027-01-01"));
                refused(hangar.changeAircraftStatus(aircraft, admin, "ATIVA", "EM_MANUTENCAO", "Falha", "CORRETIVA", mechanic, null));
                String date = java.time.LocalDate.now().toString();
                ok(hangar.createMaintenance(aircraft, mechanic, mechanic, "CORRETIVA", date, "Teste A", ""));
                ok(hangar.createMaintenance(aircraft, mechanic, admin, "PREVENTIVA", date, "Teste B", ""));
                refused(hangar.changeAircraftStatus(aircraft, admin, "EM_MANUTENCAO", "ATIVA", "", null, null, null));
                long first = count(db, "SELECT min(id) FROM manutencao");
                long second = count(db, "SELECT max(id) FROM manutencao");
                ok(hangar.advanceMaintenance(first, mechanic));
                ok(hangar.advanceMaintenance(first, mechanic));
                check("EM_MANUTENCAO".equals(hangar.listAircraft().get(0).status), "Permanece em manutenção");
                ok(hangar.advanceMaintenance(second, admin));
                ok(hangar.advanceMaintenance(second, admin));
                check("ATIVA".equals(hangar.listAircraft().get(0).status), "Última manutenção libera aeronave");
                check(hangar.listAircraftHistory(aircraft).size() == 3, "Histórico somente de mudanças efetivas");
                refused(hangar.createSchedule(admin, aircraft, pilot, "2027-02-30 10:00", "2027-03-01 12:00", "", "", "", ""));
                refused(hangar.createSchedule(admin, aircraft, pilot, "2027-05-01 10:00", "2027-05-01 12:00", "", "", "", "Ana Teste\nX"));
                check(count(db, "SELECT count(*) FROM agendamento") == 1, "Falha de passageiro reverte agendamento");
                ok(hangar.createSchedule(pilot, aircraft, pilot, "2027-05-01 10:00", "2027-05-01 12:00", "", "", "", "Ana Teste\nJoão Teste"));
                check(hangar.listSchedules().get(0).passengerCount == 2, "Dois passageiros persistidos");
                refused(hangar.createSchedule(admin, aircraft, pilot, "2027-05-01 11:00", "2027-05-01 13:00", "", "", "", ""));
                ok(hangar.createFlight(pilot, aircraft, pilot, "2026-02-01 10:00", "2026-02-01 11:00", "11"));
                check(hangar.listAircraft().get(0).engineHours == 901.0 && !hangar.listAlerts().isEmpty(), "Voo gera alerta");
                refused(hangar.createFlight(pilot, aircraft, pilot, "2026-02-01 10:30", "2026-02-01 11:30", "11"));
                ok(hangar.saveAircraft(admin, -1, "PT-TST", "Cessna B", "Cessna",
                        "https://example.test/manual.pdf", null, "2018", "PISTAO", "AVGAS", "0", "1000"));
                long anotherAircraft = count(db, "SELECT id FROM aeronave WHERE matricula = 'PT-TST'");
                OperationResult conflict = hangar.createSchedule(admin, anotherAircraft, pilot,
                        "2027-05-01 11:30", "2027-05-01 13:00", "", "", "", "");
                refused(conflict);
                check(conflict.getMessage().contains("piloto"), "Mesmo piloto não pode reservar duas aeronaves");
                ok(hangar.createSchedule(admin, anotherAircraft, pilot,
                        "2027-05-01 12:00", "2027-05-01 13:00", "", "", "", ""));
                long linked = count(db, "SELECT min(id) FROM agendamento");
                refused(hangar.completeSchedule(mechanic, linked, "2026-02-02 10:00", "2026-02-02 11:00", "1"));
                refused(hangar.completeSchedule(pilot, linked, "2026-10-01 10:00", "2026-10-01 11:00", "0"));
                check(count(db, "SELECT count(*) FROM agendamento WHERE status = 'CONCLUIDO'") == 0,
                        "Horas inválidas não encerram a reserva");
                ok(hangar.completeSchedule(pilot, linked, "2026-10-01 10:00", "2026-10-01 11:00", "1"));
                refused(hangar.completeSchedule(pilot, linked, "2026-10-01 10:00", "2026-10-01 11:00", "1"));
                refused(hangar.cancelSchedule(linked, admin, "ADMINISTRADOR"));
                check(count(db, "SELECT count(*) FROM registro_voo WHERE agendamento_id IS NOT NULL") == 1,
                        "Reserva tem um único voo associado");
                check(count(db, "SELECT horas_motor FROM aeronave WHERE matricula = 'PT-TCC'") == 902,
                        "Voo associado soma as horas uma única vez");
                ok(hangar.addDocument(aircraft, admin, "teste.pdf", "content://teste/doc", "application/pdf", 1024));
                long document = hangar.listDocuments().get(0).id;
                refused(hangar.validateDocument(pilot, document, false, "Sem permissão"));
                refused(hangar.validateDocument(admin, document, false, " "));
                ok(hangar.validateDocument(admin, document, false, "Arquivo ilegível"));
                check("Arquivo ilegível".equals(hangar.listDocuments().get(0).reason), "Motivo gravado");
                RegistrationRequest deputy = new RegistrationRequest();
                deputy.profile = "ADMINISTRADOR";
                deputy.name = "Segundo administrador";
                deputy.email = "segundo@hangar.test";
                deputy.password = "SomenteTeste01";
                deputy.phone = "+5518999990009";
                deputy.hangarName = "Hangar Central SP";
                deputy.hangarLocation = "Aeroclube de Aracatuba - SP";
                refused(users.register(deputy, -1, true));
                ok(users.register(deputy, admin, false));
                long deputyId = users.authenticate("ADMINISTRADOR", deputy.email, deputy.password.toCharArray()).getUserId();
                deputy.email = "terceiro@hangar.test";
                deputy.phone = "+5518999990010";
                refused(users.register(deputy, deputyId, false));
                RegistrationRequest edit = users.loadUserForEdit(admin, pilot);
                edit.name = "Piloto atualizado";
                edit.qualifications = "MNTE, IFR";
                ok(users.editUser(admin, pilot, edit));
                edit.cpf = "222.222.222-22";
                edit.name = "Alteração inválida";
                refused(users.editUser(admin, pilot, edit));
                check("Piloto atualizado".equals(users.loadUserForEdit(admin, pilot).name),
                        "CPF cruzado rejeitado e edição revertida");
                exerciseAuthentication(db, users, admin, pilot, mechanic);
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private void exerciseAuthentication(SQLiteDatabase db, UserRepository users, long admin, long pilot, long mechanic) {
        LoginResult original = users.authenticate("PILOTO", "piloto", PASS.toCharArray());
        check(original.isSuccess() && users.isSessionCurrent(pilot, original.getTokenVersion()), "Sessão válida");
        for (int attempt = 0; attempt < 3; attempt++) {
            check(!users.authenticate("PILOTO", "piloto", "senha errada".toCharArray()).isSuccess(),
                    "Recusa da senha incorreta");
        }
        check(!users.authenticate("PILOTO", "piloto", PASS.toCharArray()).isSuccess(),
                "Conta bloqueada mesmo com a senha correta");
        String identifier = "piloto";
        String code = extractCode(users.requestPasswordRecovery(identifier));
        refused(users.resetPassword(identifier, "invalido", "NovaSenha123"));
        ok(users.resetPassword(identifier, code, "NovaSenha123"));
        refused(users.resetPassword(identifier, code, "NovaSenha123"));
        check(!users.isSessionCurrent(pilot, original.getTokenVersion()), "Recuperação invalida sessão anterior");
        LoginResult recovered = users.authenticate("PILOTO", identifier, "NovaSenha123".toCharArray());
        check(recovered.isSuccess(), "Nova senha desbloqueia a conta");
        ok(users.toggleUserActive(pilot, admin));
        refused(users.requestPasswordRecovery(identifier));
        ok(users.toggleUserActive(pilot, admin));
        check(!users.isSessionCurrent(pilot, recovered.getTokenVersion()), "Reativação não recupera a sessão anterior");
        refused(users.toggleUserActive(-90, admin));

        extractCode(users.createMfaChallenge(mechanic));
        String latest = extractCode(users.createMfaChallenge(mechanic));
        check(count(db, "SELECT count(*) FROM desafio_mfa WHERE utilizado_em IS NULL") == 1,
                "Gerar código MFA invalida os anteriores");
        ok(users.verifyMfa(mechanic, latest));
        refused(users.verifyMfa(mechanic, latest));
    }

    private void verifyVersion2Upgrade() throws Exception {
        Context context = getTargetContext();
        String name = "hangar_v2_" + UUID.randomUUID() + ".db";
        try {
            try (SQLiteDatabase version2 = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)) {
                asset(context, version2, "001_initial_schema.sql");
                asset(context, version2, "002_preservar_manutencao_aberta.sql");
                asset(context, version2, "demo.sql");
                version2.setVersion(2);
            }
            try (DatabaseHelper helper = new DatabaseHelper(context, name)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                check(db.getVersion() == 3 && count(db, "SELECT count(*) FROM agendamento") == 1
                                && count(db, "SELECT horas_motor FROM aeronave WHERE matricula = 'PT-TCC'") == 890,
                        "Atualização da versão anterior mantém a reserva e as horas do motor");
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private static String extractCode(OperationResult result) {
        ok(result);
        String message = result.getMessage();
        String code = message.substring(message.lastIndexOf(' ') + 1);
        check(code.matches("\\d{6}"), "Código temporário de seis dígitos");
        return code;
    }

    private void exerciseAndroidScreens() {
        ActivityMonitor dashboard = addMonitor(DashboardActivity.class.getName(), null, false);
        ActivityMonitor aircraft = addMonitor(AircraftListActivity.class.getName(), null, false);
        Activity login = startActivitySync(new Intent(getTargetContext(), LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        runOnMainSync(() -> {
            Spinner profile = login.findViewById(R.id.spinnerPerfil);
            for (int i = 0; i < profile.getCount(); i++) {
                if ("PILOTO".equals(profile.getItemAtPosition(i))) profile.setSelection(i);
            }
            ((EditText) login.findViewById(R.id.inputIdentificador)).setText("piloto");
            ((EditText) login.findViewById(R.id.inputSenha)).setText(PASS);
            login.findViewById(R.id.buttonEntrar).performClick();
        });
        Activity panel = waitForMonitorWithTimeout(dashboard, 8000);
        check(panel != null, "Tela de login abre painel do piloto");
        runOnMainSync(() -> panel.findViewById(R.id.buttonAeronaves).performClick());
        Activity list = waitForMonitorWithTimeout(aircraft, 8000);
        check(list != null, "Painel abre lista de aeronaves");
        runOnMainSync(() -> {
            check(list.findViewById(R.id.collectionContainer) != null, "Lista carregada");
            list.finish();
            panel.finish();
            login.finish();
        });
    }

    private void exerciseAdministratorScreens() throws Exception {
        ActivityMonitor mfaMonitor = addMonitor(MfaActivity.class.getName(), null, false);
        ActivityMonitor dashboard = addMonitor(DashboardActivity.class.getName(), null, false);
        Activity login = startActivitySync(new Intent(getTargetContext(), LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        runOnMainSync(() -> {
            ((Spinner) login.findViewById(R.id.spinnerPerfil)).setSelection(0);
            ((EditText) login.findViewById(R.id.inputIdentificador)).setText("admin");
            ((EditText) login.findViewById(R.id.inputSenha)).setText(PASS);
            login.findViewById(R.id.buttonEntrar).performClick();
        });
        Activity mfa = waitForMonitorWithTimeout(mfaMonitor, 8000);
        check(mfa != null, "Administrador deve confirmar o segundo fator");
        confirmMfa(mfa);
        Activity panel = waitForMonitorWithTimeout(dashboard, 8000);
        check(panel != null, "MFA encaminha ao painel");
        visit(panel, R.id.buttonAeronaves, "AircraftListActivity", R.id.buttonItemAction);
        visit(panel, R.id.buttonAgendamentos, "ScheduleListActivity", R.id.buttonCollectionAdd);
        visit(panel, R.id.buttonManutencoes, "MaintenanceListActivity", R.id.buttonCollectionAdd);
        visit(panel, R.id.buttonVoos, "FlightListActivity", R.id.buttonCollectionAdd);
        visit(panel, R.id.buttonAlertas, "AlertListActivity", R.id.collectionContainer);
        visit(panel, R.id.buttonDocumentos, "DocumentListActivity", R.id.buttonCollectionAdd);
        visit(panel, R.id.buttonCadastrarUsuario, "UserListActivity", R.id.buttonItemAction);
        visit(panel, R.id.buttonPreferencias, "SettingsActivity", R.id.buttonSettingsSave);
        completeReservationFromAgenda(panel);
        verifySessionRedirect(panel);
    }

    private void confirmMfa(Activity mfa) {
        runOnMainSync(() -> {
            String status = ((TextView) mfa.findViewById(R.id.textMfaStatus)).getText().toString();
            String code = status.substring(status.lastIndexOf(' ') + 1);
            check(code.matches("\\d{6}"), "Código de demonstração válido");
            ((EditText) mfa.findViewById(R.id.inputMfaCode)).setText(code);
            mfa.findViewById(R.id.buttonMfaConfirm).performClick();
        });
    }

    private void completeReservationFromAgenda(Activity panel) throws Exception {
        try (DatabaseHelper helper = new DatabaseHelper(getTargetContext())) {
            SQLiteDatabase db = helper.getWritableDatabase();
            HangarRepository hangar = new HangarRepository(helper);
            long admin = count(db, "SELECT usuario_id FROM administrador ORDER BY usuario_id LIMIT 1");
            long pilot = count(db, "SELECT usuario_id FROM piloto ORDER BY usuario_id LIMIT 1");
            long aircraft = hangar.listAircraft().get(0).id;
            LocalDateTime start = LocalDateTime.now().minusHours(4);
            while (count(db, "SELECT count(*) FROM agendamento WHERE datetime(data_hora_fim) > datetime('"
                    + start.format(MINUTE) + "') AND datetime(data_hora_inicio) < datetime('"
                    + start.plusMinutes(2).format(MINUTE) + "')") > 0) {
                start = start.plusMinutes(3);
            }
            String purpose = "Teste pela interface " + UUID.randomUUID();
            ok(hangar.createSchedule(admin, aircraft, pilot, start.format(MINUTE), start.plusMinutes(2).format(MINUTE),
                    purpose, "SBAU", "SBAU", ""));
            long reservation = count(db, "SELECT max(id) FROM agendamento");

            ActivityMonitor agendaMonitor = addMonitor(ScheduleListActivity.class.getName(), null, false);
            ActivityMonitor flightMonitor = addMonitor(FlightFormActivity.class.getName(), null, false);
            runOnMainSync(() -> panel.findViewById(R.id.buttonAgendamentos).performClick());
            Activity agenda = waitForMonitorWithTimeout(agendaMonitor, 8000);
            check(agenda != null, "Abre a agenda");
            UiAutomation automation = getUiAutomation();
            runOnMainSync(() -> {
                ViewGroup cards = agenda.findViewById(R.id.collectionContainer);
                for (int i = 0; i < cards.getChildCount(); i++) {
                    TextView text = cards.getChildAt(i).findViewById(R.id.textItemContent);
                    if (text.getText().toString().contains(purpose)) {
                        cards.getChildAt(i).findViewById(R.id.buttonItemAction).performClick();
                        return;
                    }
                }
                throw new AssertionError("A reserva entrou na lista");
            });
            automation.waitForIdle(350, 8000);
            AccessibilityNodeInfo root = automation.getRootInActiveWindow();
            check(root != null, "Menu de ações da agenda acessível");
            var actions = root.findAccessibilityNodeInfosByText("Registrar voo e concluir");
            check(!actions.isEmpty(), "Agenda tem ação para registrar o voo");
            AccessibilityNodeInfo row = actions.get(0);
            if (!row.isClickable()) row = row.getParent();
            check(row != null && row.performAction(AccessibilityNodeInfo.ACTION_CLICK), "Abre formulário vinculado");
            Activity form = waitForMonitorWithTimeout(flightMonitor, 8000);
            check(form != null, "Formulário de voo aberto");
            runOnMainSync(() -> {
                check(form.findViewById(R.id.textFlightSchedule).isShown(), "Voo mostra aeronave e piloto da reserva");
                form.findViewById(R.id.buttonFlightSave).performClick();
                check(((TextView) form.findViewById(R.id.textFlightError)).length() > 0, "Formulário recusa horas vazias");
                ((EditText) form.findViewById(R.id.inputFlightHours)).setText("0,1");
                form.findViewById(R.id.buttonFlightSave).performClick();
            });
            check(count(db, "SELECT count(*) FROM registro_voo WHERE agendamento_id = " + reservation) == 1,
                    "Interface gravou voo associado");
            check(count(db, "SELECT count(*) FROM agendamento WHERE status = 'CONCLUIDO' AND id = " + reservation) == 1,
                    "Interface encerrou a reserva");
            runOnMainSync(agenda::finish);
            waitForIdleSync();
        }
    }

    private void verifySessionRedirect(Activity panel) {
        ActivityMonitor settingsMonitor = addMonitor(SettingsActivity.class.getName(), null, false);
        runOnMainSync(() -> panel.findViewById(R.id.buttonPreferencias).performClick());
        Activity settings = waitForMonitorWithTimeout(settingsMonitor, 8000);
        check(settings != null, "Abre preferências antes de invalidar a sessão");
        try (DatabaseHelper helper = new DatabaseHelper(getTargetContext())) {
            UserRepository users = new UserRepository(helper);
            String identifier = "admin";
            ok(users.resetPassword(identifier, extractCode(users.requestPasswordRecovery(identifier)), NEW_ACCOUNT_PASSWORD));
        }
        ActivityMonitor loginMonitor = addMonitor(LoginActivity.class.getName(), null, false);
        runOnMainSync(settings::finish);
        Activity login = waitForMonitorWithTimeout(loginMonitor, 8000);
        check(login != null, "Senha redefinida retorna ao login ao retomar a tela");
    }

    private void visit(Activity panel, int buttonId, String activity, int expectedView) {
        ActivityMonitor monitor = addMonitor("br.com.fatecaracatuba.hangar.ui." + activity, null, false);
        runOnMainSync(() -> panel.findViewById(buttonId).performClick());
        Activity screen = waitForMonitorWithTimeout(monitor, 8000);
        check(screen != null, "Painel deve abrir " + activity);
        waitForIdleSync();
        runOnMainSync(() -> {
            check(screen.findViewById(expectedView) != null, "Tela incompleta: " + activity);
            screen.finish();
        });
        waitForIdleSync();
    }

    private static void asset(Context context, SQLiteDatabase db, String name) throws Exception {
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(name), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) content.append(line).append('\n');
        }
        for (String sql : DatabaseHelper.splitSqlStatements(content.toString())) {
            if (!sql.startsWith("PRAGMA") && !sql.startsWith("BEGIN") && !sql.equals("COMMIT")) db.execSQL(sql);
        }
    }

    private static long count(SQLiteDatabase db, String sql) {
        return DatabaseUtils.longForQuery(db, sql, null);
    }

    private static void ok(OperationResult result) { check(result.isSuccess(), result.getMessage()); }
    private static void refused(OperationResult result) { check(!result.isSuccess(), "Operação devia ser rejeitada."); }
    private static void check(boolean value, String description) { if (!value) throw new AssertionError(description); }
}
