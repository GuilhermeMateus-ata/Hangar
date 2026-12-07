PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA busy_timeout = 5000;

BEGIN IMMEDIATE;

CREATE TABLE IF NOT EXISTS schema_migrations (
    versao INTEGER PRIMARY KEY,
    nome TEXT NOT NULL,
    aplicada_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
);

CREATE TABLE hangar (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nome TEXT NOT NULL COLLATE NOCASE,
    localizacao TEXT,
    ativo INTEGER NOT NULL DEFAULT 1 CHECK (ativo IN (0, 1)),
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    UNIQUE (nome, localizacao)
);

CREATE TABLE usuario (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nome_completo TEXT NOT NULL CHECK (length(trim(nome_completo)) >= 3),
    email TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK (instr(email, '@') > 1),
    nome_usuario TEXT COLLATE NOCASE UNIQUE,
    senha_hash TEXT NOT NULL CHECK (length(senha_hash) >= 60),
    telefone TEXT NOT NULL UNIQUE CHECK (length(trim(telefone)) >= 8),
    perfil TEXT NOT NULL CHECK (perfil IN ('ADMINISTRADOR', 'PILOTO', 'MECANICO')),
    conta_bloqueada INTEGER NOT NULL DEFAULT 0 CHECK (conta_bloqueada IN (0, 1)),
    tentativas_login INTEGER NOT NULL DEFAULT 0 CHECK (tentativas_login BETWEEN 0 AND 3),
    bloqueado_ate TEXT,
    mfa_obrigatorio INTEGER NOT NULL DEFAULT 0 CHECK (mfa_obrigatorio IN (0, 1)),
    mfa_segredo_criptografado BLOB,
    mfa_confirmado_em TEXT,
    ativo INTEGER NOT NULL DEFAULT 1 CHECK (ativo IN (0, 1)),
    token_versao INTEGER NOT NULL DEFAULT 1 CHECK (token_versao >= 1),
    ultimo_login_em TEXT,
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (
        (perfil IN ('ADMINISTRADOR', 'MECANICO') AND mfa_obrigatorio = 1)
        OR (perfil = 'PILOTO')
    )
);

