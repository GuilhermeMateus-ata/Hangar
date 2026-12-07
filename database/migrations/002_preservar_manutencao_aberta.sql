CREATE INDEX idx_manutencao_aeronave_situacao ON manutencao(aeronave_id, situacao);

CREATE TRIGGER trg_status_preservar_manutencao_aberta
BEFORE INSERT ON status_aeronave_historico
WHEN NEW.status_anterior = 'EM_MANUTENCAO' AND NEW.status_novo <> 'EM_MANUTENCAO'
AND EXISTS (
    SELECT 1 FROM manutencao
    WHERE aeronave_id = NEW.aeronave_id AND situacao IN ('REGISTRADA', 'EM_EXECUCAO')
)
BEGIN
    SELECT RAISE(ABORT, 'Manutencao em aberto');
END;

CREATE TRIGGER trg_piloto_cpf_global_update
BEFORE UPDATE OF cpf_documento ON piloto
WHEN EXISTS (SELECT 1 FROM mecanico WHERE cpf = NEW.cpf_documento)
BEGIN
    SELECT RAISE(ABORT, 'CPF ja cadastrado em outro perfil');
END;

CREATE TRIGGER trg_mecanico_cpf_global_update
BEFORE UPDATE OF cpf ON mecanico
WHEN EXISTS (SELECT 1 FROM piloto WHERE cpf_documento = NEW.cpf)
BEGIN
    SELECT RAISE(ABORT, 'CPF ja cadastrado em outro perfil');
END;
