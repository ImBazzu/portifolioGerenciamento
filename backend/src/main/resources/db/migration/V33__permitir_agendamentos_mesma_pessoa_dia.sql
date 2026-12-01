ALTER TABLE agendamentos
    ADD INDEX idx_agendamento_data_pessoa (data, pessoa_id),
    DROP INDEX uk_agendamento_pessoa_dia;
