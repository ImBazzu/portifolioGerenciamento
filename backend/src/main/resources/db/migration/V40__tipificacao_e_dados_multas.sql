CREATE TABLE tipificacoes_infracao (
    codigo VARCHAR(20) NOT NULL PRIMARY KEY,
    descricao VARCHAR(200) NOT NULL
);

ALTER TABLE multas
    ADD COLUMN numero_auto VARCHAR(50) NULL,
    ADD COLUMN codigo_infracao VARCHAR(20) NULL,
    ADD COLUMN pontos INT NULL,
    ADD COLUMN codigo_boleto VARCHAR(44) NULL;
