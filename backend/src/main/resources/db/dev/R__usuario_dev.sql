INSERT INTO usuario (id, email, nome)
VALUES ('00000000-0000-0000-0000-000000000001', 'dev@contai.local', 'Usuário Dev')
ON CONFLICT DO NOTHING;
