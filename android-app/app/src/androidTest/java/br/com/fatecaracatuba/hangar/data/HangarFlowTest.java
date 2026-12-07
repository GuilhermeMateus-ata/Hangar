package br.com.fatecaracatuba.hangar.data;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import br.com.fatecaracatuba.hangar.R;

final class HangarFlowTest {
    private static final String PASSWORD = "SomenteTeste2026";
    private static final String DEMO_PASSWORD = "1234";
    private static final String TEST_PILOT = "piloto@qa.hangar.test";
    private static final String TEST_MECHANIC = "mecanico@qa.hangar.test";
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final Instrumentation test;
    private final UiAutomation automation;
    private final Context context;
    private final SQLiteDatabase db;

    HangarFlowTest(Instrumentation test) {
        this.test = test;
        context = test.getTargetContext();
        automation = test.getUiAutomation();
        db = DatabaseHelper.getInstance(context).getWritableDatabase();
    }

    void run() throws Exception {
        Activity login = test.startActivitySync(new Intent(Intent.ACTION_MAIN)
                .setClassName(context.getPackageName(), activityClass("LoginActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        verifyTopSpacing(login);
        verifyKeyboard(login, R.id.inputSenha);
        fill(login, R.id.inputIdentificador, "admin", R.id.inputSenha, DEMO_PASSWORD);
        close(open(login, R.id.buttonEntrar, "MfaActivity"), R.id.buttonMfaCancel);
        Activity panel = login(login, 0, "admin", DEMO_PASSWORD);
        verifyTopSpacing(panel);
        aircraft(panel);
        users(panel);
        schedules(panel);
        flights(panel);
        preferences(panel);
        documents(panel);
        login = open(panel, R.id.buttonSair, "LoginActivity");
        Activity mechanic = login(login, 2, TEST_MECHANIC, PASSWORD);
        permissions(mechanic, false);
        maintenance(mechanic);
        login = open(mechanic, R.id.buttonSair, "LoginActivity");
        recover(login);
        Activity pilot = login(login, 1, TEST_PILOT, "SenhaDeTeste01");
        permissions(pilot, true);
        open(pilot, R.id.buttonSair, "LoginActivity");
    }

    private void aircraft(Activity panel) throws Exception {
        Activity list = open(panel, R.id.buttonAeronaves, "AircraftListActivity");
        dialog(list, "PT-TCC", "Abrir manual", "Manual de demonstração • PT-TCC");
        dialog(list, "PT-TCC", "Abrir foto", "Foto ilustrativa • PT-TCC");
        dialog(list, "PT-TCC", "Ver histórico de status", "Histórico • PT-TCC");
        cardAction(list, "PT-TCC");
        choose("Alterar status");
        check(node("Alterar status • PT-TCC", 6000) != null, "Diálogo de status");
        choose("Cancelar");
        cardAction(list, "PT-TCC");
        choose("Alterar status");
        choose("Novo status");
        choose("Indisponível");
        setDialogText("Motivo da alteração", "Inspeção de teste");
        setDialogText("Previsão de retorno: AAAA-MM-DD", LocalDate.now().plusDays(3).toString());
        choose("Salvar status");
        check(count("SELECT count(*) FROM aeronave WHERE matricula='PT-TCC' AND status='INDISPONIVEL'") == 1,
                "Salvar status deixa aeronave indisponível");
        cardAction(list, "PT-TCC");
        choose("Alterar status");
        choose("Novo status");
        choose("Ativa");
        choose("Salvar status");
        check(count("SELECT count(*) FROM aeronave WHERE matricula='PT-TCC' AND status='ATIVA'") == 1,
                "Salvar status reativa aeronave");
        cardAction(list, "PT-TCC");
        choose("Ver histórico de status");
        check(node("Indisponível → Ativa", 6000) != null, "Histórico mostra a mudança mais recente");
        check(node("Ativa → Indisponível", 4000) != null, "Histórico mostra a mudança anterior");
        check(node("Motivo: Inspeção de teste", 4000) != null, "Motivo separado no histórico");
        String expected = LocalDate.now().plusDays(3).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        check(node("Retorno previsto: " + expected, 4000) != null, "Previsão exibida como data local");
        choose("Fechar");

        cancelForm(list, "AircraftFormActivity", R.id.buttonAircraftCancel);
        Activity form = open(list, R.id.buttonCollectionAdd, "AircraftFormActivity");
        invalid(form, R.id.buttonAircraftSave, R.id.textAircraftError);
        checkPicker(form, R.id.pickManual, "application/pdf");
        checkPicker(form, R.id.pickPhoto, "image/*");
        fill(form, R.id.inputAircraftRegistration, "PT-QAF", R.id.inputAircraftModel, "Modelo QA",
                R.id.inputAircraftManufacturer, "Fabricante QA", R.id.inputAircraftYear, "2018",
                R.id.inputAircraftManual, "https://example.test/manual.pdf",
                R.id.inputAircraftHours, "890", R.id.inputAircraftLimit, "1000");
        close(form, R.id.buttonAircraftSave);
        check(count("SELECT count(*) FROM aeronave WHERE matricula='PT-QAF'") == 1, "Gravação de aeronave");
        cardAction(list, "PT-QAF");
        Activity edit = open("AircraftFormActivity", () -> choose("Editar cadastro"));
        check(text(edit, R.id.inputAircraftRegistration).equals("PT-QAF"), "Seleção da aeronave para edição");
        fill(edit, R.id.inputAircraftModel, "Modelo QA editado");
        close(edit, R.id.buttonAircraftSave);
        check(count("SELECT count(*) FROM aeronave WHERE modelo='Modelo QA editado'") == 1, "Edição de aeronave");
        close(list, R.id.buttonCollectionBack);
        stage("Aeronaves, edição, histórico, manual, foto e diálogo de status");
    }

    private void users(Activity panel) {
        Activity list = open(panel, R.id.buttonCadastrarUsuario, "UserListActivity");
        cancelForm(list, "RegisterActivity", R.id.buttonCancelarCadastro);
        Activity form = open(list, R.id.buttonCollectionAdd, "RegisterActivity");
        invalid(form, R.id.buttonSalvarCadastro, R.id.textCadastroErro);
        select(form, R.id.spinnerCadastroPerfil, "PILOTO");
        fill(form, R.id.inputNome, "Piloto de Teste", R.id.inputEmail, TEST_PILOT, R.id.inputTelefone, "+5518979900011",
                R.id.inputSenhaCadastro, PASSWORD, R.id.inputPilotoCpf, "555.555.555-55",
                R.id.inputPilotoNascimento, "1990-01-01", R.id.inputPilotoLicenca, "LICENCA-QA-01",
                R.id.inputPilotoCategoria, "CPL", R.id.inputPilotoValidade, LocalDate.now().plusYears(2).toString(),
                R.id.inputPilotoHoras, "500", R.id.inputPilotoHabilitacoes, "MNTE");
        close(form, R.id.buttonSalvarCadastro);
        cardAction(list, TEST_PILOT);
        Activity edit = open("RegisterActivity", () -> choose("Editar cadastro"));
        fill(edit, R.id.inputNome, "Piloto de Teste Editado");
        close(edit, R.id.buttonSalvarCadastro);
        check(count("SELECT count(*) FROM usuario WHERE nome_completo='Piloto de Teste Editado'") == 1, "Edição de piloto");
        cardAction(list, TEST_PILOT);
        choose("Desativar usuário");
        check(count("SELECT ativo FROM usuario WHERE email='" + TEST_PILOT + "'") == 0, "Desativar usuário");
        cardAction(list, TEST_PILOT);
        choose("Reativar usuário");
        check(count("SELECT ativo FROM usuario WHERE email='" + TEST_PILOT + "'") == 1, "Reativar usuário");
        Activity mechanic = open(list, R.id.buttonCollectionAdd, "RegisterActivity");
        select(mechanic, R.id.spinnerCadastroPerfil, "MECANICO");
        fill(mechanic, R.id.inputNome, "Mecânico de Teste", R.id.inputEmail, TEST_MECHANIC,
                R.id.inputTelefone, "+5518979900012", R.id.inputSenhaCadastro, PASSWORD,
                R.id.inputMecanicoCpf, "556.556.556-56", R.id.inputMecanicoCrea, "CREA-QA-02",
                R.id.inputMecanicoCertificado, "https://example.test/certificado.pdf",
                R.id.inputMecanicoExperiencia, "3", R.id.inputMecanicoEspecializacoes, "PISTAO");
        close(mechanic, R.id.buttonSalvarCadastro);
        check(count("SELECT count(*) FROM usuario WHERE email='" + TEST_MECHANIC + "' AND perfil='MECANICO'") == 1,
                "Cadastro de mecânico");
        Activity deputy = open(list, R.id.buttonCollectionAdd, "RegisterActivity");
        select(deputy, R.id.spinnerCadastroPerfil, "ADMINISTRADOR");
        fill(deputy, R.id.inputNome, "Administrador de Teste", R.id.inputEmail, "admin@qa.hangar.test",
                R.id.inputTelefone, "+5518979900013", R.id.inputSenhaCadastro, PASSWORD,
                R.id.inputHangarNome, "Hangar QA", R.id.inputHangarLocalizacao, "Araçatuba");
        close(deputy, R.id.buttonSalvarCadastro);
        check(count("SELECT count(*) FROM usuario WHERE email='admin@qa.hangar.test' AND perfil='ADMINISTRADOR'") == 1,
                "Cadastro de outro administrador pelo master");
        close(list, R.id.buttonCollectionBack);
        stage("Cadastro dos três perfis, edição e controle da situação da conta");
    }

    private void schedules(Activity panel) {
        Activity list = open(panel, R.id.buttonAgendamentos, "ScheduleListActivity");
        cancelForm(list, "ScheduleFormActivity", R.id.buttonScheduleCancel);
        Activity form = open(list, R.id.buttonCollectionAdd, "ScheduleFormActivity");
        select(form, R.id.spinnerScheduleAircraft, "PT-QAF");
        select(form, R.id.spinnerSchedulePilot, "Piloto de Teste Editado");
        invalid(form, R.id.buttonScheduleSave, R.id.textScheduleError);
        verifyKeyboard(form, R.id.inputSchedulePassengers);
        LocalDateTime start = LocalDateTime.now().plusDays(2);
        fill(form, R.id.inputScheduleStart, start.format(MINUTE), R.id.inputScheduleEnd, start.plusHours(1).format(MINUTE),
                R.id.inputSchedulePurpose, "Reserva QA", R.id.inputScheduleOrigin, "SBAU",
                R.id.inputScheduleDestination, "SBAU", R.id.inputSchedulePassengers, "Passageiro Teste");
        close(form, R.id.buttonScheduleSave);
        check(count("SELECT count(*) FROM agendamento_passageiro WHERE nome_completo='Passageiro Teste'") == 1,
                "Reserva com passageiro");
        cardAction(list, "Reserva QA");
        choose("Cancelar agendamento");
        choose("Voltar");
        check(count("SELECT count(*) FROM agendamento WHERE finalidade='Reserva QA' AND status='ATIVO'") == 1,
                "Voltar mantém a reserva");
        cardAction(list, "Reserva QA");
        choose("Cancelar agendamento");
        choose("Cancelar agendamento");
        check(count("SELECT count(*) FROM agendamento WHERE finalidade='Reserva QA' AND status='CANCELADO'") == 1,
                "Confirmação cancela a reserva");
        close(list, R.id.buttonCollectionBack);
        stage("Criação de reserva, passageiros e confirmação de cancelamento");
    }

    private void flights(Activity panel) {
        Activity list = open(panel, R.id.buttonVoos, "FlightListActivity");
        cancelForm(list, "FlightFormActivity", R.id.buttonFlightCancel);
        Activity form = open(list, R.id.buttonCollectionAdd, "FlightFormActivity");
        select(form, R.id.spinnerFlightAircraft, "PT-QAF");
        select(form, R.id.spinnerFlightPilot, "Piloto de Teste Editado");
        invalid(form, R.id.buttonFlightSave, R.id.textFlightError);
        fill(form, R.id.inputFlightHours, "110");
        close(form, R.id.buttonFlightSave);
        check(count("SELECT horas_motor FROM aeronave WHERE matricula='PT-QAF'") == 1000, "Horas de voo somadas");
        close(list, R.id.buttonCollectionBack);
        Activity alerts = open(panel, R.id.buttonAlertas, "AlertListActivity");
        check(((ViewGroup) view(alerts, R.id.collectionContainer)).getChildCount() >= 3, "Três alertas exibidos");
        close(alerts, R.id.buttonCollectionBack);
        stage("Registro de voo, horas do motor e três alertas");
    }

    private void maintenance(Activity panel) {
        Activity list = open(panel, R.id.buttonManutencoes, "MaintenanceListActivity");
        cancelForm(list, "MaintenanceFormActivity", R.id.buttonMaintenanceCancel);
        Activity form = open(list, R.id.buttonCollectionAdd, "MaintenanceFormActivity");
        select(form, R.id.spinnerMaintenanceAircraft, "PT-QAF");
        invalid(form, R.id.buttonMaintenanceSave, R.id.textMaintenanceError);
        fill(form, R.id.inputMaintenanceIssue, "Inspeção QA", R.id.inputMaintenanceDescription, "Serviço de teste");
        close(form, R.id.buttonMaintenanceSave);
        check(count("SELECT count(*) FROM aeronave WHERE matricula='PT-QAF' AND status='EM_MANUTENCAO'") == 1,
                "Manutenção bloqueia aeronave");
        cardAction(list, "Inspeção QA");
        check(count("SELECT count(*) FROM manutencao WHERE possivel_falha='Inspeção QA' AND situacao='EM_EXECUCAO'") == 1,
                "Início do serviço");
        cardAction(list, "Inspeção QA");
        check(count("SELECT count(*) FROM manutencao WHERE possivel_falha='Inspeção QA' AND situacao='CONCLUIDA'") == 1,
                "Conclusão do serviço");
        check(count("SELECT count(*) FROM aeronave WHERE matricula='PT-QAF' AND status='ATIVA'") == 1,
                "Conclusão libera aeronave");
        close(list, R.id.buttonCollectionBack);
        stage("Registro, início e conclusão da manutenção pelo mecânico");
    }

    private void documents(Activity panel) throws Exception {
        String file = "Hangar-QA-" + System.currentTimeMillis() + ".pdf";
        createPdf(file);
        Activity list = open(panel, R.id.buttonDocumentos, "DocumentListActivity");
        cancelForm(list, "DocumentFormActivity", R.id.buttonDocumentCancel);
        Activity form = open(list, R.id.buttonCollectionAdd, "DocumentFormActivity");
        invalid(form, R.id.buttonDocumentSave, R.id.textDocumentError);
        tap(form, R.id.buttonDocumentSelect);
        AccessibilityNodeInfo item = node(file, 3000);
        if (item == null) {
            AccessibilityNodeInfo roots = node("Show roots", 2000);
            if (roots == null) roots = node("Mostrar raízes", 1500);
            click(roots, "Abrir painel de pastas do seletor");
            choose("Downloads");
        }
        choose(file);
        waitFor(() -> text(form, R.id.textDocumentFile).contains(file), "Arquivo retornou do seletor");
        close(form, R.id.buttonDocumentSave);
        String where = " FROM documento_aeronave WHERE nome_original='" + file + "'";
        check(count("SELECT count(*)" + where + " AND status='PENDENTE'") == 1, "Anexo pendente");
        String uri = DatabaseUtils.stringForQuery(db, "SELECT arquivo_uri" + where, null);
        try (var input = context.getContentResolver().openInputStream(Uri.parse(uri))) {
            check(input != null && input.read() == '%', "Acesso persistido ao PDF real");
        }
        cardAction(list, file, "PENDENTE");
        choose("Rejeitar");
        choose("Confirmar rejeição");
        setDialogText("Motivo da rejeição", "Teste de rejeição");
        choose("Confirmar rejeição");
        check(count("SELECT count(*)" + where + " AND status='INVALIDO' AND motivo_validacao='Teste de rejeição'") == 1,
                "Rejeição com motivo gravado");
        Activity second = open(list, R.id.buttonCollectionAdd, "DocumentFormActivity");
        tap(second, R.id.buttonDocumentSelect);
        choose(file);
        waitFor(() -> text(second, R.id.textDocumentFile).contains(file), "Retorno do segundo anexo");
        close(second, R.id.buttonDocumentSave);
        cardAction(list, file, "PENDENTE");
        var filter = new android.content.IntentFilter(Intent.ACTION_VIEW);
        filter.addDataType("application/pdf");
        filter.addDataScheme("content");
        var viewer = test.addMonitor(filter, new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true);
        choose("Abrir");
        check(viewer.getHits() == 1, "Abrir encaminha ao visualizador de PDF");
        test.removeMonitor(viewer);
        cardAction(list, file, "PENDENTE");
        choose("Aprovar");
        check(count("SELECT count(*)" + where + " AND status='VALIDO'") == 1, "Aprovação de documento");
        close(list, R.id.buttonCollectionBack);
        stage("Seleção pelo Android, leitura do PDF, abertura, aprovação e rejeição");
    }

    @android.annotation.TargetApi(29)
    private void createPdf(String name) throws Exception {
        ContentValues file = new ContentValues();
        file.put(MediaStore.Downloads.DISPLAY_NAME, name);
        file.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
        file.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, file);
        check(uri != null, "Criação do arquivo de teste");
        PdfDocument pdf = new PdfDocument();
        try (var output = context.getContentResolver().openOutputStream(uri)) {
            var page = pdf.startPage(new PdfDocument.PageInfo.Builder(300, 200, 1).create());
            page.getCanvas().drawText("Arquivo de teste do Hangar", 24, 36, new android.graphics.Paint());
            pdf.finishPage(page);
            pdf.writeTo(output);
        } finally {
            pdf.close();
        }
    }

    private void checkPicker(Activity form, int button, String mime) throws Exception {
        var filter = new android.content.IntentFilter(Intent.ACTION_OPEN_DOCUMENT);
        filter.addCategory(Intent.CATEGORY_OPENABLE);
        filter.addDataType(mime);
        var picker = test.addMonitor(filter, new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true);
        try {
            tap(form, button);
            check(picker.getHits() == 1, "Abriu o seletor de " + mime);
        } finally {
            test.removeMonitor(picker);
        }
    }

    @android.annotation.TargetApi(30)
    private void verifyTopSpacing(Activity screen) {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        ViewGroup frame = screen.findViewById(android.R.id.content);
        waitFor(() -> frame.getRootWindowInsets() != null && frame.getPaddingTop() > 0,
                "Tela respeita a área da barra do sistema");
        int safeTop = frame.getRootWindowInsets().getInsets(
                WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;
        check(frame.getPaddingTop() >= safeTop, "Conteúdo começa após a barra do sistema");
        int gap = screen.getResources().getDimensionPixelSize(R.dimen.hangar_screen_top_gap);
        check(frame.getChildAt(0).getPaddingTop() >= gap, "Margem adicional no topo");
    }

    @android.annotation.TargetApi(30)
    private void verifyKeyboard(Activity screen, int inputId) {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        EditText field = (EditText) view(screen, inputId);
        test.runOnMainSync(() -> {
            field.requestFocus();
            field.getWindowInsetsController().show(WindowInsets.Type.ime());
        });
        waitFor(() -> field.getRootWindowInsets() != null
                        && field.getRootWindowInsets().isVisible(WindowInsets.Type.ime()),
                "Teclado virtual exibido");
        waitFor(() -> {
            View root = field.getRootView();
            int[] position = new int[2];
            root.getLocationOnScreen(position);
            int keyboardTop = position[1] + root.getHeight()
                    - field.getRootWindowInsets().getInsets(WindowInsets.Type.ime()).bottom;
            Rect visible = new Rect();
            return field.getGlobalVisibleRect(visible)
                    && visible.height() >= field.getHeight() - 2
                    && visible.bottom <= keyboardTop;
        }, "Campo focado visível acima do teclado");
        test.runOnMainSync(() -> field.getWindowInsetsController().hide(WindowInsets.Type.ime()));
        waitFor(() -> !field.getRootWindowInsets().isVisible(WindowInsets.Type.ime()), "Teclado fechado");
        stage("Teclado mantém o campo visível em " + screen.getClass().getSimpleName());
    }

    private void preferences(Activity panel) {
        Activity settings = open(panel, R.id.buttonPreferencias, "SettingsActivity");
        tap(settings, R.id.checkPush);
        tap(settings, R.id.checkEmail);
        boolean push = ((CheckBox) view(settings, R.id.checkPush)).isChecked();
        boolean email = ((CheckBox) view(settings, R.id.checkEmail)).isChecked();
        close(settings, R.id.buttonSettingsSave);
        Activity reopened = open(panel, R.id.buttonPreferencias, "SettingsActivity");
        check(push == ((CheckBox) view(reopened, R.id.checkPush)).isChecked(), "Preferência de avisos persistida");
        check(email == ((CheckBox) view(reopened, R.id.checkEmail)).isChecked(), "Preferência de e-mail persistida");
        close(reopened, R.id.buttonSettingsBack);
        stage("Gravação das duas preferências e retorno ao painel");
    }

    private void permissions(Activity panel, boolean pilot) {
        check(!view(panel, R.id.buttonCadastrarUsuario).isShown(), "Usuários apenas para administradores");
        readOnlyOrEditable(panel, R.id.buttonAeronaves, "AircraftListActivity", false);
        readOnlyOrEditable(panel, R.id.buttonAgendamentos, "ScheduleListActivity", pilot);
        readOnlyOrEditable(panel, R.id.buttonVoos, "FlightListActivity", pilot);
        readOnlyOrEditable(panel, R.id.buttonDocumentos, "DocumentListActivity", false);
        readOnlyOrEditable(panel, R.id.buttonManutencoes, "MaintenanceListActivity", !pilot);
        stage(pilot ? "Permissões do piloto" : "Permissões do mecânico");
    }

    private void readOnlyOrEditable(Activity panel, int id, String destination, boolean canAdd) {
        Activity screen = open(panel, id, destination);
        check(view(screen, R.id.buttonCollectionAdd).isShown() == canAdd, "Acesso de criação em " + destination);
        close(screen, R.id.buttonCollectionBack);
    }

    private void recover(Activity login) {
        close(open(login, R.id.buttonRecuperar, "RecoveryActivity"), R.id.buttonRecoveryBack);
        Activity form = open(login, R.id.buttonRecuperar, "RecoveryActivity");
        fill(form, R.id.inputRecoveryIdentifier, TEST_PILOT);
        tap(form, R.id.buttonRecoveryCode);
        fill(form, R.id.inputRecoveryCode, code(form, R.id.textRecoveryStatus),
                R.id.inputRecoveryPassword, "SenhaDeTeste01");
        close(form, R.id.buttonRecoveryReset);
        stage("Recuperação de senha pela tela");
    }

    private Activity login(Activity login, int profile, String email, String password) {
        test.runOnMainSync(() -> ((Spinner) view(login, R.id.spinnerPerfil)).setSelection(profile));
        fill(login, R.id.inputIdentificador, email, R.id.inputSenha, password);
        if (profile == 1) return open(login, R.id.buttonEntrar, "DashboardActivity");
        Activity mfa = open(login, R.id.buttonEntrar, "MfaActivity");
        tap(mfa, R.id.buttonMfaGenerate);
        fill(mfa, R.id.inputMfaCode, code(mfa, R.id.textMfaStatus));
        return open(mfa, R.id.buttonMfaConfirm, "DashboardActivity");
    }

    private static String code(Activity screen, int status) {
        String result = text(screen, status).replaceFirst("^.* ", "");
        check(result.matches("\\d{6}"), "Código temporário emitido");
        return result;
    }

    private void cancelForm(Activity list, String activity, int cancel) {
        close(open(list, R.id.buttonCollectionAdd, activity), cancel);
    }

    private void invalid(Activity form, int save, int error) {
        tap(form, save);
        check(!text(form, error).trim().isEmpty() && !form.isFinishing(), "Formulário exibe validação");
    }

    private void dialog(Activity list, String record, String action, String title) {
        cardAction(list, record);
        choose(action);
        check(node(title, 6000) != null, "Diálogo " + title);
        choose("Fechar");
    }

    private Activity open(Activity source, int button, String destination) {
        return open(destination, () -> tap(source, button));
    }

    private Activity open(String destination, Runnable action) {
        var monitor = test.addMonitor(activityClass(destination), null, false);
        action.run();
        Activity screen = test.waitForMonitorWithTimeout(monitor, 8000);
        check(screen != null, "Navegação para " + destination);
        test.waitForIdleSync();
        return screen;
    }

    private String activityClass(String name) { return context.getPackageName() + ".ui." + name; }

    private void close(Activity screen, int button) {
        tap(screen, button);
        waitFor(screen::isFinishing, "Botão retorna da tela " + screen.getClass().getSimpleName());
    }

    private void tap(Activity activity, int id) {
        waitFor(activity::hasWindowFocus, activity.getClass().getSimpleName() + " em primeiro plano");
        test.runOnMainSync(() -> {
            View button = view(activity, id);
            check(button.isShown() && button.isEnabled() && button.isClickable(),
                    "Controle acionável na tela " + activity.getClass().getSimpleName());
            if (button instanceof CheckBox) {
                CheckBox option = (CheckBox) button;
                boolean previous = option.isChecked();
                option.performClick();
                check(option.isChecked() != previous, "Marcação da preferência mudou");
            } else {
                check(button.performClick(), "Ação do botão executada");
            }
        });
        test.waitForIdleSync();
    }

    private static View view(Activity screen, int id) {
        View result = screen.findViewById(id);
        check(result != null, "Controle presente em " + screen.getClass().getSimpleName());
        return result;
    }

    private static String text(Activity screen, int id) { return ((TextView) view(screen, id)).getText().toString(); }

    private void select(Activity screen, int id, String prefix) {
        test.runOnMainSync(() -> {
            Spinner spinner = (Spinner) view(screen, id);
            for (int i = 0; i < spinner.getCount(); i++) {
                if (spinner.getItemAtPosition(i).toString().startsWith(prefix)) {
                    spinner.setSelection(i);
                    return;
                }
            }
            throw new AssertionError("Opção não encontrada: " + prefix);
        });
        test.waitForIdleSync();
    }

    private void fill(Activity screen, Object... fields) {
        test.runOnMainSync(() -> {
            for (int i = 0; i < fields.length; i += 2) {
                ((EditText) view(screen, (int) fields[i])).setText((String) fields[i + 1]);
            }
        });
    }

    private void cardAction(Activity screen, String... match) {
        waitFor(screen::hasWindowFocus, "Tela da lista novamente em primeiro plano");
        var failure = new java.util.concurrent.atomic.AtomicReference<AssertionError>();
        test.runOnMainSync(() -> {
            ViewGroup cards = (ViewGroup) view(screen, R.id.collectionContainer);
            for (int i = 0; i < cards.getChildCount(); i++) {
                View card = cards.getChildAt(i);
                String description = ((TextView) card.findViewById(R.id.textItemContent)).getText().toString();
                if (java.util.Arrays.stream(match).allMatch(description::contains)) {
                    View button = card.findViewById(R.id.buttonItemAction);
                    if (!button.isShown() || !button.performClick()) {
                        failure.set(new AssertionError("Ação do registro " + String.join(" ", match)));
                    }
                    return;
                }
            }
            failure.set(new AssertionError("Registro não encontrado: " + String.join(" ", match)));
        });
        if (failure.get() != null) throw failure.get();
        test.waitForIdleSync();
    }

    private void choose(String label) { click(node(label, 7000), label); }

    private void setDialogText(String label, String text) {
        AccessibilityNodeInfo field = node(label, 6000);
        check(field != null, "Campo exibido no diálogo: " + label);
        Bundle value = new Bundle();
        value.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        check(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, value), "Preenchimento de " + label);
        test.waitForIdleSync();
    }

    private void click(AccessibilityNodeInfo target, String label) {
        while (target != null && !target.isClickable()) target = target.getParent();
        check(target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK), "Seleção de " + label);
        test.waitForIdleSync();
        SystemClock.sleep(250);
    }

    private AccessibilityNodeInfo node(String label, long timeout) {
        long end = SystemClock.uptimeMillis() + timeout;
        do {
            AccessibilityNodeInfo found = node(automation.getRootInActiveWindow(), label);
            if (found != null) return found;
            SystemClock.sleep(140);
        } while (SystemClock.uptimeMillis() < end);
        return null;
    }

    private AccessibilityNodeInfo node(AccessibilityNodeInfo item, String label) {
        if (item == null) return null;
        if (label.equalsIgnoreCase(value(item.getText())) || label.equalsIgnoreCase(value(item.getHintText()))
                || label.equalsIgnoreCase(value(item.getContentDescription()))) return item;
        for (int i = 0; i < item.getChildCount(); i++) {
            AccessibilityNodeInfo found = node(item.getChild(i), label);
            if (found != null) return found;
        }
        return null;
    }

    private static String value(CharSequence text) { return text == null ? "" : text.toString().trim(); }

    private void waitFor(java.util.function.BooleanSupplier ready, String message) {
        long end = SystemClock.uptimeMillis() + 6000;
        while (!ready.getAsBoolean() && SystemClock.uptimeMillis() < end) SystemClock.sleep(100);
        check(ready.getAsBoolean(), message);
    }

    private long count(String sql) { return DatabaseUtils.longForQuery(db, sql, null); }

    private void stage(String label) {
        Bundle result = new Bundle();
        result.putString("stream", "\nOK – " + label + "\n");
        test.sendStatus(1, result);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
