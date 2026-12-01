CREATE TABLE auditoria_eventos (
    id BINARY(16) NOT NULL PRIMARY KEY,
    entidade_tipo VARCHAR(30) NOT NULL,
    entidade_id BINARY(16) NOT NULL,
    acao VARCHAR(100) NOT NULL,
    campos_alterados VARCHAR(1000) NOT NULL,
    ocorrido_em DATETIME(6) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    usuario_nome VARCHAR(150) NOT NULL,
    INDEX idx_auditoria_ocorrido_em (ocorrido_em),
    INDEX idx_auditoria_entidade (entidade_tipo, entidade_id)
);
