CREATE TABLE veiculos_frota (
    id BINARY(16) NOT NULL PRIMARY KEY,
    placa VARCHAR(7) NOT NULL,
    renavam VARCHAR(11) NOT NULL,
    identificacao VARCHAR(100) NULL,
    da_frota BIT(1) NOT NULL,
    CONSTRAINT uk_veiculo_frota_placa UNIQUE (placa),
    CONSTRAINT uk_veiculo_frota_renavam UNIQUE (renavam)
);

CREATE TABLE motorista_veiculo_vigencia (
    id BINARY(16) NOT NULL PRIMARY KEY,
    motorista_id BINARY(16) NOT NULL,
    veiculo_id BINARY(16) NOT NULL,
    inicio_vigencia DATE NOT NULL,
    fim_vigencia DATE NULL,
    CONSTRAINT uk_motorista_veiculo_inicio UNIQUE (motorista_id, inicio_vigencia),
    CONSTRAINT fk_motorista_veiculo_motorista FOREIGN KEY (motorista_id) REFERENCES motoristas(id),
    CONSTRAINT fk_motorista_veiculo_veiculo FOREIGN KEY (veiculo_id) REFERENCES veiculos_frota(id),
    INDEX idx_motorista_veiculo_periodo (veiculo_id, inicio_vigencia, fim_vigencia)
);

CREATE TABLE multas (
    id BINARY(16) NOT NULL PRIMARY KEY,
    veiculo_id BINARY(16) NULL,
    motorista_id BINARY(16) NULL,
    placa VARCHAR(7) NOT NULL,
    renavam VARCHAR(11) NOT NULL,
    data_infracao DATE NOT NULL,
    hora_infracao TIME NOT NULL,
    municipio VARCHAR(120) NOT NULL,
    tipo VARCHAR(200) NOT NULL,
    valor DECIMAL(12, 2) NOT NULL,
    CONSTRAINT fk_multa_veiculo FOREIGN KEY (veiculo_id) REFERENCES veiculos_frota(id),
    CONSTRAINT fk_multa_motorista FOREIGN KEY (motorista_id) REFERENCES motoristas(id),
    CONSTRAINT ck_multa_valor CHECK (valor > 0),
    INDEX idx_multa_data (data_infracao, hora_infracao),
    INDEX idx_multa_veiculo (veiculo_id, data_infracao)
);
