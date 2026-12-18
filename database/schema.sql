CREATE TABLE IF NOT EXISTS departamento (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL UNIQUE, ativo BIT NOT NULL
);

CREATE TABLE IF NOT EXISTS usuario (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL, email VARCHAR(190) NOT NULL UNIQUE,
    senha_hash VARCHAR(100) NOT NULL, perfil VARCHAR(20) NOT NULL, ativo BIT NOT NULL, departamento_id BIGINT,
    FOREIGN KEY (departamento_id) REFERENCES departamento(id)
);

CREATE TABLE IF NOT EXISTS contato (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL, canal VARCHAR(20) NOT NULL,
    identificador_externo VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    email VARCHAR(190), telefone VARCHAR(32), ativo BIT NOT NULL, criado_em DATETIME(6) NOT NULL,
    ultima_entrada DATETIME(6),
    UNIQUE (canal, identificador_externo), INDEX (nome)
);

CREATE TABLE IF NOT EXISTS conversa (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, contato_id BIGINT NOT NULL, atendente_id BIGINT, departamento_id BIGINT,
    canal VARCHAR(20) NOT NULL, estado VARCHAR(20) NOT NULL, ativa BIT NULL, criada_em DATETIME(6) NOT NULL,
    atualizada_em DATETIME(6) NOT NULL, versao BIGINT NOT NULL, UNIQUE (contato_id, canal, ativa),
    INDEX (atualizada_em, id), INDEX (atendente_id, estado, departamento_id),
    FOREIGN KEY (contato_id) REFERENCES contato(id), FOREIGN KEY (atendente_id) REFERENCES usuario(id),
    FOREIGN KEY (departamento_id) REFERENCES departamento(id)
);

CREATE TABLE IF NOT EXISTS mensagem (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, conversa_id BIGINT NOT NULL, autor_id BIGINT,
    direcao VARCHAR(20) NOT NULL, status VARCHAR(20) NOT NULL, texto TEXT NOT NULL,
    id_externo VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin UNIQUE,
    client_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    midia_externa VARCHAR(100), nome_midia VARCHAR(255), erro VARCHAR(255),
    callback_id VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin UNIQUE,
    tentativas_midia INT NOT NULL DEFAULT 0, proxima_midia DATETIME(6),
    resultado_incerto BIT NOT NULL, criada_em DATETIME(6) NOT NULL,
    UNIQUE (conversa_id, direcao, client_id), INDEX (conversa_id, id), INDEX (conversa_id, direcao, status, id),
    FOREIGN KEY (conversa_id) REFERENCES conversa(id), FOREIGN KEY (autor_id) REFERENCES usuario(id)
);

CREATE TABLE IF NOT EXISTS anexo (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, mensagem_id BIGINT NOT NULL UNIQUE, nome VARCHAR(160) NOT NULL,
    mime VARCHAR(100) NOT NULL, tamanho BIGINT NOT NULL, chave VARCHAR(36) NOT NULL UNIQUE,
    FOREIGN KEY (mensagem_id) REFERENCES mensagem(id)
);

CREATE TABLE IF NOT EXISTS sessao_web (
    segredo_hash VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    contato_id BIGINT NOT NULL, conversa_id BIGINT NOT NULL, expira_em DATETIME(6) NOT NULL,
    INDEX (expira_em), FOREIGN KEY (contato_id) REFERENCES contato(id),
    FOREIGN KEY (conversa_id) REFERENCES conversa(id)
);

CREATE TABLE IF NOT EXISTS transferencia (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, conversa_id BIGINT NOT NULL, autor_id BIGINT NOT NULL,
    origem VARCHAR(220) NOT NULL, destino VARCHAR(220) NOT NULL, motivo VARCHAR(240),
    criada_em DATETIME(6) NOT NULL, INDEX (conversa_id, id),
    FOREIGN KEY (conversa_id) REFERENCES conversa(id), FOREIGN KEY (autor_id) REFERENCES usuario(id)
);

CREATE TABLE IF NOT EXISTS resposta_rapida (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, atalho VARCHAR(60) NOT NULL UNIQUE, conteudo TEXT NOT NULL,
    ativo BIT NOT NULL, autor_id BIGINT NOT NULL, FOREIGN KEY (autor_id) REFERENCES usuario(id)
);

CREATE TABLE IF NOT EXISTS status_whatsapp (
    id_externo VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY, status VARCHAR(20) NOT NULL
);
