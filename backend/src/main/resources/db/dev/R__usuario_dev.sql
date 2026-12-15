-- Usuário aprovado do perfil dev, para entrar sem passar pelo cadastro. Login: dev@contai.local / contai-dev-123
INSERT INTO usuario (id, email, nome, hash_senha, situacao, aprovado_em)
VALUES ('00000000-0000-0000-0000-000000000001', 'dev@contai.local', 'Usuário Dev',
        '{bcrypt}$2a$10$RhWDLQG6po4X/hO0Mh3V1O51QYg0JjUGSNlRKTAovxcIwMHFaj3EK', 'APROVADO', now())
ON CONFLICT (id) DO UPDATE
    SET hash_senha = EXCLUDED.hash_senha,
        situacao   = EXCLUDED.situacao;
