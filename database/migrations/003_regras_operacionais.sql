BEGIN IMMEDIATE;

ALTER TABLE aeronave ADD COLUMN habilitacao_exigida_id INTEGER
    REFERENCES tipo_habilitacao_aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT;

CREATE TRIGGER trg_agendamento_piloto_insert
BEFORE INSERT ON agendamento
WHEN NEW.status = 'ATIVO' AND EXISTS (
    SELECT 1 FROM agendamento
    WHERE status = 'ATIVO' AND piloto_id = NEW.piloto_id
      AND aeronave_id <> NEW.aeronave_id
      AND datetime(data_hora_inicio) < datetime(NEW.data_hora_fim)
      AND datetime(data_hora_fim) > datetime(NEW.data_hora_inicio)
)
BEGIN
    SELECT RAISE(ABORT, 'Piloto indisponivel no horario');
END;

CREATE TRIGGER trg_agendamento_habilitacao_insert
BEFORE INSERT ON agendamento
WHEN NEW.status = 'ATIVO' AND EXISTS (
    SELECT 1 FROM aeronave a
    WHERE a.id = NEW.aeronave_id AND a.habilitacao_exigida_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM piloto_habilitacao ph
          WHERE ph.piloto_id = NEW.piloto_id AND ph.tipo_habilitacao_id = a.habilitacao_exigida_id
      )
)
BEGIN
    SELECT RAISE(ABORT, 'Piloto sem habilitacao exigida');
END;

CREATE TRIGGER trg_agendamento_habilitacao_update
BEFORE UPDATE OF aeronave_id, piloto_id, status ON agendamento
WHEN NEW.status = 'ATIVO' AND EXISTS (
    SELECT 1 FROM aeronave a
    WHERE a.id = NEW.aeronave_id AND a.habilitacao_exigida_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM piloto_habilitacao ph
          WHERE ph.piloto_id = NEW.piloto_id AND ph.tipo_habilitacao_id = a.habilitacao_exigida_id
      )
)
BEGIN
    SELECT RAISE(ABORT, 'Piloto sem habilitacao exigida');
END;

CREATE TRIGGER trg_agendamento_piloto_update
BEFORE UPDATE OF aeronave_id, piloto_id, data_hora_inicio, data_hora_fim, status ON agendamento
WHEN NEW.status = 'ATIVO' AND EXISTS (
    SELECT 1 FROM agendamento
    WHERE id <> OLD.id AND status = 'ATIVO' AND piloto_id = NEW.piloto_id
      AND aeronave_id <> NEW.aeronave_id
      AND datetime(data_hora_inicio) < datetime(NEW.data_hora_fim)
      AND datetime(data_hora_fim) > datetime(NEW.data_hora_inicio)
)
BEGIN
    SELECT RAISE(ABORT, 'Piloto indisponivel no horario');
END;

CREATE TRIGGER trg_aeronave_alertas_no_cadastro
AFTER INSERT ON aeronave
WHEN NEW.horas_motor >= NEW.limite_horas_motor * 0.90
BEGIN
    UPDATE aeronave SET horas_motor = NEW.horas_motor WHERE id = NEW.id;
END;

CREATE TRIGGER trg_voo_preservar_conclusao
BEFORE UPDATE OF status ON registro_voo
WHEN OLD.status = 'CONCLUIDO' AND NEW.status <> OLD.status
BEGIN
    SELECT RAISE(ABORT, 'Registro de voo concluido e imutavel');
END;


UPDATE aeronave SET horas_motor = horas_motor
WHERE horas_motor >= limite_horas_motor * 0.90;

INSERT OR IGNORE INTO schema_migrations (versao, nome)
VALUES (2, 'preservar_manutencao_aberta'), (3, 'regras_operacionais');

COMMIT;
