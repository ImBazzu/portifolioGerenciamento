ALTER TABLE auditoria_eventos
    ADD COLUMN pessoa_cpf VARCHAR(11),
    ADD COLUMN data_referencia DATE,
    ADD COLUMN tipo_veiculo_nome VARCHAR(100),
    ADD COLUMN motorista_nome VARCHAR(150);
