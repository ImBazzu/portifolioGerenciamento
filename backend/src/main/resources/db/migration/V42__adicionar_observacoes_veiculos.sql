CREATE TABLE observacoes_veiculo (
    id BINARY(16) NOT NULL PRIMARY KEY,
    veiculo_id BINARY(16) NOT NULL,
    data DATE NOT NULL,
    observacao VARCHAR(1000) NOT NULL,
    CONSTRAINT fk_observacao_veiculo FOREIGN KEY (veiculo_id) REFERENCES veiculos_frota(id),
    INDEX idx_observacao_veiculo_data (veiculo_id, data, id)
);
