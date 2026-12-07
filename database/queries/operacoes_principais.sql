BEGIN IMMEDIATE;
INSERT INTO aeronave (
    hangar_id, matricula, modelo, fabricante, manual_uri, foto_uri,
    ano_fabricacao, tipo_motor, tipo_combustivel, horas_motor,
    limite_horas_motor, criado_por_usuario_id
) VALUES (
    :hangar_id, upper(trim(:matricula)), :modelo, :fabricante, :manual_uri, :foto_uri,
    :ano_fabricacao, :tipo_motor, :tipo_combustivel, :horas_motor,
    :limite_horas_motor, :usuario_id
);
COMMIT;


BEGIN IMMEDIATE;
INSERT INTO status_aeronave_historico (
    aeronave_id, status_anterior, status_novo, motivo,
    tipo_manutencao, mecanico_id, data_retorno, alterado_por_usuario_id
) VALUES (
    :aeronave_id,
    (SELECT status FROM aeronave WHERE id = :aeronave_id),
    :status_novo,
    :motivo,
    :tipo_manutencao,
    :mecanico_id,
    :data_retorno,
    :usuario_id
);
COMMIT;


BEGIN IMMEDIATE;
INSERT INTO manutencao (
    aeronave_id, mecanico_id, registrada_por_usuario_id,
    tipo_manutencao, data_manutencao, possivel_falha,
    descricao_servico, observacoes
) VALUES (
    :aeronave_id, :mecanico_id, :usuario_id,
    :tipo_manutencao, :data_manutencao, :possivel_falha,
    :descricao_servico, :observacoes
);
COMMIT;


BEGIN IMMEDIATE;
INSERT INTO agendamento (
    aeronave_id, piloto_id, data_hora_inicio, data_hora_fim,
    finalidade, origem, destino
) VALUES (
    :aeronave_id, :piloto_id, :inicio, :fim,
    :finalidade, :origem, :destino
);


COMMIT;


SELECT
    u.id, u.nome_completo, u.email, u.senha_hash, u.perfil,
    u.conta_bloqueada, u.bloqueado_ate, u.tentativas_login,
    u.mfa_obrigatorio, u.mfa_confirmado_em, u.token_versao
FROM usuario u
LEFT JOIN piloto p ON p.usuario_id = u.id
LEFT JOIN mecanico m ON m.usuario_id = u.id
WHERE u.ativo = 1
  AND u.perfil = :perfil
  AND (
      u.email = :identificador COLLATE NOCASE
      OR u.nome_usuario = :identificador COLLATE NOCASE
      OR p.cpf_documento = :identificador
      OR m.cpf = :identificador
  )
LIMIT 1;


BEGIN IMMEDIATE;
UPDATE usuario
   SET tentativas_login = min(tentativas_login + 1, 3),
       conta_bloqueada = CASE WHEN tentativas_login + 1 >= 3 THEN 1 ELSE conta_bloqueada END,
       bloqueado_ate = CASE WHEN tentativas_login + 1 >= 3 THEN datetime('now', '+30 minutes') ELSE bloqueado_ate END
 WHERE id = :usuario_id;
INSERT INTO evento_autenticacao (usuario_id, identificador_informado, tipo, ip_origem, dispositivo)
VALUES (
    :usuario_id, :identificador,
    CASE WHEN (SELECT conta_bloqueada FROM usuario WHERE id = :usuario_id) = 1
         THEN 'CONTA_BLOQUEADA' ELSE 'LOGIN_FALHA' END,
    :ip_origem, :dispositivo
);
COMMIT;


BEGIN IMMEDIATE;
UPDATE usuario
   SET tentativas_login = 0,
       conta_bloqueada = 0,
       bloqueado_ate = NULL,
       ultimo_login_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
 WHERE id = :usuario_id;
INSERT INTO evento_autenticacao (usuario_id, tipo, ip_origem, dispositivo)
VALUES (:usuario_id, 'LOGIN_SUCESSO', :ip_origem, :dispositivo);
COMMIT;


BEGIN IMMEDIATE;
UPDATE recuperacao_senha
   SET utilizado_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
 WHERE id = :recuperacao_id
   AND utilizado_em IS NULL
   AND datetime(expira_em) > datetime('now');
UPDATE usuario
   SET senha_hash = :novo_hash,
       token_versao = token_versao + 1,
       tentativas_login = 0,
       conta_bloqueada = 0,
       bloqueado_ate = NULL
 WHERE id = :usuario_id
   AND changes() = 1;
UPDATE sessao_usuario
   SET invalidada_em = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
 WHERE usuario_id = :usuario_id AND invalidada_em IS NULL;
INSERT INTO evento_autenticacao (usuario_id, tipo)
VALUES (:usuario_id, 'SENHA_ALTERADA');
COMMIT;


SELECT * FROM vw_aeronave_resumo ORDER BY nivel_alerta DESC, matricula;


SELECT * FROM vw_agendamentos_futuros ORDER BY data_hora_inicio;


SELECT * FROM vw_historico_manutencao
WHERE matricula = :matricula
ORDER BY data_manutencao DESC, registrada_em DESC;
