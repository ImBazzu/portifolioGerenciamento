ALTER TABLE veiculos_agendamento
    ADD COLUMN hora_chegada TIME NULL;

ALTER TABLE veiculos_frota
    ADD COLUMN tipo_veiculo_id BINARY(16) NULL,
    ADD COLUMN data_arquivado DATETIME NULL,
    ADD CONSTRAINT fk_veiculo_frota_tipo
        FOREIGN KEY (tipo_veiculo_id) REFERENCES tipo_veiculos(id);

ALTER TABLE multas
    ADD COLUMN cidade_id BINARY(16) NULL,
    ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'PENDENTE',
    ADD COLUMN data_arquivado DATETIME NULL,
    ADD CONSTRAINT fk_multa_cidade
        FOREIGN KEY (cidade_id) REFERENCES cidades(id),
    ADD INDEX idx_multa_status_arquivo_data (status, data_arquivado, data_infracao);
