INSERT INTO usuario (id, email, nome, google_sub, situacao, aprovado_em)
VALUES ('00000000-0000-0000-0000-000000000001', 'dev@contai.local', 'Usuário Dev',
        'dev-local', 'APROVADO', now())
ON CONFLICT (id) DO UPDATE
    SET google_sub = EXCLUDED.google_sub,
    situacao   = EXCLUDED.situacao;
