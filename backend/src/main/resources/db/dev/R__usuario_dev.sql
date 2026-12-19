-- Usuário aprovado do perfil dev, para entrar sem passar pelo cadastro. Login: dev@contai.local / contai-dev-123
INSERT INTO usuario (id, email, nome, hash_senha, situacao, aprovado_em)
VALUES ('00000000-0000-0000-0000-000000000001', 'dev@contai.local', 'Usuário Dev',
        '{bcrypt}$2a$10$RhWDLQG6po4X/hO0Mh3V1O51QYg0JjUGSNlRKTAovxcIwMHFaj3EK', 'APROVADO', now())
ON CONFLICT (id) DO UPDATE
    SET hash_senha = EXCLUDED.hash_senha,
        situacao   = EXCLUDED.situacao;

-- Lista inicial de categorias do usuário dev (ADR 0024), igual à da V4. Fica neste arquivo, e não num
-- R__categoria_dev.sql, porque o Flyway roda os R__ em ordem alfabética e aquele rodaria antes do usuário existir.
-- Num banco que já existia a V4 já criou a lista, e o ON CONFLICT ignora as repetidas.
INSERT INTO categoria (user_id, tipo, nome)
SELECT '00000000-0000-0000-0000-000000000001'::uuid, l.tipo, l.nome
FROM (VALUES
    ('DESPESA', 'Moradia'),
    ('DESPESA', 'Mercado'),
    ('DESPESA', 'Restaurantes e delivery'),
    ('DESPESA', 'Transporte'),
    ('DESPESA', 'Saúde'),
    ('DESPESA', 'Educação'),
    ('DESPESA', 'Lazer'),
    ('DESPESA', 'Assinaturas'),
    ('DESPESA', 'Compras pessoais'),
    ('DESPESA', 'Impostos e taxas'),
    ('RECEITA', 'Salário'),
    ('RECEITA', 'Renda extra'),
    ('RECEITA', 'Rendimentos'),
    ('RECEITA', 'Presentes')
) AS l (tipo, nome)
ON CONFLICT DO NOTHING;
