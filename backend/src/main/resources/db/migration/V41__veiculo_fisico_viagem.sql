ALTER TABLE veiculos_agendamento
    ADD COLUMN veiculo_frota_id BINARY(16) NULL,
    ADD CONSTRAINT fk_viagem_veiculo_frota FOREIGN KEY (veiculo_frota_id) REFERENCES veiculos_frota(id),
    ADD INDEX idx_viagem_veiculo_data (veiculo_frota_id, data);
