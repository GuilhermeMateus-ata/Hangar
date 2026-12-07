package br.com.fatecaracatuba.hangar.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import br.com.fatecaracatuba.hangar.model.LoginResult;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.RegistrationRequest;
import br.com.fatecaracatuba.hangar.model.UserItem;
import br.com.fatecaracatuba.hangar.security.PasswordHasher;

public final class UserRepository {
    private final DatabaseHelper helper;

    public UserRepository(DatabaseHelper helper) {
        this.helper = helper;
    }

    public LoginResult authenticate(String profile, String identifier, char[] password) {
        if (identifier == null || identifier.trim().isEmpty() || password.length == 0) {
            return LoginResult.failure("Informe o identificador e a senha.");
        }

        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL(
                    "UPDATE usuario SET conta_bloqueada = 0, tentativas_login = 0, bloqueado_ate = NULL "
                            + "WHERE conta_bloqueada = 1 AND bloqueado_ate IS NOT NULL "
                            + "AND datetime(bloqueado_ate) <= datetime('now')"
            );

            String sql = "SELECT u.id, u.nome_completo, u.senha_hash, u.perfil, "
                    + "u.conta_bloqueada, u.tentativas_login, u.mfa_obrigatorio, u.token_versao "
                    + "FROM usuario u "
                    + "LEFT JOIN piloto p ON p.usuario_id = u.id "
                    + "LEFT JOIN mecanico m ON m.usuario_id = u.id "
                    + "WHERE u.ativo = 1 AND u.perfil = ? AND ("
                    + "u.email = ? COLLATE NOCASE OR u.nome_usuario = ? COLLATE NOCASE "
                    + "OR p.cpf_documento = ? OR m.cpf = ?) LIMIT 2";

            try (Cursor cursor = db.rawQuery(
                    sql,
                    new String[]{profile, identifier.trim(), identifier.trim(), identifier.trim(), identifier.trim()}
            )) {
                if (cursor.getCount() != 1 || !cursor.moveToFirst()) {
                    logAuthentication(db, null, identifier, "LOGIN_FALHA");
                    db.setTransactionSuccessful();
                    return LoginResult.failure("Usuário ou perfil não encontrado.");
                }

                long userId = cursor.getLong(0);
                String name = cursor.getString(1);
                String passwordHash = cursor.getString(2);
                String storedProfile = cursor.getString(3);
                boolean blocked = cursor.getInt(4) == 1;
                int attempts = cursor.getInt(5);
                boolean mfaRequired = cursor.getInt(6) == 1;

                if (blocked) {
                    db.setTransactionSuccessful();
                    return LoginResult.failure("Conta bloqueada. Aguarde 30 minutos ou recupere a senha.");
                }

                if (!PasswordHasher.verify(password, passwordHash)) {
                    int newAttempts = Math.min(attempts + 1, 3);
                    ContentValues update = new ContentValues();
                    update.put("tentativas_login", newAttempts);
                    if (newAttempts >= 3) {
                        update.put("conta_bloqueada", 1);
                        db.execSQL(
                                "UPDATE usuario SET tentativas_login = 3, conta_bloqueada = 1, "
                                        + "bloqueado_ate = datetime('now', '+30 minutes') WHERE id = ?",
                                new Object[]{userId}
                        );
                        logAuthentication(db, userId, identifier, "CONTA_BLOQUEADA");
                    } else {
                        db.update("usuario", update, "id = ?", new String[]{String.valueOf(userId)});
                        logAuthentication(db, userId, identifier, "LOGIN_FALHA");
                    }
                    db.setTransactionSuccessful();
                    return LoginResult.failure(
                            newAttempts >= 3
                                    ? "Conta bloqueada após três tentativas."
                                    : "Senha incorreta. Tentativa " + newAttempts + " de 3."
                    );
                }

                db.execSQL(
                        "UPDATE usuario SET tentativas_login = 0, conta_bloqueada = 0, "
                                + "bloqueado_ate = NULL, ultimo_login_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') "
                                + "WHERE id = ?",
                        new Object[]{userId}
                );
                logAuthentication(db, userId, identifier, "LOGIN_SUCESSO");
                db.setTransactionSuccessful();
                return LoginResult.success(userId, name, storedProfile, mfaRequired, cursor.getLong(7));
            }
        } catch (SQLiteException exception) {
            return LoginResult.failure("Não foi possível acessar o banco de dados.");
        } finally {
            db.endTransaction();
        }
    }

    public boolean isSessionCurrent(long userId, long tokenVersion) {
        return DatabaseUtils.longForQuery(helper.getReadableDatabase(),
                "SELECT count(*) FROM usuario WHERE id = ? AND token_versao = ? AND ativo = 1",
                new String[]{String.valueOf(userId), String.valueOf(tokenVersion)}) == 1;
    }

    public boolean isMaster(long actorId) {
        return Access.isMaster(helper.getReadableDatabase(), actorId);
    }

    public OperationResult register(RegistrationRequest request, long actorId, boolean firstAccess) {
        try {
            validateCommonFields(request, true);
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        }

        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (firstAccess) {
                if (countAdministratorsIn(db) != 0 || !"ADMINISTRADOR".equals(request.profile)) {
                    return OperationResult.failure("Primeiro acesso já configurado.");
                }
            } else if (!Access.hasProfile(db, actorId, "ADMINISTRADOR")
                    || ("ADMINISTRADOR".equals(request.profile) && !Access.isMaster(db, actorId))) {
                return OperationResult.failure("Seu perfil não pode cadastrar esta conta.");
            }
            long userId = insertUser(db, request);
            switch (request.profile) {
                case "ADMINISTRADOR":
                    registerAdministrator(db, userId, request);
                    break;
                case "PILOTO":
                    savePilot(db, userId, request, false);
                    break;
                case "MECANICO":
                    saveMechanic(db, userId, request, false);
                    break;
                default:
                    throw new IllegalArgumentException("Perfil inválido.");
            }

            ContentValues preferences = new ContentValues();
            preferences.put("usuario_id", userId);
            db.insertOrThrow("preferencia_notificacao", null, preferences);
            db.setTransactionSuccessful();
            return OperationResult.success("Cadastro realizado com sucesso.");
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        } finally {
            db.endTransaction();
        }
    }

    public OperationResult editUser(long actorId, long targetId, RegistrationRequest request) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            RegistrationRequest current = loadUserForEdit(actorId, targetId);
            if (current == null) return OperationResult.failure("Conta indisponível ou sem permissão.");
            request.profile = current.profile;
            validateCommonFields(request, false);
            ContentValues common = new ContentValues();
            common.put("nome_completo", request.name.trim());
            common.put("email", request.email.trim().toLowerCase(java.util.Locale.ROOT));
            common.put("telefone", request.phone.trim());
            common.put("nome_usuario", request.username == null || request.username.trim().isEmpty()
                    ? null : request.username.trim());
            db.update("usuario", common, "id = ?", new String[]{String.valueOf(targetId)});
            if ("PILOTO".equals(request.profile)) savePilot(db, targetId, request, true);
            if ("MECANICO".equals(request.profile)) saveMechanic(db, targetId, request, true);
            db.setTransactionSuccessful();
            return OperationResult.success("Cadastro atualizado.");
        } catch (IllegalArgumentException e) {
            return OperationResult.failure(e.getMessage());
        } catch (SQLiteException e) {
            return OperationResult.failure(friendlyDatabaseMessage(e));
        } finally {
            db.endTransaction();
        }
    }

    public RegistrationRequest loadUserForEdit(long actorId, long targetId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        if (!Access.hasProfile(db, actorId, "ADMINISTRADOR")) return null;
        String query = "SELECT u.perfil, u.nome_completo, u.email, u.telefone, u.nome_usuario, "
                + "p.cpf_documento, p.data_nascimento, p.licenca_piloto, p.categoria_licenca, p.validade_licenca, "
                + "p.horas_voo, (SELECT group_concat(h.codigo) FROM piloto_habilitacao ph "
                + "JOIN tipo_habilitacao_aeronave h ON h.id=ph.tipo_habilitacao_id WHERE ph.piloto_id=u.id), "
                + "m.cpf, m.crea_anac, m.certificado_anac_uri, m.validade_certificado, m.anos_experiencia, "
                + "(SELECT group_concat(especializacao) FROM mecanico_especializacao WHERE mecanico_id=u.id) "
                + "FROM usuario u LEFT JOIN piloto p ON p.usuario_id=u.id "
                + "LEFT JOIN mecanico m ON m.usuario_id=u.id WHERE u.id=?";
        try (Cursor c = db.rawQuery(query, new String[]{String.valueOf(targetId)})) {
            if (!c.moveToFirst()) return null;
            RegistrationRequest request = new RegistrationRequest();
            request.profile = c.getString(0);
            if ("ADMINISTRADOR".equals(request.profile) && targetId != actorId && !Access.isMaster(db, actorId)) return null;
            request.name = c.getString(1);
            request.email = c.getString(2);
            request.phone = c.getString(3);
            request.username = c.getString(4);
            request.birthDate = c.getString(6);
            request.license = c.getString(7);
            request.licenseCategory = c.getString(8);
            request.licenseExpiration = c.getString(9);
            request.flightHours = c.getString(10);
            request.qualifications = c.getString(11);
            request.cpf = c.getString("PILOTO".equals(request.profile) ? 5 : 12);
            request.creaAnac = c.getString(13);
            request.certificateUri = c.getString(14);
            request.certificateExpiration = c.getString(15);
            request.experienceYears = c.getString(16);
            request.specializations = c.getString(17);
            return request;
        }
    }

    public long countAdministrators() {
        return DatabaseUtils.longForQuery(
                helper.getReadableDatabase(),
                "SELECT count(*) FROM administrador",
                null
        );
    }

    public long countAircraft() {
        return count("aeronave");
    }

    public long countActiveSchedules() {
        return DatabaseUtils.longForQuery(
                helper.getReadableDatabase(),
                "SELECT count(*) FROM agendamento WHERE status = 'ATIVO'",
                null
        );
    }

    public long countOpenMaintenance() {
        return DatabaseUtils.longForQuery(
                helper.getReadableDatabase(),
                "SELECT count(*) FROM manutencao WHERE situacao IN ('REGISTRADA', 'EM_EXECUCAO')",
                null
        );
    }

    public List<UserItem> listUsers() {
        List<UserItem> users = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT id, nome_completo, email, perfil, ativo FROM usuario "
                        + "ORDER BY ativo DESC, nome_completo",
                null
        )) {
            while (cursor.moveToNext()) {
                users.add(new UserItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getInt(4) == 1
                ));
            }
        }
        return users;
    }

    public OperationResult toggleUserActive(long targetUserId, long currentUserId) {
        if (targetUserId == currentUserId) {
            return OperationResult.failure("Você não pode desativar sua própria conta.");
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        if (!Access.hasProfile(db, currentUserId, "ADMINISTRADOR")) return OperationResult.failure("Conta sem permissão.");
        if (DatabaseUtils.longForQuery(db, "SELECT count(*) FROM administrador WHERE usuario_id = ?",
                new String[]{String.valueOf(targetUserId)}) > 0 && !Access.isMaster(db, currentUserId)) {
            return OperationResult.failure("Apenas o administrador master pode gerenciar outros administradores.");
        }
        try (android.database.sqlite.SQLiteStatement update = db.compileStatement(
                "UPDATE usuario SET ativo = 1 - ativo, token_versao = token_versao + 1 WHERE id = ?")) {
            update.bindLong(1, targetUserId);
            return update.executeUpdateDelete() == 1
                    ? OperationResult.success("Situação do usuário atualizada.")
                    : OperationResult.failure("Usuário não encontrado.");
        }
    }

    public boolean[] getNotificationPreferences(long userId) {
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT push_habilitado, email_habilitado FROM preferencia_notificacao "
                        + "WHERE usuario_id = ?",
                new String[]{String.valueOf(userId)}
        )) {
            if (cursor.moveToFirst()) {
                return new boolean[]{cursor.getInt(0) == 1, cursor.getInt(1) == 1};
            }
        }
        return new boolean[]{true, true};
    }

    public OperationResult saveNotificationPreferences(long userId, boolean push, boolean email) {
        ContentValues values = new ContentValues();
        values.put("push_habilitado", push ? 1 : 0);
        values.put("email_habilitado", email ? 1 : 0);
        int updated = helper.getWritableDatabase().update(
                "preferencia_notificacao", values, "usuario_id = ?",
                new String[]{String.valueOf(userId)}
        );
        if (updated == 1) {
            helper.getWritableDatabase().execSQL(
                    "UPDATE preferencia_notificacao SET atualizado_em = "
                            + "strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE usuario_id = ?",
                    new Object[]{userId}
            );
            return OperationResult.success("Preferências salvas.");
        }
        return OperationResult.failure("Preferências não encontradas.");
    }

    public OperationResult requestPasswordRecovery(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return OperationResult.failure("Informe o e-mail, usuário ou CPF.");
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        String code = temporaryCode();
        db.beginTransaction();
        try {
            Long userId = findUserId(db, identifier);
            if (userId == null) return OperationResult.failure("Conta ativa não encontrada para esse identificador.");
            db.execSQL("UPDATE recuperacao_senha SET utilizado_em = datetime('now') "
                    + "WHERE usuario_id = ? AND utilizado_em IS NULL", new Object[]{userId});
            ContentValues values = new ContentValues();
            values.put("usuario_id", userId);
            values.put("canal", "EMAIL");
            values.put("codigo_hash", PasswordHasher.hash(code.toCharArray()));
            values.put("expira_em", "");
            long recoveryId = db.insertOrThrow("recuperacao_senha", null, values);
            db.execSQL("UPDATE recuperacao_senha SET expira_em = datetime('now', '+10 minutes') "
                    + "WHERE id = ?", new Object[]{recoveryId});
            logAuthentication(db, userId, identifier, "RECUPERACAO_SOLICITADA");
            db.setTransactionSuccessful();
            return OperationResult.success("Código de demonstração: " + code);
        } catch (SQLiteException exception) {
            return OperationResult.failure("Não foi possível gerar o código.");
        } finally {
            db.endTransaction();
        }
    }

    public OperationResult resetPassword(String identifier, String code, String newPassword) {
        if (identifier == null || identifier.trim().isEmpty()
                || code == null || code.trim().isEmpty()) {
            return OperationResult.failure("Informe a conta e o código.");
        }
        if (newPassword == null || newPassword.length() < 8) {
            return OperationResult.failure("A nova senha deve ter ao menos 8 caracteres.");
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            Long userId = findUserId(db, identifier);
            if (userId == null) return OperationResult.failure("Conta ativa não encontrada para esse identificador.");
            return useRecoveryCode(db, userId, identifier, code, newPassword);
        } catch (SQLiteException exception) {
            return OperationResult.failure("Não foi possível alterar a senha.");
        } finally {
            db.endTransaction();
        }
    }

    private OperationResult useRecoveryCode(SQLiteDatabase db, long userId, String identifier,
                                            String code, String newPassword) {
        try (Cursor cursor = db.rawQuery(
                "SELECT id, codigo_hash, tentativas FROM recuperacao_senha "
                        + "WHERE usuario_id = ? AND utilizado_em IS NULL "
                        + "AND datetime(expira_em) > datetime('now') ORDER BY id DESC LIMIT 1",
                new String[]{String.valueOf(userId)}
        )) {
            if (!cursor.moveToFirst()) {
                return OperationResult.failure("Código expirado ou inexistente.");
            }
            long recoveryId = cursor.getLong(0);
            String hash = cursor.getString(1);
            int attempts = cursor.getInt(2);
            if (!PasswordHasher.verify(code.trim().toCharArray(), hash)) {
                db.execSQL("UPDATE recuperacao_senha SET tentativas = tentativas + 1, "
                                + "utilizado_em = CASE WHEN tentativas >= 4 THEN datetime('now') "
                                + "ELSE utilizado_em END WHERE id = ?",
                        new Object[]{recoveryId});
                db.setTransactionSuccessful();
                return OperationResult.failure("Código incorreto. Tentativa " + (attempts + 1) + " de 5.");
            }
            db.execSQL("UPDATE usuario SET senha_hash = ?, conta_bloqueada = 0, "
                            + "tentativas_login = 0, bloqueado_ate = NULL, token_versao = token_versao + 1 "
                            + "WHERE id = ?",
                    new Object[]{PasswordHasher.hash(newPassword.toCharArray()), userId});
            db.execSQL("UPDATE recuperacao_senha SET utilizado_em = datetime('now') WHERE id = ?",
                    new Object[]{recoveryId});
            db.execSQL("UPDATE sessao_usuario SET invalidada_em = datetime('now') "
                    + "WHERE usuario_id = ? AND invalidada_em IS NULL", new Object[]{userId});
            invalidateMfaChallenges(db, userId);
            logAuthentication(db, userId, identifier, "SENHA_ALTERADA");
            db.setTransactionSuccessful();
            return OperationResult.success("Senha alterada com sucesso.");
        }
    }

    public OperationResult createMfaChallenge(long userId) {
        String code = temporaryCode();
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            invalidateMfaChallenges(db, userId);
            db.execSQL("INSERT INTO desafio_mfa (usuario_id, codigo_hash, expira_em) "
                            + "VALUES (?, ?, datetime('now', '+5 minutes'))",
                    new Object[]{userId, PasswordHasher.hash(code.toCharArray())});
            db.setTransactionSuccessful();
            return OperationResult.success("Código de demonstração: " + code);
        } catch (SQLiteException exception) {
            return OperationResult.failure("Não foi possível gerar o código MFA.");
        } finally {
            db.endTransaction();
        }
    }

    private void invalidateMfaChallenges(SQLiteDatabase db, long userId) {
        db.execSQL("UPDATE desafio_mfa SET utilizado_em = datetime('now') "
                + "WHERE usuario_id = ? AND utilizado_em IS NULL", new Object[]{userId});
    }

    public OperationResult verifyMfa(long userId, String code) {
        if (code == null || code.trim().isEmpty()) {
            return OperationResult.failure("Informe o código MFA.");
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try (Cursor cursor = db.rawQuery(
                "SELECT id, codigo_hash, tentativas FROM desafio_mfa WHERE usuario_id = ? "
                        + "AND id = (SELECT max(id) FROM desafio_mfa WHERE usuario_id = ?) "
                        + "AND utilizado_em IS NULL AND datetime(expira_em) > datetime('now')",
                new String[]{String.valueOf(userId), String.valueOf(userId)}
        )) {
            if (!cursor.moveToFirst()) return OperationResult.failure("Código MFA expirado.");
            long challengeId = cursor.getLong(0);
            String hash = cursor.getString(1);
            int attempts = cursor.getInt(2);
            if (!PasswordHasher.verify(code.trim().toCharArray(), hash)) {
                db.execSQL("UPDATE desafio_mfa SET tentativas = tentativas + 1, "
                                + "utilizado_em = CASE WHEN tentativas >= 4 THEN datetime('now') "
                                + "ELSE utilizado_em END WHERE id = ?",
                        new Object[]{challengeId});
                logAuthentication(db, userId, null, "MFA_FALHA");
                db.setTransactionSuccessful();
                return OperationResult.failure("Código incorreto. Tentativa " + (attempts + 1) + " de 5.");
            }
            db.execSQL("UPDATE desafio_mfa SET utilizado_em = datetime('now') WHERE id = ?",
                    new Object[]{challengeId});
            db.execSQL("UPDATE usuario SET mfa_confirmado_em = COALESCE(mfa_confirmado_em, datetime('now')) "
                    + "WHERE id = ?", new Object[]{userId});
            logAuthentication(db, userId, null, "MFA_SUCESSO");
            db.setTransactionSuccessful();
            return OperationResult.success("MFA confirmado.");
        } catch (SQLiteException exception) {
            return OperationResult.failure("Não foi possível validar o MFA.");
        } finally {
            db.endTransaction();
        }
    }

    private long count(String table) {
        return DatabaseUtils.longForQuery(
                helper.getReadableDatabase(),
                "SELECT count(*) FROM " + table,
                null
        );
    }

    private Long findUserId(SQLiteDatabase db, String identifier) {
        try (Cursor cursor = db.rawQuery(
                "SELECT u.id FROM usuario u LEFT JOIN piloto p ON p.usuario_id = u.id "
                        + "LEFT JOIN mecanico m ON m.usuario_id = u.id "
                        + "WHERE u.ativo = 1 AND (u.email = ? COLLATE NOCASE OR u.nome_usuario = ? COLLATE NOCASE "
                        + "OR p.cpf_documento = ? OR m.cpf = ?) LIMIT 2",
                new String[]{identifier.trim(), identifier.trim(), identifier.trim(), identifier.trim()}
        )) {
            return cursor.getCount() == 1 && cursor.moveToFirst() ? cursor.getLong(0) : null;
        }
    }

    private String temporaryCode() {
        return String.format(java.util.Locale.ROOT, "%06d", new SecureRandom().nextInt(1_000_000));
    }

    private long insertUser(SQLiteDatabase db, RegistrationRequest request) {
        ContentValues values = new ContentValues();
        values.put("nome_completo", request.name.trim());
        values.put("email", request.email.trim().toLowerCase());
        if (request.username != null && !request.username.trim().isEmpty()) {
            values.put("nome_usuario", request.username.trim());
        }
        values.put("senha_hash", PasswordHasher.hash(request.password.toCharArray()));
        values.put("telefone", request.phone.trim());
        values.put("perfil", request.profile);
        values.put("mfa_obrigatorio", "PILOTO".equals(request.profile) ? 0 : 1);
        return db.insertOrThrow("usuario", null, values);
    }

    private void registerAdministrator(SQLiteDatabase db, long userId, RegistrationRequest request) {
        require(request.hangarName, "Informe o nome do hangar.");
        require(request.hangarLocation, "Informe a localização do hangar.");

        ContentValues hangar = new ContentValues();
        hangar.put("nome", request.hangarName.trim());
        hangar.put("localizacao", request.hangarLocation.trim());
        db.insertWithOnConflict("hangar", null, hangar, SQLiteDatabase.CONFLICT_IGNORE);

        long hangarId = DatabaseUtils.longForQuery(
                db,
                "SELECT id FROM hangar WHERE nome = ? COLLATE NOCASE AND localizacao = ? COLLATE NOCASE",
                new String[]{request.hangarName.trim(), request.hangarLocation.trim()}
        );
        ContentValues administrator = new ContentValues();
        administrator.put("usuario_id", userId);
        administrator.put("hangar_id", hangarId);
        administrator.put("administrador_master", countAdministratorsIn(db) == 0 ? 1 : 0);
        db.insertOrThrow("administrador", null, administrator);
    }

    private void savePilot(SQLiteDatabase db, long userId, RegistrationRequest request, boolean editing) {
        require(request.cpf, "Informe o CPF ou documento do piloto.");
        require(request.birthDate, "Informe a data de nascimento.");
        require(request.license, "Informe a licença do piloto.");
        require(request.licenseCategory, "Informe a categoria da licença.");
        require(request.licenseExpiration, "Informe a validade da licença.");
        require(request.qualifications, "Informe ao menos uma habilitação.");

        double flightHours = parseNonNegativeDouble(request.flightHours, "Horas de voo inválidas.");
        ContentValues pilot = new ContentValues();
        pilot.put("usuario_id", userId);
        pilot.put("cpf_documento", request.cpf.trim());
        pilot.put("data_nascimento", request.birthDate.trim());
        pilot.put("licenca_piloto", request.license.trim());
        pilot.put("categoria_licenca", request.licenseCategory.trim().toUpperCase());
        pilot.put("validade_licenca", request.licenseExpiration.trim());
        pilot.put("horas_voo", flightHours);
        pilot.put("licenca_valida", 1);
        if (editing) {
            pilot.remove("usuario_id");
            db.update("piloto", pilot, "usuario_id = ?", new String[]{String.valueOf(userId)});
            db.delete("piloto_habilitacao", "piloto_id = ?", new String[]{String.valueOf(userId)});
        } else {
            db.insertOrThrow("piloto", null, pilot);
        }
        int qualificationCount = 0;

        for (String rawQualification : request.qualifications.split(",")) {
            String qualification = rawQualification.trim().toUpperCase();
            if (qualification.isEmpty()) {
                continue;
            }
            ContentValues type = new ContentValues();
            type.put("codigo", qualification);
            type.put("descricao", qualification);
            db.insertWithOnConflict(
                    "tipo_habilitacao_aeronave",
                    null,
                    type,
                    SQLiteDatabase.CONFLICT_IGNORE
            );
            long typeId = DatabaseUtils.longForQuery(
                    db,
                    "SELECT id FROM tipo_habilitacao_aeronave WHERE codigo = ? COLLATE NOCASE",
                    new String[]{qualification}
            );
            ContentValues relation = new ContentValues();
            relation.put("piloto_id", userId);
            relation.put("tipo_habilitacao_id", typeId);
            db.insertWithOnConflict("piloto_habilitacao", null, relation, SQLiteDatabase.CONFLICT_IGNORE);
            qualificationCount++;
        }
        if (qualificationCount == 0) throw new IllegalArgumentException("Informe ao menos uma habilitação.");
    }

    private void saveMechanic(SQLiteDatabase db, long userId, RegistrationRequest request, boolean editing) {
        require(request.cpf, "Informe o CPF do mecânico.");
        require(request.creaAnac, "Informe o registro CREA/ANAC.");
        require(request.certificateUri, "Informe o certificado ANAC.");
        require(request.specializations, "Informe ao menos uma especialização.");

        ContentValues mechanic = new ContentValues();
        mechanic.put("usuario_id", userId);
        mechanic.put("cpf", request.cpf.trim());
        mechanic.put("crea_anac", request.creaAnac.trim());
        mechanic.put("certificado_anac_uri", request.certificateUri.trim());
        if (request.certificateExpiration != null && !request.certificateExpiration.trim().isEmpty()) {
            mechanic.put("validade_certificado", request.certificateExpiration.trim());
        }
        if (request.experienceYears != null && !request.experienceYears.trim().isEmpty()) {
            int years = Integer.parseInt(request.experienceYears.trim());
            if (years < 0) {
                throw new IllegalArgumentException("Anos de experiência inválidos.");
            }
            mechanic.put("anos_experiencia", years);
        }
        if (editing) {
            mechanic.remove("usuario_id");
            if (!mechanic.containsKey("validade_certificado")) mechanic.putNull("validade_certificado");
            if (!mechanic.containsKey("anos_experiencia")) mechanic.putNull("anos_experiencia");
            db.update("mecanico", mechanic, "usuario_id = ?", new String[]{String.valueOf(userId)});
            db.delete("mecanico_especializacao", "mecanico_id = ?", new String[]{String.valueOf(userId)});
        } else {
            db.insertOrThrow("mecanico", null, mechanic);
        }

        int specializationCount = 0;
        for (String rawSpecialization : request.specializations.split(",")) {
            String specialization = rawSpecialization.trim();
            if (specialization.isEmpty()) continue;
            if (specialization.length() < 2) throw new IllegalArgumentException("Informe uma especialização válida.");
            ContentValues values = new ContentValues();
            values.put("mecanico_id", userId);
            values.put("especializacao", specialization);
            db.insertWithOnConflict("mecanico_especializacao", null, values, SQLiteDatabase.CONFLICT_IGNORE);
            specializationCount++;
        }
        if (specializationCount == 0) {
            throw new IllegalArgumentException("Informe ao menos uma especialização.");
        }
    }

    private void validateCommonFields(RegistrationRequest request, boolean creating) {
        require(request.profile, "Selecione o perfil.");
        require(request.name, "Informe o nome completo.");
        require(request.email, "Informe o e-mail.");
        require(request.phone, "Informe o telefone.");
        if (!request.email.contains("@")) {
            throw new IllegalArgumentException("Informe um e-mail válido.");
        }
        if (creating && (request.password == null || request.password.length() < 8)) {
            throw new IllegalArgumentException("A senha deve ter ao menos 8 caracteres.");
        }
    }

    private void require(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }

    private double parseNonNegativeDouble(String value, String message) {
        require(value, message);
        try {
            double number = Double.parseDouble(value.replace(',', '.'));
            if (!Double.isFinite(number) || number < 0) {
                throw new NumberFormatException();
            }
            return number;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(message);
        }
    }

    private long countAdministratorsIn(SQLiteDatabase db) {
        return DatabaseUtils.longForQuery(db, "SELECT count(*) FROM administrador", null);
    }

    private void logAuthentication(
            SQLiteDatabase db,
            Long userId,
            String identifier,
            String type
    ) {
        ContentValues values = new ContentValues();
        if (userId != null) {
            values.put("usuario_id", userId);
        }
        values.put("identificador_informado", identifier);
        values.put("tipo", type);
        db.insert("evento_autenticacao", null, values);
    }

    private String friendlyDatabaseMessage(SQLiteException exception) {
        String message = exception.getMessage() == null ? "" : exception.getMessage();
        if (message.contains("usuario.email")) {
            return "Este e-mail já está cadastrado.";
        }
        if (message.contains("usuario.telefone")) {
            return "Este telefone já está cadastrado.";
        }
        if (message.contains("piloto.cpf_documento") || message.contains("mecanico.cpf")) {
            return "Este CPF ou documento já está cadastrado.";
        }
        if (message.contains("mecanico.crea_anac")) {
            return "Este registro CREA/ANAC já está cadastrado.";
        }
        return "Não foi possível concluir o cadastro: " + message;
    }
}
