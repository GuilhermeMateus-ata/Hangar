PRAGMA foreign_keys = ON;
BEGIN IMMEDIATE;

INSERT OR IGNORE INTO hangar (nome, localizacao)
VALUES ('Hangar Central SP', 'Aeroclube de Aracatuba - SP');

INSERT OR IGNORE INTO usuario
    (nome_completo, email, nome_usuario, senha_hash, telefone, perfil, mfa_obrigatorio)
VALUES
    (
        'Administrador Demonstracao',
        'admin@hangar.local',
        'admin.demo',
        'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E',
        '+5518999990001',
        'ADMINISTRADOR',
        1
    ),
    (
        'Piloto Demonstracao',
        'piloto@hangar.local',
        'piloto.demo',
        'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E',
        '+5518999990002',
        'PILOTO',
        0
    ),
    (
        'Mecanico Demonstracao',
        'mecanico@hangar.local',
        'mecanico.demo',
        'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E',
        '+5518999990003',
        'MECANICO',
        1
    );

INSERT OR IGNORE INTO administrador (usuario_id, hangar_id, administrador_master)
SELECT u.id, h.id, 1
  FROM usuario u
  JOIN hangar h ON h.nome = 'Hangar Central SP'
 WHERE u.email = 'admin@hangar.local';

INSERT OR IGNORE INTO piloto
    (usuario_id, cpf_documento, data_nascimento, licenca_piloto, categoria_licenca, validade_licenca, horas_voo, licenca_valida)
SELECT id, '111.111.111-11', '1990-05-15', 'ANAC-PIL-DEMO-001', 'CPL', '2030-12-31', 1250.5, 1
  FROM usuario
 WHERE email = 'piloto@hangar.local';

INSERT OR IGNORE INTO mecanico
    (usuario_id, cpf, crea_anac, certificado_anac_uri, validade_certificado, anos_experiencia)
SELECT id, '222.222.222-22', 'ANAC-MEC-DEMO-001', 'content://hangar/certificados/demo-mecanico.pdf', '2030-12-31', 8
  FROM usuario
 WHERE email = 'mecanico@hangar.local';

INSERT OR IGNORE INTO tipo_habilitacao_aeronave (codigo, descricao)
VALUES
    ('MNTE', 'Aviao monomotor terrestre'),
    ('MLTE', 'Aviao multimotor terrestre'),
    ('IFR', 'Voo por instrumentos');

INSERT OR IGNORE INTO piloto_habilitacao (piloto_id, tipo_habilitacao_id)
SELECT p.usuario_id, t.id
  FROM piloto p
  CROSS JOIN tipo_habilitacao_aeronave t
 WHERE p.licenca_piloto = 'ANAC-PIL-DEMO-001'
   AND t.codigo IN ('MNTE', 'IFR');

INSERT OR IGNORE INTO mecanico_especializacao (mecanico_id, especializacao)
SELECT usuario_id, 'Celula e sistemas de aeronaves convencionais'
  FROM mecanico
 WHERE crea_anac = 'ANAC-MEC-DEMO-001';

INSERT OR IGNORE INTO aeronave
    (
        hangar_id, matricula, modelo, fabricante, manual_uri, foto_uri,
        ano_fabricacao, tipo_motor, tipo_combustivel, horas_motor,
        limite_horas_motor, criado_por_usuario_id
    )
SELECT
    h.id,
    'PT-TCC',
    'Cessna 172S',
    'Cessna',
    'content://hangar/manuais/pt-tcc.pdf',
    'content://hangar/fotos/pt-tcc.jpg',
    2018,
    'PISTAO',
    'AVGAS',
    890.0,
    1000.0,
    u.id
FROM hangar h
JOIN usuario u ON u.email = 'admin@hangar.local'
WHERE h.nome = 'Hangar Central SP';

INSERT OR IGNORE INTO aeronave_piloto (aeronave_id, piloto_id, responsavel)
SELECT a.id, p.usuario_id, 1
  FROM aeronave a
  JOIN piloto p ON p.licenca_piloto = 'ANAC-PIL-DEMO-001'
 WHERE a.matricula = 'PT-TCC';

INSERT OR IGNORE INTO preferencia_notificacao (usuario_id)
SELECT id FROM usuario;

INSERT OR IGNORE INTO agendamento
    (aeronave_id, piloto_id, data_hora_inicio, data_hora_fim, finalidade, origem, destino)
SELECT
    a.id,
    p.usuario_id,
    '2026-10-01 10:00:00',
    '2026-10-01 12:00:00',
    'Voo de demonstracao do TCC',
    'Aracatuba - SP',
    'Sao Jose do Rio Preto - SP'
FROM aeronave a
JOIN piloto p ON p.licenca_piloto = 'ANAC-PIL-DEMO-001'
WHERE a.matricula = 'PT-TCC';

INSERT OR IGNORE INTO agendamento_passageiro (agendamento_id, nome_completo)
SELECT id, 'Passageiro Demonstracao'
  FROM agendamento
 WHERE finalidade = 'Voo de demonstracao do TCC';

COMMIT;
