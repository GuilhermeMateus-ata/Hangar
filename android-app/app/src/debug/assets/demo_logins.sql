UPDATE usuario
SET nome_usuario = 'admin',
    senha_hash = 'pbkdf2_sha256$210000$woJRg5-BMf0Y4GF62cvNLQ$hncZerViZgfYAt-vJL6mRraI_KxA-8OvQ4rksq7MV6w',
    token_versao = token_versao + 1
WHERE email = 'admin@hangar.local'
  AND perfil = 'ADMINISTRADOR'
  AND nome_usuario = 'admin.demo'
  AND senha_hash = 'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E'
  AND NOT EXISTS (
      SELECT 1 FROM usuario WHERE nome_usuario = 'admin' COLLATE NOCASE
                                 OR email = 'admin' COLLATE NOCASE
  );

UPDATE usuario
SET nome_usuario = 'piloto',
    senha_hash = 'pbkdf2_sha256$210000$yazHv7vhLqUGie7I3DfNbQ$7-HmBquyvDJ3eeHrF8zTol033MtOxz4U0_Mf7-OqK5Q',
    token_versao = token_versao + 1
WHERE email = 'piloto@hangar.local'
  AND perfil = 'PILOTO'
  AND nome_usuario = 'piloto.demo'
  AND senha_hash = 'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E'
  AND NOT EXISTS (
      SELECT 1 FROM usuario WHERE nome_usuario = 'piloto' COLLATE NOCASE
                                 OR email = 'piloto' COLLATE NOCASE
  );

UPDATE usuario
SET nome_usuario = 'mecanico',
    senha_hash = 'pbkdf2_sha256$210000$jaOh50N0hfWHx9MdWsjJhw$RgyUrlXUVWDpoCt1eq2nGucJmNADd2wFV-V-WJk2ZEs',
    token_versao = token_versao + 1
WHERE email = 'mecanico@hangar.local'
  AND perfil = 'MECANICO'
  AND nome_usuario = 'mecanico.demo'
  AND senha_hash = 'pbkdf2_sha256$210000$LmwGNVt3ka92XEe5HwVwDA$brstnlpVVn1KE6698b-wONJSWFFB1LtvMF2bsgOXQ8E'
  AND NOT EXISTS (
      SELECT 1 FROM usuario WHERE nome_usuario = 'mecanico' COLLATE NOCASE
                                 OR email = 'mecanico' COLLATE NOCASE
  );
