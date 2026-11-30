# Relatórios

Em `/relatorios`, a página inicial apresenta os acessos às análises, ao painel e ao PDF. As páginas usam gráficos ApexCharts e informam quando os dados ou a biblioteca não podem ser carregados.

## Painel geral

Em `/relatorios/painel`, o período filtra os agendamentos; os totais cadastrais de pessoas e tipos de veículos independem das datas. A visão operacional apresenta:

- Total de agendamentos e cancelamentos, incluindo os cancelados no total.
- Agendamentos não cancelados com e sem veículo atribuído.
- Evolução por data, separando não cancelados e cancelados, com tabela de totais.
- Distribuição por situação operacional e os dez destinos mais frequentes entre agendamentos não cancelados.

As abas de pessoas e tipos de veículos mantêm os indicadores cadastrais. A lista das dez pessoas mais frequentes considera agendamentos não cancelados do período. Os nomes de destinos no painel são exibidos conforme cadastrados; para análise por cidade e destino, use a subpágina específica.

Os indicadores representam registros e atribuições atuais, **não viagens comprovadamente realizadas**. O sistema não registra quilometragem nem confirmação de realização.

## PDF de passageiros

Em `/relatorios/pdf-passageiros`, informe o período e os filtros desejados para gerar o PDF. É possível selecionar várias listas, uma cidade, um destino e um tipo de veículo; campos sem seleção incluem todos. As opções são carregadas automaticamente dos cadastros, inclusive os arquivados. Se necessário, clique em **Atualizar opções dos filtros**.

O PDF agrupa os agendamentos por passageiro, com CPF, telefone, especificação, data, lista, cidade, destino, tipo de veículo, horários e acompanhantes. O horário de saída é o horário programado do veículo exibido na agenda: informado manualmente ou calculado a partir de todos os passageiros do veículo. Sem veículo ou horário, aparece "Não informado". Os dados cadastrais exibidos são os atuais. O relatório inclui também agendamentos sem veículo atribuído e **não confirma que a viagem ocorreu**.

## Subpáginas de análise

- **Motoristas** (`/relatorios/investigacao/motoristas`): veículos abertos atribuídos por motorista no período; contagem operacional, não quilometragem nem confirmação de realização.
- **Pessoas** (`/relatorios/investigacao/pessoas`): pesquisa de pessoa, total e detalhes dos agendamentos.
- **Listas** (`/relatorios/listas`): marcações por lista, com cancelamentos separados.
- **Cidades/Destinos** (`/relatorios/cidades-destinos`): agendamentos por cidade e destino, com cancelamentos separados.
- **Agendamentos** (`/relatorios/agendamentos`): datas do período, inclusive dias sem agendamentos, meses e horários de saída por cidade.

As análises utilizam os dados de `/api/relatorios/passageiros-periodo`. Os gráficos nas investigações de motoristas e pessoas representam os registros da página atual.

As tabelas das análises e do painel são paginadas no navegador, com dez linhas por página, sem alterar os dados dos gráficos. As tabelas de passageiros de cada veículo também têm paginação independente. Nas investigações, a navegação entre páginas mantém os filtros selecionados.

## APIs do painel

Os endpoints `/api/relatorios/agendamentos`, `/api/relatorios/pessoas`, `/api/relatorios/veiculos` e `/api/relatorios/operacional` aceitam `dataInicio` e `dataFim` opcionais. As contagens de pessoas e tipos de veículos cadastrados não são filtradas por data. Os destinos e as pessoas frequentes consideram apenas agendamentos não cancelados. O endpoint operacional retorna os totais de agendamentos, atribuições, não atribuídos e cancelamentos; não calcula taxa de realização.
