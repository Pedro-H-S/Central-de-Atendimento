-- Executar apenas no banco dedicado de desenvolvimento.
INSERT IGNORE INTO departamento (nome, ativo) VALUES ('Suporte', b'1'), ('Financeiro', b'1');
-- O administrador é criado pela aplicação usando as variáveis ADMIN_EMAIL e ADMIN_PASSWORD.
