ALTER TABLE agendamentos
    ADD COLUMN ordem_cadastro BIGINT NOT NULL AUTO_INCREMENT,
    ADD UNIQUE KEY uk_agendamento_ordem_cadastro (ordem_cadastro);