CREATE TABLE administrador (
    usuario_id INTEGER PRIMARY KEY,
    hangar_id INTEGER NOT NULL,
    administrador_master INTEGER NOT NULL DEFAULT 0 CHECK (administrador_master IN (0, 1)),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (hangar_id) REFERENCES hangar(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE piloto (
    usuario_id INTEGER PRIMARY KEY,
    cpf_documento TEXT NOT NULL UNIQUE,
    data_nascimento TEXT NOT NULL CHECK (date(data_nascimento) IS NOT NULL),
    licenca_piloto TEXT NOT NULL COLLATE NOCASE UNIQUE,
    categoria_licenca TEXT NOT NULL COLLATE NOCASE,
    validade_licenca TEXT CHECK (validade_licenca IS NULL OR date(validade_licenca) IS NOT NULL),
    horas_voo NUMERIC NOT NULL DEFAULT 0 CHECK (horas_voo >= 0),
    licenca_valida INTEGER NOT NULL DEFAULT 1 CHECK (licenca_valida IN (0, 1)),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE mecanico (
    usuario_id INTEGER PRIMARY KEY,
    cpf TEXT NOT NULL UNIQUE,
    crea_anac TEXT NOT NULL COLLATE NOCASE UNIQUE,
    certificado_anac_uri TEXT NOT NULL,
    validade_certificado TEXT CHECK (validade_certificado IS NULL OR date(validade_certificado) IS NOT NULL),
    anos_experiencia INTEGER CHECK (anos_experiencia IS NULL OR anos_experiencia >= 0),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE tipo_habilitacao_aeronave (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    codigo TEXT NOT NULL COLLATE NOCASE UNIQUE,
    descricao TEXT NOT NULL
);

CREATE TABLE piloto_habilitacao (
    piloto_id INTEGER NOT NULL,
    tipo_habilitacao_id INTEGER NOT NULL,
    PRIMARY KEY (piloto_id, tipo_habilitacao_id),
    FOREIGN KEY (piloto_id) REFERENCES piloto(usuario_id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (tipo_habilitacao_id) REFERENCES tipo_habilitacao_aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE mecanico_especializacao (
    mecanico_id INTEGER NOT NULL,
    especializacao TEXT NOT NULL COLLATE NOCASE CHECK (length(trim(especializacao)) >= 2),
    PRIMARY KEY (mecanico_id, especializacao),
    FOREIGN KEY (mecanico_id) REFERENCES mecanico(usuario_id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE aeronave (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    hangar_id INTEGER NOT NULL,
    matricula TEXT NOT NULL COLLATE NOCASE UNIQUE
        CHECK (length(trim(matricula)) BETWEEN 5 AND 10 AND matricula = upper(trim(matricula))),
    modelo TEXT NOT NULL,
    fabricante TEXT NOT NULL,
    manual_uri TEXT NOT NULL,
    foto_uri TEXT,
    ano_fabricacao INTEGER NOT NULL CHECK (ano_fabricacao BETWEEN 1900 AND 2100),
    tipo_motor TEXT NOT NULL CHECK (tipo_motor IN ('TURBOJATO', 'TURBOELICE', 'PISTAO', 'TURBOFAN')),
    tipo_combustivel TEXT NOT NULL CHECK (tipo_combustivel IN ('QAV', 'AVGAS')),
    status TEXT NOT NULL DEFAULT 'ATIVA' CHECK (status IN ('ATIVA', 'EM_MANUTENCAO', 'INDISPONIVEL')),
    horas_motor NUMERIC NOT NULL DEFAULT 0 CHECK (horas_motor >= 0),
    limite_horas_motor NUMERIC NOT NULL CHECK (limite_horas_motor > 0),
    ciclo_motor INTEGER NOT NULL DEFAULT 1 CHECK (ciclo_motor >= 1),
    ativa INTEGER NOT NULL DEFAULT 1 CHECK (ativa IN (0, 1)),
    criado_por_usuario_id INTEGER NOT NULL,
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (hangar_id) REFERENCES hangar(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (criado_por_usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE aeronave_piloto (
    aeronave_id INTEGER NOT NULL,
    piloto_id INTEGER NOT NULL,
    responsavel INTEGER NOT NULL DEFAULT 0 CHECK (responsavel IN (0, 1)),
    atribuido_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    removido_em TEXT,
    PRIMARY KEY (aeronave_id, piloto_id),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (piloto_id) REFERENCES piloto(usuario_id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE status_aeronave_historico (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    status_anterior TEXT NOT NULL CHECK (status_anterior IN ('ATIVA', 'EM_MANUTENCAO', 'INDISPONIVEL')),
    status_novo TEXT NOT NULL CHECK (status_novo IN ('ATIVA', 'EM_MANUTENCAO', 'INDISPONIVEL')),
    motivo TEXT,
    tipo_manutencao TEXT CHECK (tipo_manutencao IS NULL OR tipo_manutencao IN ('PREVENTIVA', 'CORRETIVA', 'PREDITIVA')),
    mecanico_id INTEGER,
    data_retorno TEXT CHECK (data_retorno IS NULL OR date(data_retorno) IS NOT NULL),
    alterado_por_usuario_id INTEGER NOT NULL,
    alterado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (status_anterior <> status_novo),
    CHECK (
        (status_novo = 'EM_MANUTENCAO' AND length(trim(motivo)) > 0 AND tipo_manutencao IS NOT NULL AND mecanico_id IS NOT NULL AND data_retorno IS NULL)
        OR (status_novo = 'INDISPONIVEL' AND length(trim(motivo)) > 0 AND data_retorno IS NOT NULL AND tipo_manutencao IS NULL AND mecanico_id IS NULL)
        OR (status_novo = 'ATIVA' AND tipo_manutencao IS NULL AND mecanico_id IS NULL AND data_retorno IS NULL)
    ),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (mecanico_id) REFERENCES mecanico(usuario_id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (alterado_por_usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE manutencao (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    mecanico_id INTEGER NOT NULL,
    registrada_por_usuario_id INTEGER NOT NULL,
    tipo_manutencao TEXT NOT NULL CHECK (tipo_manutencao IN ('PREVENTIVA', 'CORRETIVA', 'PREDITIVA')),
    data_manutencao TEXT NOT NULL CHECK (date(data_manutencao) IS NOT NULL),
    possivel_falha TEXT NOT NULL CHECK (length(trim(possivel_falha)) > 0),
    descricao_servico TEXT,
    situacao TEXT NOT NULL DEFAULT 'REGISTRADA' CHECK (situacao IN ('REGISTRADA', 'EM_EXECUCAO', 'CONCLUIDA', 'CANCELADA')),
    observacoes TEXT,
    registrada_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    concluida_em TEXT,
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (mecanico_id) REFERENCES mecanico(usuario_id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (registrada_por_usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE agendamento (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    piloto_id INTEGER NOT NULL,
    data_hora_inicio TEXT NOT NULL CHECK (datetime(data_hora_inicio) IS NOT NULL),
    data_hora_fim TEXT NOT NULL CHECK (datetime(data_hora_fim) IS NOT NULL),
    finalidade TEXT,
    origem TEXT,
    destino TEXT,
    status TEXT NOT NULL DEFAULT 'ATIVO' CHECK (status IN ('ATIVO', 'CANCELADO', 'CONCLUIDO')),
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (datetime(data_hora_fim) > datetime(data_hora_inicio)),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (piloto_id) REFERENCES piloto(usuario_id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE agendamento_passageiro (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    agendamento_id INTEGER NOT NULL,
    nome_completo TEXT NOT NULL CHECK (length(trim(nome_completo)) >= 3),
    documento_identificacao TEXT,
    FOREIGN KEY (agendamento_id) REFERENCES agendamento(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE registro_voo (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    piloto_id INTEGER NOT NULL,
    agendamento_id INTEGER,
    data_hora_inicio TEXT NOT NULL CHECK (datetime(data_hora_inicio) IS NOT NULL),
    data_hora_fim TEXT NOT NULL CHECK (datetime(data_hora_fim) IS NOT NULL),
    horas_motor_adicionadas NUMERIC NOT NULL CHECK (horas_motor_adicionadas > 0),
    status TEXT NOT NULL DEFAULT 'CONCLUIDO' CHECK (status IN ('PLANEJADO', 'CONCLUIDO', 'CANCELADO')),
    registrado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK (datetime(data_hora_fim) > datetime(data_hora_inicio)),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (piloto_id) REFERENCES piloto(usuario_id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (agendamento_id) REFERENCES agendamento(id) ON UPDATE CASCADE ON DELETE SET NULL
);

CREATE TABLE alerta_horas_voo (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    ciclo_motor INTEGER NOT NULL CHECK (ciclo_motor >= 1),
    nivel TEXT NOT NULL CHECK (nivel IN ('AMARELO', 'LARANJA', 'VERMELHO')),
    percentual_atingido NUMERIC NOT NULL CHECK (percentual_atingido >= 0),
    horas_restantes NUMERIC NOT NULL CHECK (horas_restantes >= 0),
    gerado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    UNIQUE (aeronave_id, ciclo_motor, nivel),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE preferencia_notificacao (
    usuario_id INTEGER PRIMARY KEY,
    push_habilitado INTEGER NOT NULL DEFAULT 1 CHECK (push_habilitado IN (0, 1)),
    email_habilitado INTEGER NOT NULL DEFAULT 1 CHECK (email_habilitado IN (0, 1)),
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE notificacao_alerta (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    alerta_id INTEGER NOT NULL,
    usuario_id INTEGER NOT NULL,
    canal TEXT NOT NULL CHECK (canal IN ('PUSH', 'EMAIL', 'INTERNO')),
    status TEXT NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE', 'ENVIADA', 'FALHOU', 'IGNORADA')),
    tentativas_envio INTEGER NOT NULL DEFAULT 0 CHECK (tentativas_envio >= 0),
    proxima_tentativa_em TEXT,
    enviada_em TEXT,
    erro_ultimo_envio TEXT,
    UNIQUE (alerta_id, usuario_id, canal),
    FOREIGN KEY (alerta_id) REFERENCES alerta_horas_voo(id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE documento_aeronave (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    aeronave_id INTEGER NOT NULL,
    administrador_id INTEGER NOT NULL,
    nome_original TEXT NOT NULL,
    arquivo_uri TEXT NOT NULL,
    formato TEXT NOT NULL CHECK (formato IN ('PDF', 'JPG', 'PNG')),
    mime_type TEXT NOT NULL CHECK (mime_type IN ('application/pdf', 'image/jpeg', 'image/png')),
    tamanho_bytes INTEGER NOT NULL CHECK (tamanho_bytes BETWEEN 1 AND 52428800),
    sha256 TEXT CHECK (sha256 IS NULL OR length(sha256) = 64),
    status TEXT NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE', 'VALIDO', 'INVALIDO')),
    motivo_validacao TEXT,
    validado_em TEXT,
    enviado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    CHECK ((status = 'PENDENTE' AND validado_em IS NULL) OR (status IN ('VALIDO', 'INVALIDO') AND validado_em IS NOT NULL)),
    FOREIGN KEY (aeronave_id) REFERENCES aeronave(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (administrador_id) REFERENCES administrador(usuario_id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE recuperacao_senha (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER NOT NULL,
    canal TEXT NOT NULL CHECK (canal IN ('EMAIL', 'TELEFONE')),
    codigo_hash TEXT NOT NULL CHECK (length(codigo_hash) >= 32),
    expira_em TEXT NOT NULL,
    utilizado_em TEXT,
    tentativas INTEGER NOT NULL DEFAULT 0 CHECK (tentativas BETWEEN 0 AND 5),
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE sessao_usuario (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER NOT NULL,
    token_hash TEXT NOT NULL UNIQUE CHECK (length(token_hash) >= 32),
    token_versao INTEGER NOT NULL,
    dispositivo TEXT,
    ip_origem TEXT,
    criada_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    expira_em TEXT NOT NULL,
    invalidada_em TEXT,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE desafio_mfa (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER NOT NULL,
    codigo_hash TEXT NOT NULL CHECK (length(codigo_hash) >= 32),
    expira_em TEXT NOT NULL,
    utilizado_em TEXT,
    tentativas INTEGER NOT NULL DEFAULT 0 CHECK (tentativas BETWEEN 0 AND 5),
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE evento_autenticacao (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER,
    identificador_informado TEXT,
    tipo TEXT NOT NULL CHECK (tipo IN ('LOGIN_SUCESSO', 'LOGIN_FALHA', 'CONTA_BLOQUEADA', 'LOGOUT', 'RECUPERACAO_SOLICITADA', 'SENHA_ALTERADA', 'MFA_SUCESSO', 'MFA_FALHA')),
    ip_origem TEXT,
    dispositivo TEXT,
    ocorrido_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    detalhes TEXT,
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE SET NULL
);

CREATE TABLE auditoria_evento (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER,
    entidade TEXT NOT NULL,
    entidade_id INTEGER,
    acao TEXT NOT NULL CHECK (acao IN ('CRIAR', 'ALTERAR', 'EXCLUIR', 'CONSULTAR', 'VALIDAR', 'ENVIAR')),
    dados_anteriores TEXT,
    dados_novos TEXT,
    ocorrido_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
    FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON UPDATE CASCADE ON DELETE SET NULL
);

CREATE INDEX idx_aeronave_hangar_status ON aeronave(hangar_id, status);
CREATE INDEX idx_aeronave_modelo ON aeronave(modelo COLLATE NOCASE);
CREATE INDEX idx_status_historico_aeronave_data ON status_aeronave_historico(aeronave_id, alterado_em DESC);
CREATE INDEX idx_manutencao_aeronave_data ON manutencao(aeronave_id, data_manutencao DESC);
CREATE INDEX idx_manutencao_mecanico ON manutencao(mecanico_id, data_manutencao DESC);
CREATE INDEX idx_agendamento_aeronave_periodo ON agendamento(aeronave_id, data_hora_inicio, data_hora_fim);
CREATE INDEX idx_agendamento_piloto_periodo ON agendamento(piloto_id, data_hora_inicio);
CREATE INDEX idx_registro_voo_aeronave_data ON registro_voo(aeronave_id, data_hora_inicio DESC);
CREATE INDEX idx_alerta_aeronave_data ON alerta_horas_voo(aeronave_id, gerado_em DESC);
CREATE INDEX idx_notificacao_pendente ON notificacao_alerta(status, proxima_tentativa_em);
CREATE INDEX idx_documento_aeronave_status ON documento_aeronave(aeronave_id, status);
CREATE INDEX idx_recuperacao_usuario_expira ON recuperacao_senha(usuario_id, expira_em);
CREATE INDEX idx_sessao_usuario_ativa ON sessao_usuario(usuario_id, expira_em) WHERE invalidada_em IS NULL;
CREATE INDEX idx_evento_auth_usuario_data ON evento_autenticacao(usuario_id, ocorrido_em DESC);
CREATE INDEX idx_auditoria_entidade ON auditoria_evento(entidade, entidade_id, ocorrido_em DESC);

CREATE TRIGGER trg_administrador_perfil
BEFORE INSERT ON administrador
FOR EACH ROW
WHEN (SELECT perfil FROM usuario WHERE id = NEW.usuario_id) <> 'ADMINISTRADOR'
BEGIN
    SELECT RAISE(ABORT, 'O usuario informado nao possui perfil ADMINISTRADOR');
END;

CREATE TRIGGER trg_piloto_perfil
BEFORE INSERT ON piloto
FOR EACH ROW
WHEN (SELECT perfil FROM usuario WHERE id = NEW.usuario_id) <> 'PILOTO'
BEGIN
    SELECT RAISE(ABORT, 'O usuario informado nao possui perfil PILOTO');
END;

CREATE TRIGGER trg_mecanico_perfil
BEFORE INSERT ON mecanico
FOR EACH ROW
WHEN (SELECT perfil FROM usuario WHERE id = NEW.usuario_id) <> 'MECANICO'
BEGIN
    SELECT RAISE(ABORT, 'O usuario informado nao possui perfil MECANICO');
END;

CREATE TRIGGER trg_piloto_cpf_global
BEFORE INSERT ON piloto
FOR EACH ROW
WHEN EXISTS (SELECT 1 FROM mecanico WHERE cpf = NEW.cpf_documento)
BEGIN
    SELECT RAISE(ABORT, 'CPF/documento ja cadastrado em outro perfil');
END;

CREATE TRIGGER trg_mecanico_cpf_global
BEFORE INSERT ON mecanico
FOR EACH ROW
WHEN EXISTS (SELECT 1 FROM piloto WHERE cpf_documento = NEW.cpf)
BEGIN
    SELECT RAISE(ABORT, 'CPF ja cadastrado em outro perfil');
END;

CREATE TRIGGER trg_status_validar_atual
BEFORE INSERT ON status_aeronave_historico
FOR EACH ROW
WHEN NEW.status_anterior <> (SELECT status FROM aeronave WHERE id = NEW.aeronave_id)
BEGIN
    SELECT RAISE(ABORT, 'Status anterior nao corresponde ao status atual da aeronave');
END;

CREATE TRIGGER trg_status_validar_autor
BEFORE INSERT ON status_aeronave_historico
FOR EACH ROW
WHEN (SELECT perfil FROM usuario WHERE id = NEW.alterado_por_usuario_id) NOT IN ('ADMINISTRADOR', 'MECANICO')
BEGIN
    SELECT RAISE(ABORT, 'Apenas administrador ou mecanico pode alterar o status');
END;

CREATE TRIGGER trg_status_aplicar
AFTER INSERT ON status_aeronave_historico
FOR EACH ROW
BEGIN
    UPDATE aeronave
       SET status = NEW.status_novo,
           atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
     WHERE id = NEW.aeronave_id;
END;

CREATE TRIGGER trg_manutencao_validar
BEFORE INSERT ON manutencao
FOR EACH ROW
BEGIN
    SELECT CASE
        WHEN (SELECT status FROM aeronave WHERE id = NEW.aeronave_id) <> 'EM_MANUTENCAO'
        THEN RAISE(ABORT, 'Apenas aeronaves em manutencao podem receber este registro')
    END;
    SELECT CASE
        WHEN date(NEW.data_manutencao) > date('now')
        THEN RAISE(ABORT, 'Data de manutencao nao pode ser futura')
    END;
    SELECT CASE
        WHEN (SELECT perfil FROM usuario WHERE id = NEW.registrada_por_usuario_id) NOT IN ('ADMINISTRADOR', 'MECANICO')
        THEN RAISE(ABORT, 'Apenas administrador ou mecanico pode registrar manutencao')
    END;
END;

CREATE TRIGGER trg_agendamento_validar_insert
BEFORE INSERT ON agendamento
FOR EACH ROW
WHEN NEW.status = 'ATIVO'
BEGIN
    SELECT CASE
        WHEN (SELECT status FROM aeronave WHERE id = NEW.aeronave_id) <> 'ATIVA'
        THEN RAISE(ABORT, 'Aeronave nao disponivel para agendamento')
    END;
    SELECT CASE
        WHEN NOT EXISTS (
            SELECT 1
              FROM piloto p
              JOIN usuario u ON u.id = p.usuario_id
             WHERE p.usuario_id = NEW.piloto_id
               AND p.licenca_valida = 1
               AND u.ativo = 1
               AND (p.validade_licenca IS NULL OR date(p.validade_licenca) >= date(NEW.data_hora_inicio))
        )
        THEN RAISE(ABORT, 'Licenca do piloto invalida ou vencida')
    END;
    SELECT CASE
        WHEN EXISTS (
            SELECT 1 FROM agendamento a
             WHERE a.aeronave_id = NEW.aeronave_id
               AND a.status = 'ATIVO'
               AND datetime(NEW.data_hora_inicio) < datetime(a.data_hora_fim)
               AND datetime(NEW.data_hora_fim) > datetime(a.data_hora_inicio)
        )
        THEN RAISE(ABORT, 'Horario indisponivel para esta aeronave')
    END;
END;

CREATE TRIGGER trg_agendamento_validar_update
BEFORE UPDATE OF aeronave_id, piloto_id, data_hora_inicio, data_hora_fim, status ON agendamento
FOR EACH ROW
WHEN NEW.status = 'ATIVO'
BEGIN
    SELECT CASE
        WHEN (SELECT status FROM aeronave WHERE id = NEW.aeronave_id) <> 'ATIVA'
        THEN RAISE(ABORT, 'Aeronave nao disponivel para agendamento')
    END;
    SELECT CASE
        WHEN NOT EXISTS (
            SELECT 1
              FROM piloto p
              JOIN usuario u ON u.id = p.usuario_id
             WHERE p.usuario_id = NEW.piloto_id
               AND p.licenca_valida = 1
               AND u.ativo = 1
               AND (p.validade_licenca IS NULL OR date(p.validade_licenca) >= date(NEW.data_hora_inicio))
        )
        THEN RAISE(ABORT, 'Licenca do piloto invalida ou vencida')
    END;
    SELECT CASE
        WHEN EXISTS (
            SELECT 1 FROM agendamento a
             WHERE a.aeronave_id = NEW.aeronave_id
               AND a.status = 'ATIVO'
               AND a.id <> OLD.id
               AND datetime(NEW.data_hora_inicio) < datetime(a.data_hora_fim)
               AND datetime(NEW.data_hora_fim) > datetime(a.data_hora_inicio)
        )
        THEN RAISE(ABORT, 'Horario indisponivel para esta aeronave')
    END;
END;

CREATE TRIGGER trg_voo_incrementar_horas_insert
AFTER INSERT ON registro_voo
FOR EACH ROW
WHEN NEW.status = 'CONCLUIDO'
BEGIN
    UPDATE aeronave
       SET horas_motor = horas_motor + NEW.horas_motor_adicionadas,
           atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
     WHERE id = NEW.aeronave_id;
END;

CREATE TRIGGER trg_voo_incrementar_horas_update
AFTER UPDATE OF status ON registro_voo
FOR EACH ROW
WHEN OLD.status <> 'CONCLUIDO' AND NEW.status = 'CONCLUIDO'
BEGIN
    UPDATE aeronave
       SET horas_motor = horas_motor + NEW.horas_motor_adicionadas,
           atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
     WHERE id = NEW.aeronave_id;
END;

CREATE TRIGGER trg_voo_concluido_imutavel
BEFORE UPDATE OF aeronave_id, piloto_id, horas_motor_adicionadas ON registro_voo
FOR EACH ROW
WHEN OLD.status = 'CONCLUIDO'
BEGIN
    SELECT RAISE(ABORT, 'Registro de voo concluido e imutavel');
END;

CREATE TRIGGER trg_alerta_horas_voo
AFTER UPDATE OF horas_motor, limite_horas_motor, ciclo_motor ON aeronave
FOR EACH ROW
WHEN NEW.limite_horas_motor > 0
BEGIN
    INSERT OR IGNORE INTO alerta_horas_voo
        (aeronave_id, ciclo_motor, nivel, percentual_atingido, horas_restantes)
    SELECT NEW.id, NEW.ciclo_motor, 'AMARELO',
           round((NEW.horas_motor * 100.0) / NEW.limite_horas_motor, 2),
           max(round(NEW.limite_horas_motor - NEW.horas_motor, 1), 0)
     WHERE NEW.horas_motor >= NEW.limite_horas_motor * 0.90;

    INSERT OR IGNORE INTO alerta_horas_voo
        (aeronave_id, ciclo_motor, nivel, percentual_atingido, horas_restantes)
    SELECT NEW.id, NEW.ciclo_motor, 'LARANJA',
           round((NEW.horas_motor * 100.0) / NEW.limite_horas_motor, 2),
           max(round(NEW.limite_horas_motor - NEW.horas_motor, 1), 0)
     WHERE NEW.horas_motor >= NEW.limite_horas_motor * 0.95;

    INSERT OR IGNORE INTO alerta_horas_voo
        (aeronave_id, ciclo_motor, nivel, percentual_atingido, horas_restantes)
    SELECT NEW.id, NEW.ciclo_motor, 'VERMELHO',
           round((NEW.horas_motor * 100.0) / NEW.limite_horas_motor, 2),
           max(round(NEW.limite_horas_motor - NEW.horas_motor, 1), 0)
     WHERE NEW.horas_motor >= NEW.limite_horas_motor;
END;

CREATE TRIGGER trg_usuario_atualizado
AFTER UPDATE ON usuario
FOR EACH ROW
WHEN NEW.atualizado_em = OLD.atualizado_em
BEGIN
    UPDATE usuario SET atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = NEW.id;
END;

CREATE TRIGGER trg_hangar_atualizado
AFTER UPDATE ON hangar
FOR EACH ROW
WHEN NEW.atualizado_em = OLD.atualizado_em
BEGIN
    UPDATE hangar SET atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = NEW.id;
END;

CREATE TRIGGER trg_agendamento_atualizado
AFTER UPDATE ON agendamento
FOR EACH ROW
WHEN NEW.atualizado_em = OLD.atualizado_em
BEGIN
    UPDATE agendamento SET atualizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = NEW.id;
END;

CREATE VIEW vw_aeronave_resumo AS
SELECT
    a.id,
    a.matricula,
    a.modelo,
    a.fabricante,
    h.nome AS hangar,
    a.status,
    a.horas_motor,
    a.limite_horas_motor,
    round((a.horas_motor * 100.0) / a.limite_horas_motor, 2) AS percentual_limite,
    max(round(a.limite_horas_motor - a.horas_motor, 1), 0) AS horas_restantes,
    CASE
        WHEN a.horas_motor >= a.limite_horas_motor THEN 'VERMELHO'
        WHEN a.horas_motor >= a.limite_horas_motor * 0.95 THEN 'LARANJA'
        WHEN a.horas_motor >= a.limite_horas_motor * 0.90 THEN 'AMARELO'
        ELSE 'NORMAL'
    END AS nivel_alerta
FROM aeronave a
JOIN hangar h ON h.id = a.hangar_id
WHERE a.ativa = 1;

CREATE VIEW vw_agendamentos_futuros AS
SELECT
    ag.id,
    ag.data_hora_inicio,
    ag.data_hora_fim,
    ag.status,
    ae.matricula,
    ae.modelo,
    u.nome_completo AS piloto,
    (SELECT count(*) FROM agendamento_passageiro ap WHERE ap.agendamento_id = ag.id) AS quantidade_passageiros
FROM agendamento ag
JOIN aeronave ae ON ae.id = ag.aeronave_id
JOIN usuario u ON u.id = ag.piloto_id
WHERE ag.status = 'ATIVO' AND datetime(ag.data_hora_fim) >= datetime('now');

CREATE VIEW vw_historico_manutencao AS
SELECT
    m.id,
    ae.matricula,
    ae.modelo,
    m.tipo_manutencao,
    m.data_manutencao,
    m.possivel_falha,
    m.situacao,
    u.nome_completo AS mecanico,
    m.registrada_em
FROM manutencao m
JOIN aeronave ae ON ae.id = m.aeronave_id
JOIN usuario u ON u.id = m.mecanico_id;

INSERT INTO schema_migrations (versao, nome)
VALUES (1, 'estrutura_inicial_completa');

COMMIT;
