UPDATE veiculos_agendamento
SET capacidade = 6
WHERE LOWER(nome_tipo_veiculo) = 'carro'
  AND capacidade = 4
  AND data >= CURRENT_DATE;
