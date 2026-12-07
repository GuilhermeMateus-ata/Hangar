package br.com.fatecaracatuba.hangar.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import br.com.fatecaracatuba.hangar.model.AircraftItem;
import br.com.fatecaracatuba.hangar.model.AircraftStatusChange;
import br.com.fatecaracatuba.hangar.model.AlertItem;
import br.com.fatecaracatuba.hangar.model.DocumentItem;
import br.com.fatecaracatuba.hangar.model.FlightItem;
import br.com.fatecaracatuba.hangar.model.MaintenanceItem;
import br.com.fatecaracatuba.hangar.model.OperationResult;
import br.com.fatecaracatuba.hangar.model.OptionItem;
import br.com.fatecaracatuba.hangar.model.ScheduleItem;

public final class HangarRepository {
    private static final DateTimeFormatter INPUT_DATE_TIME =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);
    private final DatabaseHelper helper;

    public HangarRepository(DatabaseHelper helper) {
        this.helper = helper;
    }

    public List<AircraftItem> listAircraft() {
        List<AircraftItem> items = new ArrayList<>();
        String sql = "SELECT id, matricula, modelo, fabricante, ano_fabricacao, tipo_motor, "
                + "tipo_combustivel, status, horas_motor, limite_horas_motor, manual_uri, foto_uri, "
                + "coalesce(habilitacao_exigida_id, 0) "
                + "FROM aeronave WHERE ativa = 1 ORDER BY matricula";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new AircraftItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getInt(4), cursor.getString(5),
                        cursor.getString(6), cursor.getString(7), cursor.getDouble(8),
                        cursor.getDouble(9), cursor.getString(10), cursor.getString(11), cursor.getLong(12)
                ));
            }
        }
        return items;
    }

    public List<OptionItem> listAircraftOptions(boolean onlyActive) {
        String where = onlyActive ? " WHERE ativa = 1 AND status = 'ATIVA'" : " WHERE ativa = 1";
        return queryOptions(
                "SELECT id, matricula || ' — ' || modelo FROM aeronave" + where + " ORDER BY matricula",
                null
        );
    }

    public List<OptionItem> listPilots(Long onlyUserId) {
        String where = onlyUserId == null ? "" : " AND u.id = ?";
        return queryOptions(
                "SELECT u.id, u.nome_completo || ' — ' || p.licenca_piloto "
                        + "FROM piloto p JOIN usuario u ON u.id = p.usuario_id "
                        + "WHERE u.ativo = 1 AND p.licenca_valida = 1" + where
                        + " ORDER BY u.nome_completo",
                onlyUserId == null ? null : new String[]{String.valueOf(onlyUserId)}
        );
    }

    public List<OptionItem> listQualifications() {
        return queryOptions("SELECT id, codigo FROM tipo_habilitacao_aeronave ORDER BY codigo", null);
    }

    public List<OptionItem> listMechanics(Long onlyUserId) {
        String where = onlyUserId == null ? "" : " AND u.id = ?";
        return queryOptions(
                "SELECT u.id, u.nome_completo || ' — ' || m.crea_anac "
                        + "FROM mecanico m JOIN usuario u ON u.id = m.usuario_id "
                        + "WHERE u.ativo = 1" + where + " ORDER BY u.nome_completo",
                onlyUserId == null ? null : new String[]{String.valueOf(onlyUserId)}
        );
    }

    public OperationResult createAircraft(long userId, String registration, String model,
                                          String manufacturer, String manualUri, String year,
                                          String engineType, String fuelType, String engineHours,
                                          String engineLimit) {
        return saveAircraft(userId, -1, registration, model, manufacturer, manualUri, null,
                year, engineType, fuelType, engineHours, engineLimit);
    }

    public OperationResult saveAircraft(long userId, long aircraftId, String registration,
                                        String model, String manufacturer, String manualUri, String photoUri,
                                        String year, String engineType, String fuelType, String engineHours,
                                        String engineLimit) {
        return saveAircraft(userId, aircraftId, registration, model, manufacturer, manualUri, photoUri,
                year, engineType, fuelType, engineHours, engineLimit, null);
    }

    public OperationResult saveAircraft(long userId, long aircraftId, String registration,
                                        String model, String manufacturer, String manualUri, String photoUri,
                                        String year, String engineType, String fuelType, String engineHours,
                                        String engineLimit, Long qualificationId) {
        try {
            require(registration, "Informe a matrícula.");
            require(model, "Informe o modelo.");
            require(manufacturer, "Informe o fabricante.");
            require(manualUri, "Informe o link ou caminho do manual.");
            int parsedYear = Integer.parseInt(year.trim());
            double parsedHours = parseNonNegative(engineHours, "Horas do motor inválidas.");
            double parsedLimit = parsePositive(engineLimit, "Limite de horas inválido.");
            SQLiteDatabase db = helper.getWritableDatabase();
            if (!Access.hasProfile(db, userId, "ADMINISTRADOR")) {
                return OperationResult.failure("Apenas um administrador ativo pode salvar aeronaves.");
            }
            long hangarId = DatabaseUtils.longForQuery(
                    db, "SELECT hangar_id FROM administrador WHERE usuario_id = ?",
                    new String[]{String.valueOf(userId)}
            );
            ContentValues values = new ContentValues();
            values.put("hangar_id", hangarId);
            values.put("matricula", registration.trim().toUpperCase(Locale.ROOT));
            values.put("modelo", model.trim());
            values.put("fabricante", manufacturer.trim());
            values.put("manual_uri", manualUri.trim());
            values.put("foto_uri", trimmedOrNull(photoUri));
            values.put("ano_fabricacao", parsedYear);
            values.put("tipo_motor", engineType);
            values.put("tipo_combustivel", fuelType);
            values.put("horas_motor", parsedHours);
            values.put("limite_horas_motor", parsedLimit);
            if (qualificationId != null) {
                values.put("habilitacao_exigida_id", qualificationId > 0 ? qualificationId : null);
            }
            if (aircraftId > 0) {
                values.remove("hangar_id");
                values.remove("horas_motor");
                values.put("atualizado_em", LocalDateTime.now().toString());
                int changed = db.update("aeronave", values, "id = ? AND ativa = 1 AND hangar_id = ?",
                        new String[]{String.valueOf(aircraftId), String.valueOf(hangarId)});
                return changed == 1 ? OperationResult.success("Aeronave atualizada.")
                        : OperationResult.failure("Aeronave indisponível para edição neste hangar.");
            }
            values.put("criado_por_usuario_id", userId);
            db.insertOrThrow("aeronave", null, values);
            return OperationResult.success("Aeronave cadastrada com sucesso.");
        } catch (NumberFormatException exception) {
            return OperationResult.failure("Ano de fabricação inválido.");
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        }
    }

    public OperationResult changeAircraftStatus(long aircraftId, long authorId, String previous,
                                                 String next, String reason, String type,
                                                 Long mechanicId, String returnDate) {
        if (!"ATIVA".equals(next) && !"EM_MANUTENCAO".equals(next) && !"INDISPONIVEL".equals(next)) {
            return OperationResult.failure("Selecione um status válido.");
        }
        if (next.equals(previous)) return OperationResult.failure("Escolha um status diferente do atual.");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!Access.canManageMaintenance(db, authorId)) {
                return OperationResult.failure("Seu perfil não pode alterar o status.");
            }
            try (Cursor cursor = db.rawQuery("SELECT status FROM aeronave WHERE id = ? AND ativa = 1",
                    new String[]{String.valueOf(aircraftId)})) {
                if (!cursor.moveToFirst() || !cursor.getString(0).equals(previous)) {
                    return OperationResult.failure("O cadastro ou status mudou. Reabra a tela.");
                }
            }
            if ("EM_MANUTENCAO".equals(previous) && openMaintenanceCount(db, aircraftId) > 0) {
                return OperationResult.failure("Conclua as manutenções abertas antes de mudar o status.");
            }
            ContentValues history = new ContentValues();
            history.put("aeronave_id", aircraftId);
            history.put("status_anterior", previous);
            history.put("status_novo", next);
            history.put("alterado_por_usuario_id", authorId);
            if ("EM_MANUTENCAO".equals(next)) {
                require(reason, "Informe o motivo da manutenção.");
                if (mechanicId == null || !Access.hasProfile(db, mechanicId, "MECANICO")) {
                    return OperationResult.failure("Selecione um mecânico ativo.");
                }
                history.put("motivo", reason.trim());
                history.put("tipo_manutencao", type);
                history.put("mecanico_id", mechanicId);
            } else if ("INDISPONIVEL".equals(next)) {
                require(reason, "Informe o motivo da indisponibilidade.");
                require(returnDate, "Informe a previsão de retorno.");
                history.put("motivo", reason.trim());
                history.put("data_retorno", LocalDate.parse(returnDate.trim()).toString());
            }
            db.insertOrThrow("status_aeronave_historico", null, history);
            db.setTransactionSuccessful();
            return OperationResult.success("Status atualizado e registrado no histórico.");
        } catch (DateTimeParseException e) {
            return OperationResult.failure("Previsão de retorno inválida. Use AAAA-MM-DD.");
        } catch (IllegalArgumentException e) {
            return OperationResult.failure(e.getMessage());
        } catch (SQLiteException e) {
            return OperationResult.failure(friendlyDatabaseMessage(e));
        } finally {
            db.endTransaction();
        }
    }

    private long openMaintenanceCount(SQLiteDatabase db, long aircraftId) {
        return DatabaseUtils.longForQuery(db, "SELECT count(*) FROM manutencao WHERE aeronave_id = ? "
                        + "AND situacao IN ('REGISTRADA','EM_EXECUCAO')",
                new String[]{String.valueOf(aircraftId)});
    }

    public List<AircraftStatusChange> listAircraftHistory(long aircraftId) {
        List<AircraftStatusChange> items = new ArrayList<>();
        String sql = "SELECT h.status_anterior, h.status_novo, u.nome_completo, h.alterado_em, "
                + "h.motivo, h.data_retorno FROM status_aeronave_historico h "
                + "JOIN usuario u ON u.id = h.alterado_por_usuario_id "
                + "WHERE h.aeronave_id = ? ORDER BY h.id DESC";
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(aircraftId)})) {
            while (c.moveToNext()) {
                items.add(new AircraftStatusChange(c.getString(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getString(5)));
            }
        }
        return items;
    }

    public List<ScheduleItem> listSchedules() {
        List<ScheduleItem> items = new ArrayList<>();
        String sql = "SELECT ag.id, ag.piloto_id, ae.matricula || ' — ' || ae.modelo, "
                + "u.nome_completo, ag.data_hora_inicio, ag.data_hora_fim, "
                + "coalesce(ag.finalidade, ''), coalesce(ag.origem, ''), "
                + "coalesce(ag.destino, ''), ag.status, "
                + "(SELECT count(*) FROM agendamento_passageiro ap WHERE ap.agendamento_id = ag.id) "
                + "FROM agendamento ag "
                + "JOIN aeronave ae ON ae.id = ag.aeronave_id "
                + "JOIN usuario u ON u.id = ag.piloto_id "
                + "ORDER BY datetime(ag.data_hora_inicio) DESC";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new ScheduleItem(
                        cursor.getLong(0), cursor.getLong(1), cursor.getString(2),
                        cursor.getString(3), cursor.getString(4), cursor.getString(5),
                        cursor.getString(6), cursor.getString(7), cursor.getString(8),
                        cursor.getString(9), cursor.getInt(10)
                ));
            }
        }
        return items;
    }

    public OperationResult createSchedule(long authorId, long aircraftId, long pilotId, String start,
                                          String end, String purpose, String origin, String destination,
                                          String passengers) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!Access.hasProfile(db, authorId, "ADMINISTRADOR")
                    && (authorId != pilotId || !Access.hasProfile(db, authorId, "PILOTO"))) {
                return OperationResult.failure("Seu perfil não pode criar este agendamento.");
            }
            LocalDateTime parsedStart = parseDateTime(start, "Data/hora inicial inválida.");
            LocalDateTime parsedEnd = parseDateTime(end, "Data/hora final inválida.");
            if (!parsedEnd.isAfter(parsedStart)) {
                return OperationResult.failure("O término deve ser posterior ao início.");
            }
            ContentValues values = new ContentValues();
            values.put("aeronave_id", aircraftId);
            values.put("piloto_id", pilotId);
            values.put("data_hora_inicio", parsedStart.format(INPUT_DATE_TIME) + ":00");
            values.put("data_hora_fim", parsedEnd.format(INPUT_DATE_TIME) + ":00");
            values.put("finalidade", trimmedOrNull(purpose));
            values.put("origem", trimmedOrNull(origin));
            values.put("destino", trimmedOrNull(destination));
            long scheduleId = db.insertOrThrow("agendamento", null, values);
            for (String line : (passengers == null ? "" : passengers).split("\\R")) {
                String name = line.trim();
                if (name.isEmpty()) continue;
                if (name.length() < 3) throw new IllegalArgumentException("Informe o nome completo dos passageiros.");
                ContentValues passenger = new ContentValues();
                passenger.put("agendamento_id", scheduleId);
                passenger.put("nome_completo", name);
                db.insertOrThrow("agendamento_passageiro", null, passenger);
            }
            db.setTransactionSuccessful();
            return OperationResult.success("Agendamento criado com sucesso.");
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        }
        finally {
            db.endTransaction();
        }
    }

    public OperationResult cancelSchedule(long scheduleId, long userId, String profile) {
        SQLiteDatabase db = helper.getWritableDatabase();
        if (!Access.hasProfile(db, userId, profile)) return OperationResult.failure("Conta sem permissão.");
        String where = "id = ? AND status = 'ATIVO'";
        List<String> arguments = new ArrayList<>();
        arguments.add(String.valueOf(scheduleId));
        if ("PILOTO".equals(profile)) {
            where += " AND piloto_id = ?";
            arguments.add(String.valueOf(userId));
        } else if (!"ADMINISTRADOR".equals(profile)) {
            return OperationResult.failure("Seu perfil não pode cancelar agendamentos.");
        }
        ContentValues values = new ContentValues();
        values.put("status", "CANCELADO");
        int updated = db.update("agendamento", values, where, arguments.toArray(new String[0]));
        return updated == 1
                ? OperationResult.success("Agendamento cancelado.")
                : OperationResult.failure("Agendamento não encontrado ou já encerrado.");
    }

    public List<MaintenanceItem> listMaintenance() {
        List<MaintenanceItem> items = new ArrayList<>();
        String sql = "SELECT m.id, ae.matricula || ' — ' || ae.modelo, u.nome_completo, "
                + "m.tipo_manutencao, m.data_manutencao, m.possivel_falha, "
                + "coalesce(m.descricao_servico, ''), m.situacao FROM manutencao m "
                + "JOIN aeronave ae ON ae.id = m.aeronave_id "
                + "JOIN usuario u ON u.id = m.mecanico_id "
                + "ORDER BY date(m.data_manutencao) DESC, m.id DESC";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new MaintenanceItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getString(4), cursor.getString(5),
                        cursor.getString(6), cursor.getString(7)
                ));
            }
        }
        return items;
    }

    public OperationResult createMaintenance(long aircraftId, long mechanicId, long authorUserId,
                                             String type, String date, String issue,
                                             String description) {
        try {
            require(issue, "Informe a possível falha ou motivo.");
            LocalDate maintenanceDate = LocalDate.parse(date.trim());
            if (maintenanceDate.isAfter(LocalDate.now())) {
                return OperationResult.failure("A data da manutenção não pode ser futura.");
            }
            SQLiteDatabase db = helper.getWritableDatabase();
            db.beginTransaction();
            try {
                if (!Access.canManageMaintenance(db, authorUserId)
                        || !Access.hasProfile(db, mechanicId, "MECANICO")
                        || (Access.hasProfile(db, authorUserId, "MECANICO") && mechanicId != authorUserId)) {
                    return OperationResult.failure("Verifique sua permissão e o mecânico responsável.");
                }
                String currentStatus = DatabaseUtils.stringForQuery(
                        db, "SELECT status FROM aeronave WHERE id = ? AND ativa = 1",
                        new String[]{String.valueOf(aircraftId)}
                );
                if (!"EM_MANUTENCAO".equals(currentStatus)) {
                    ContentValues history = new ContentValues();
                    history.put("aeronave_id", aircraftId);
                    history.put("status_anterior", currentStatus);
                    history.put("status_novo", "EM_MANUTENCAO");
                    history.put("motivo", issue.trim());
                    history.put("tipo_manutencao", type);
                    history.put("mecanico_id", mechanicId);
                    history.put("alterado_por_usuario_id", authorUserId);
                    db.insertOrThrow("status_aeronave_historico", null, history);
                }
                ContentValues values = new ContentValues();
                values.put("aeronave_id", aircraftId);
                values.put("mecanico_id", mechanicId);
                values.put("registrada_por_usuario_id", authorUserId);
                values.put("tipo_manutencao", type);
                values.put("data_manutencao", maintenanceDate.toString());
                values.put("possivel_falha", issue.trim());
                values.put("descricao_servico", trimmedOrNull(description));
                db.insertOrThrow("manutencao", null, values);
                db.setTransactionSuccessful();
                return OperationResult.success("Manutenção registrada e aeronave bloqueada para uso.");
            } finally {
                db.endTransaction();
            }
        } catch (DateTimeParseException exception) {
            return OperationResult.failure("Data inválida. Use AAAA-MM-DD.");
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        }
    }

    public OperationResult advanceMaintenance(long maintenanceId, long userId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try (Cursor cursor = db.rawQuery(
                "SELECT aeronave_id, situacao FROM manutencao WHERE id = ?",
                new String[]{String.valueOf(maintenanceId)}
        )) {
            if (!Access.canManageMaintenance(db, userId)) {
                return OperationResult.failure("Seu perfil não pode avançar manutenções.");
            }
            if (!cursor.moveToFirst()) {
                return OperationResult.failure("Manutenção não encontrada.");
            }
            long aircraftId = cursor.getLong(0);
            String current = cursor.getString(1);
            ContentValues values = new ContentValues();
            if ("REGISTRADA".equals(current)) {
                values.put("situacao", "EM_EXECUCAO");
                db.update("manutencao", values, "id = ?", new String[]{String.valueOf(maintenanceId)});
                db.setTransactionSuccessful();
                return OperationResult.success("Manutenção iniciada.");
            }
            if ("EM_EXECUCAO".equals(current)) {
                values.put("situacao", "CONCLUIDA");
                values.put("concluida_em", LocalDateTime.now().format(INPUT_DATE_TIME) + ":00");
                db.update("manutencao", values, "id = ?", new String[]{String.valueOf(maintenanceId)});
                long otherOpen = openMaintenanceCount(db, aircraftId);
                if (otherOpen == 0) {
                    ContentValues history = new ContentValues();
                    history.put("aeronave_id", aircraftId);
                    history.put("status_anterior", "EM_MANUTENCAO");
                    history.put("status_novo", "ATIVA");
                    history.put("motivo", "Manutenção concluída");
                    history.put("alterado_por_usuario_id", userId);
                    db.insertOrThrow("status_aeronave_historico", null, history);
                }
                db.setTransactionSuccessful();
                return OperationResult.success("Manutenção concluída.");
            }
            return OperationResult.failure("Esta manutenção já foi encerrada.");
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        } finally {
            db.endTransaction();
        }
    }

    public List<FlightItem> listFlights() {
        List<FlightItem> items = new ArrayList<>();
        String sql = "SELECT r.id, a.matricula || ' — ' || a.modelo, u.nome_completo, "
                + "r.data_hora_inicio, r.data_hora_fim, r.horas_motor_adicionadas, r.status "
                + "FROM registro_voo r JOIN aeronave a ON a.id = r.aeronave_id "
                + "JOIN usuario u ON u.id = r.piloto_id "
                + "ORDER BY datetime(r.data_hora_inicio) DESC";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new FlightItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getString(4), cursor.getDouble(5),
                        cursor.getString(6)
                ));
            }
        }
        return items;
    }

    public OperationResult createFlight(long authorId, long aircraftId, long pilotId, String start, String end,
                                        String engineHours) {
        return saveFlight(authorId, aircraftId, pilotId, null, start, end, engineHours);
    }

    public OperationResult completeSchedule(long authorId, long scheduleId, String start, String end,
                                            String engineHours) {
        return saveFlight(authorId, -1, -1, scheduleId, start, end, engineHours);
    }

    private OperationResult saveFlight(long authorId, long aircraftId, long pilotId, Long scheduleId,
                                       String start, String end, String engineHours) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (scheduleId != null) {
                try (Cursor schedule = db.rawQuery(
                        "SELECT aeronave_id, piloto_id FROM agendamento WHERE id = ? AND status = 'ATIVO' "
                                + "AND datetime(data_hora_inicio) <= datetime(?)",
                        new String[]{scheduleId.toString(), LocalDateTime.now().format(INPUT_DATE_TIME) + ":59"})) {
                    if (!schedule.moveToFirst()) {
                        return OperationResult.failure("Agendamento futuro, encerrado ou não encontrado.");
                    }
                    aircraftId = schedule.getLong(0);
                    pilotId = schedule.getLong(1);
                }
            }
            if (!Access.hasProfile(db, authorId, "ADMINISTRADOR")
                    && (authorId != pilotId || !Access.hasProfile(db, authorId, "PILOTO"))) {
                return OperationResult.failure("Seu perfil não pode registrar este voo.");
            }
            LocalDateTime parsedStart = parseDateTime(start, "Data/hora inicial inválida.");
            LocalDateTime parsedEnd = parseDateTime(end, "Data/hora final inválida.");
            if (!parsedEnd.isAfter(parsedStart)) {
                return OperationResult.failure("O término deve ser posterior ao início.");
            }
            if (parsedEnd.isAfter(LocalDateTime.now())) {
                return OperationResult.failure("O voo concluído não pode terminar no futuro.");
            }
            double parsedHours = parsePositive(engineHours, "Horas adicionadas inválidas.");
            String startTime = parsedStart.format(INPUT_DATE_TIME) + ":00";
            String endTime = parsedEnd.format(INPUT_DATE_TIME) + ":00";
            if (DatabaseUtils.longForQuery(db, "SELECT EXISTS(SELECT 1 FROM registro_voo "
                    + "WHERE status = 'CONCLUIDO' AND (aeronave_id = ? OR piloto_id = ?) "
                    + "AND datetime(data_hora_inicio) < datetime(?) "
                    + "AND datetime(data_hora_fim) > datetime(?))",
                    new String[]{String.valueOf(aircraftId), String.valueOf(pilotId), endTime, startTime}) == 1) {
                return OperationResult.failure("Já existe um voo da aeronave ou do piloto nesse período.");
            }
            ContentValues values = new ContentValues();
            values.put("aeronave_id", aircraftId);
            values.put("piloto_id", pilotId);
            values.put("agendamento_id", scheduleId);
            values.put("data_hora_inicio", startTime);
            values.put("data_hora_fim", endTime);
            values.put("horas_motor_adicionadas", parsedHours);
            values.put("status", "CONCLUIDO");
            db.insertOrThrow("registro_voo", null, values);
            if (scheduleId != null) {
                db.execSQL("UPDATE agendamento SET status = 'CONCLUIDO' WHERE id = ?", new Object[]{scheduleId});
            }
            db.setTransactionSuccessful();
            return OperationResult.success(scheduleId == null
                    ? "Voo registrado e horas do motor atualizadas."
                    : "Agendamento concluído. Voo e horas do motor registrados.");
        } catch (IllegalArgumentException exception) {
            return OperationResult.failure(exception.getMessage());
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        } finally {
            db.endTransaction();
        }
    }

    public List<AlertItem> listAlerts() {
        List<AlertItem> items = new ArrayList<>();
        String sql = "SELECT al.id, a.matricula || ' — ' || a.modelo, al.nivel, "
                + "al.percentual_atingido, al.horas_restantes, al.gerado_em "
                + "FROM alerta_horas_voo al JOIN aeronave a ON a.id = al.aeronave_id "
                + "ORDER BY al.id DESC";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new AlertItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getDouble(3), cursor.getDouble(4), cursor.getString(5)
                ));
            }
        }
        return items;
    }

    public List<DocumentItem> listDocuments() {
        List<DocumentItem> items = new ArrayList<>();
        String sql = "SELECT d.id, a.matricula || ' — ' || a.modelo, d.nome_original, "
                + "d.arquivo_uri, d.mime_type, d.tamanho_bytes, d.status, d.motivo_validacao "
                + "FROM documento_aeronave d JOIN aeronave a ON a.id = d.aeronave_id "
                + "ORDER BY d.id DESC";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                items.add(new DocumentItem(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getString(4), cursor.getLong(5),
                        cursor.getString(6), cursor.getString(7)
                ));
            }
        }
        return items;
    }

    public OperationResult addDocument(long aircraftId, long administratorId, String name,
                                       String uri, String mimeType, long size) {
        if (!Access.hasProfile(helper.getReadableDatabase(), administratorId, "ADMINISTRADOR")) {
            return OperationResult.failure("Apenas administradores ativos podem anexar documentos.");
        }
        if (name == null || name.trim().isEmpty() || uri == null || uri.trim().isEmpty()) {
            return OperationResult.failure("Selecione um arquivo.");
        }
        String format;
        if ("application/pdf".equals(mimeType)) format = "PDF";
        else if ("image/jpeg".equals(mimeType)) format = "JPG";
        else if ("image/png".equals(mimeType)) format = "PNG";
        else return OperationResult.failure("Use apenas PDF, JPG ou PNG.");
        if (size < 1 || size > 52_428_800L) {
            return OperationResult.failure("O arquivo deve ter entre 1 byte e 50 MB.");
        }
        try {
            ContentValues values = new ContentValues();
            values.put("aeronave_id", aircraftId);
            values.put("administrador_id", administratorId);
            values.put("nome_original", name.trim());
            values.put("arquivo_uri", uri.trim());
            values.put("formato", format);
            values.put("mime_type", mimeType);
            values.put("tamanho_bytes", size);
            helper.getWritableDatabase().insertOrThrow("documento_aeronave", null, values);
            return OperationResult.success("Documento adicionado e aguardando validação.");
        } catch (SQLiteException exception) {
            return OperationResult.failure(friendlyDatabaseMessage(exception));
        }
    }

    public OperationResult validateDocument(long adminId, long documentId, boolean valid, String reason) {
        SQLiteDatabase db = helper.getWritableDatabase();
        if (!Access.hasProfile(db, adminId, "ADMINISTRADOR")) {
            return OperationResult.failure("Apenas administradores ativos podem analisar documentos.");
        }
        if (!valid && trimmedOrNull(reason) == null) {
            return OperationResult.failure("Informe o motivo da rejeição.");
        }
        ContentValues values = new ContentValues();
        values.put("status", valid ? "VALIDO" : "INVALIDO");
        values.put("validado_em", LocalDateTime.now().format(INPUT_DATE_TIME) + ":00");
        values.put("motivo_validacao", valid ? null : reason.trim());
        int updated = db.update(
                "documento_aeronave", values, "id = ? AND status = 'PENDENTE'",
                new String[]{String.valueOf(documentId)}
        );
        return updated == 1
                ? OperationResult.success(valid ? "Documento validado." : "Documento rejeitado.")
                : OperationResult.failure("Documento já analisado ou não encontrado.");
    }

    private List<OptionItem> queryOptions(String sql, String[] args) {
        List<OptionItem> options = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, args)) {
            while (cursor.moveToNext()) {
                options.add(new OptionItem(cursor.getLong(0), cursor.getString(1)));
            }
        }
        return options;
    }

    private LocalDateTime parseDateTime(String value, String message) {
        require(value, message);
        try {
            return LocalDateTime.parse(value.trim(), INPUT_DATE_TIME);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(message + " Use AAAA-MM-DD HH:MM.");
        }
    }

    private double parseNonNegative(String value, String message) {
        require(value, message);
        try {
            double parsed = Double.parseDouble(value.trim().replace(',', '.'));
            if (!Double.isFinite(parsed) || parsed < 0) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(message);
        }
    }

    private double parsePositive(String value, String message) {
        double parsed = parseNonNegative(value, message);
        if (parsed <= 0) throw new IllegalArgumentException(message);
        return parsed;
    }

    private void require(String value, String message) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(message);
    }

    private String trimmedOrNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String friendlyDatabaseMessage(SQLiteException exception) {
        String message = exception.getMessage() == null ? "" : exception.getMessage();
        if (message.contains("aeronave.matricula")) return "Esta matrícula já está cadastrada.";
        if (message.contains("Horario indisponivel")) return "A aeronave já está ocupada nesse período.";
        if (message.contains("Piloto indisponivel")) return "O piloto já tem outro agendamento nesse período.";
        if (message.contains("Piloto sem habilitacao")) return "O piloto não tem a habilitação exigida pela aeronave.";
        if (message.contains("Aeronave nao disponivel")) return "A aeronave não está disponível para agendamento.";
        if (message.contains("Licenca do piloto")) return "A licença do piloto está inválida ou vencida.";
        if (message.contains("CHECK constraint")) return "Revise os dados informados; há um valor inválido.";
        return "Não foi possível concluir a operação: " + message;
    }
}
