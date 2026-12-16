# Portifólio de Gerenciamento — Secretaria de Transporte

Aplicação web para apoiar a gestão de uma secretaria de transporte: cadastro de pessoas e localidades, configuração de listas e regras, controle de veículos e organização de agendamentos de transporte.

O repositório contém dois módulos Java/Spring Boot:

- **`backend/`** — API REST, regras de negócio, autenticação e persistência.
- **`frontSpring/`** — interface web renderizada no servidor com Thymeleaf e interações HTMX.

## Funcionalidades

- **Pessoas:** cadastro, consulta, edição, arquivamento e reativação; a listagem mostra a verificação e permite filtrar por especificação e situação de verificação.
- **Prioridades e especificações:** a prioridade define a busca na residência e a quantidade máxima de acompanhantes. Uma especificação associa a pessoa à prioridade; as regras de listas selecionam as prioridades aceitas por veículo.
- **Cidades e destinos:** manutenção de cidades, estado e tempo de viagem (de 00:01 a 23:59), além dos destinos associados; consulta e gerenciamento de registros arquivados. Durações antigas de 24 horas ou mais são preservadas, mas precisam ser ajustadas para editar a cidade.
- **Tipos de veículo:** cadastro, consulta, edição, histórico e arquivamento de tipos de veículo.
- **Listas e regras:** criação de listas, configuração de regras de cadastro e de separação, consulta e arquivamento.
- **Agendamento:** inclusão de passageiros e veículos, consulta do histórico do passageiro, verificação de veículos permitidos e separação automática. A agenda é criada automaticamente no primeiro cadastro de passageiro ou veículo da data; não é necessário abrir o dia. Ao abrir um veículo, é possível selecionar um passageiro pendente ou iniciar um novo agendamento.
- **Mais de uma viagem no dia:** ao agendar novamente um passageiro que já possui agendamento ativo na data, confirme o aviso para criar outro registro, por exemplo, para uma busca de alta. O agendamento anterior é preservado. A migração V33 permite esses registros no banco; faça backup antes de atualizar.
- **Comprovante individual:** após agendar, use **Imprimir comprovante** para abrir o PDF; ele também pode ser gerado pelos detalhes do passageiro. O documento mostra o veículo e sua saída apenas quando já definidos e reflete os dados atuais do agendamento.
- **Cadastro de pessoas:** a lupa no campo de especificação abre o catálogo de opções ativas, com filtro e paginação; a busca digitada continua disponível.
- **Motoristas:** cadastro e edição de categorias e motoristas, com telefone único e uma categoria por motorista. Motoristas e categorias podem ser arquivados ou reativados; a exclusão definitiva é bloqueada enquanto houver vínculos. Veículos abertos podem receber um motorista ativo e horário de chegada da viagem; a seleção permite combinar filtros de nome e categoria, e o mesmo motorista pode ser vinculado a vários veículos no dia.
- **Frota e multas:** cadastro opcional de veículos próprios ou terceirizados, com tipo do catálogo, placa e Renavam, além do histórico de qual veículo esteve associado a cada motorista a partir de uma data. Veículos podem ser arquivados e reativados; a exclusão definitiva é bloqueada quando há histórico ou multas. O cadastro manual de multas usa veículos e cidades cadastrados, permite indicar o infrator ou consultar sugestões entre os motoristas que viajaram no veículo naquele dia, controlar o pagamento, arquivar ou excluir registros e imprimir um PDF com os dados da multa e as viagens do condutor no dia, incluindo saída e chegada. A migração V38 cria as tabelas iniciais e a V39 adiciona os novos campos de frota, viagem e multa.
- **Vínculos e tipificações:** na frota, vincule ou desvincule motoristas sem informar datas; o histórico registra início e fim e permite excluir vínculos sem viagens do mesmo motorista e veículo no período. O dia do encerramento é incluído no histórico; como os vínculos usam datas, um novo vínculo para o mesmo motorista pode ser iniciado no dia seguinte. A migração V40 cria um catálogo de tipificações inicialmente vazio: cadastre manualmente o código e a descrição antes de registrar novas multas. A multa guarda número do auto, código, descrição, pontos e, opcionalmente, boleto bancário ou de arrecadação (código de barras de 44 dígitos ou linha digitável de 47 ou 48 dígitos, com dígitos verificadores válidos). O PDF inclui o código numérico e as barras; confira os dados com o documento original antes de pagar.
- **Edição e chegada:** multas ativas podem ser editadas sem alterar sua situação de pagamento. No gerenciamento da viagem é possível salvar ou limpar a chegada do veículo mesmo sem motorista selecionado.
- **Passageiros do dia:** a ordem padrão segue o cadastro, independentemente do veículo atribuído; filtros por texto, cidade, status, tipo de veículo e busca na residência; ordenação por nome, cidade, chegada, saída ou tipo de veículo. A migração V34 fixa uma ordem para registros antigos, cuja ordem original não foi armazenada. O botão de PDF exporta os resultados visíveis na ordem escolhida. O PDF fica disponível para visualização e download na mesma sessão por até uma hora; são mantidos os 10 relatórios mais recentes.
- **Tabelas paginadas:** navegação numerada com acesso à primeira e à última página, preservando os filtros de busca, inclusive em motoristas, usuários e relatórios.
- **Investigações nos relatórios:** consulta individual de pessoas por nome ou CPF, incluindo arquivadas, com filtros de período, cidade, destino e atribuição de veículo. A análise de motoristas apresenta totais e cidades distintas por motorista, contando cada veículo uma vez por cidade, com passageiros, destinos e horários previstos; filtros de cidade e destino selecionam veículos que têm ao menos um passageiro correspondente.
- **Acesso:** autenticação, perfis cumulativos e gestão de usuários; cada usuário pode alterar seu nome de acesso e senha.

Os formulários de motoristas, categorias e usuários são abertos em modais. Na página de carros, a abertura também usa um modal, ao lado da separação automática, e em seguida oferece a inserção de passageiro, sem solicitar identificação. Informe na abertura se o carro tem quatro ou seis assentos de passageiros com cinto, sem contar o motorista. A separação automática usa no máximo quatro lugares; a inserção manual respeita a capacidade informada, contando passageiros e acompanhantes. Acima de quatro, o cartão recebe destaque.

Use **Gerenciar viagem** nos cartões de carros e veículos maiores para inserir, editar ou retirar passageiros, ajustar a previsão, registrar a saída real e selecionar motorista e veículo. Os cartões de carros mostram a especificação após o nome; nos carros e veículos maiores, as observações da pessoa e do agendamento são exibidas quando preenchidas. As ações de PDF e exclusão ficam no modal da viagem. No modal do carro, busque o motorista pelo nome ou use a lupa para filtrar e paginar; ao selecioná-lo na busca, o veículo sugerido é preenchido, podendo ser alterado antes de salvar. Nos carros de ajuste, a sugestão de saída é calculada a partir dos passageiros; uma previsão manual prevalece, e limpar o campo retorna ao cálculo automático sem alterar as regras de compatibilidade. A saída real informada usa a data da agenda. O código exibido identifica a viagem mesmo quando sua posição muda pela ordenação.

Na agenda, o histórico do passageiro, os dados da viagem e o catálogo de motoristas são carregados por fragmentos HTML via HTMX. Se um carregamento falhar, feche e reabra o modal ou tente novamente no histórico.

No gerenciamento da viagem, um resumo mostra os horários, motorista e veículo; use **Editar** para abrir os controles sem ocultar a lista de passageiros na tela principal. No editor do carro, a chegada pode ser alterada ou limpa sem modificar motorista e veículo. As lupas abrem catálogos separados de motoristas e veículos; a busca de veículos aceita placa ou identificação. Cada catálogo permite remover sua seleção sem alterar a outra; confirme em **Salvar motorista e veículo**. Passageiros com busca na residência recebem destaque amarelo.

O vínculo de motorista e veículo continua opcional, e é possível identificar o veículo da viagem mesmo sem motorista. Na seleção da viagem, sugere-se primeiro um veículo ativo do tipo correto com vínculo vigente; na falta dele, usa-se o último veículo identificado em viagem anterior. Para viagens no mesmo dia, a sugestão pelo histórico considera apenas horários de saída manualmente definidos e anteriores ao horário definido da viagem atual. A migração V41 registra o veículo físico da viagem sem preencher viagens antigas; por isso, sugestões de infrator usam apenas viagens com veículo identificado. O PDF da multa distingue saída prevista, saída real e chegada.

Ao cadastrar um novo passageiro pelo botão **Inserir** de um veículo comum, a lista **Encaixe** é selecionada e não pode ser alterada. Passageiros já pendentes mantêm sua lista original; carros abertos para emergência ou alta mantêm a lista da abertura. A migração V32 aproveita uma lista Encaixe ativa existente e suas regras ou cria uma lista com regras iniciais para os tipos e prioridades existentes. Revise e ajuste essas regras em Listas; usuários com acesso restrito precisam ter a lista liberada. Faça backup do banco antes de atualizar.

Na abertura de carros para alta ou emergência, a lista correspondente é selecionada automaticamente, fica bloqueada no agendamento iniciado pelo carro e não aparece no formulário de agendamento normal. O tipo cadastrado deve ser o carro de quatro lugares e sua saída fixa precisa atender ao horário do passageiro ao atribuí-lo; a capacidade real de passageiros é informada na abertura. Ao editar um passageiro já atribuído ao mesmo carro, a saída é preservada mesmo que o novo destino ou horário a torne tardia. A separação automática e a atribuição manual aceitam nesses carros somente passageiros da lista vinculada à abertura. A migração V31 aproveita listas ativas com esses nomes e preserva suas regras; quando não existem, cria as listas com regras iniciais para os tipos de veículo ativos e prioridades existentes, com tolerância de separação de zero para carros. Revise as regras ao adicionar prioridades ou tipos de veículo. Usuários com acesso restrito precisam ter essas listas liberadas na página de usuários. Faça backup do banco antes da atualização.

O PDF geral de carros inclui um quadro resumido dos demais veículos e as buscas na residência de todos os veículos, com saída e identificação do quadro. O total de pessoas a buscar no resumo inclui os passageiros marcados para busca e seus acompanhantes. A faixa anterior às 05:30 inclui saídas a partir das 20:00; horários indefinidos aparecem na faixa a partir das 05:30.

O site pode ser instalado como aplicativo (PWA) em navegadores compatíveis usando HTTPS ou localhost. No Android, use **Instalar aplicativo** quando o navegador oferecer a opção ou o menu do navegador; no iPhone/iPad, use **Compartilhar → Adicionar à Tela de Início**. O acesso e os dados continuam exigindo conexão e autenticação: apenas recursos estáticos são armazenados para instalação, não os dados de passageiros.

Na agenda, a saída confirmada destaca o veículo e pode ser desmarcada quando necessário. Desmarcar remove a confirmação e seu registro de horário e usuário; não apaga o veículo nem os passageiros.

Os cartões da agenda mostram ocupação, vagas disponíveis e os três horários da viagem. A cor indica a situação: branco antes da saída, verde após a saída e azul quando há chegada registrada.

Na agenda, o formulário de cadastro de destino e a reabertura do agendamento para carros especiais são carregados por HTMX. Para cadastrar um destino, primeiro selecione a cidade.

As operações disponíveis dependem das regras de negócio e das validações implementadas no backend.

Os relatórios mostram agendamentos e atribuições atuais, não comprovam viagens realizadas. Reatribuições ou exclusões não ficam registradas como histórico de auditoria; nomes, categorias e demais cadastros associados refletem seus valores atuais. Os totais de passageiros não incluem acompanhantes.

O painel geral e as análises por lista, cidade/destino e agendamento atualizam tabelas e dados dos gráficos por fragmentos HTML via HTMX. No painel, cada seção carrega independentemente; falhas são indicadas e podem ser tentadas novamente pelo filtro. Os gráficos continuam sendo desenhados no navegador.

No PDF de passageiros, os filtros são carregados e atualizados por HTMX; ao trocar a cidade, somente seus destinos são oferecidos. Se o carregamento falhar, atualize as opções antes de gerar o PDF.

Alterações de prioridade não atualizam automaticamente agendamentos existentes. Na edição é possível ajustar acompanhantes e busca na residência; para ativar a busca, ela precisa estar habilitada no cadastro da pessoa. A edição dos dados do passageiro mantém a regra e a tolerância originais quando o tipo de veículo não muda, mesmo se as regras atuais da lista não aprovarem os novos dados. Continuam valendo as verificações de capacidade e compatibilidade com o veículo. Os antigos valores cadastrados diretamente na pessoa permanecem disponíveis nos detalhes para consulta, mas não determinam novos agendamentos.

Prioridades podem ser arquivadas e reativadas. Uma prioridade arquivada impede novos agendamentos das pessoas que a utilizam, sem apagar vínculos ou agendamentos existentes. A exclusão definitiva exige remover seus vínculos com especificações e regras de lista, inclusive arquivadas.

A listagem de prioridades exibe a quantidade de especificações vinculadas, incluindo as arquivadas.

As migrações criam as prioridades BAIXA, MODERADA, ALTA e URGENTE inicialmente sem busca na residência e sem acompanhantes, preservando as associações existentes. Faça backup do banco antes de atualizar e configure essas prioridades conforme a necessidade antes de criar novos agendamentos.

**Atenção:** a migração V21 exclui as tabelas legadas `passageiros` e `veiculos` e todos os seus dados, sem migrá-los. Faça backup antes de atualizar. Os históricos passam a usar os agendamentos e veículos de agenda existentes; os dados legados não aparecerão nesses históricos.

## Arquitetura

```text
Navegador
   │
   ▼
frontSpring — Spring MVC, Thymeleaf e HTMX
   │ chamadas HTTP / JSON
   ▼
backend — API REST, aplicações e domínio
   │
   ├── Spring Data JPA
   ├── Flyway
   └── MySQL
```

O backend organiza funcionalidades em módulos de domínio — como `pessoa`, `localidades`, `tipoVeiculo`, `lista`, `agendamento` e `seguranca` — com camadas de entrada, aplicação, domínio e persistência. A interface web mantém módulos próprios e consome a API do backend.

### Tecnologias

| Área | Tecnologias |
|---|---|
| Linguagem e build | Java 27, Maven Wrapper |
| API e aplicação | Spring Boot, Spring MVC, Spring Validation |
| Interface web | Spring MVC, Thymeleaf, HTMX |
| Persistência | Spring Data JPA, MySQL 8, Flyway |
| Segurança | Spring Security, JWT |
| Cache | Spring Cache, Caffeine |
| Testes | JUnit e Spring Boot Test |
| Empacotamento | Dockerfiles para backend e frontend; Docker Compose na raiz |

As versões dos frameworks e bibliotecas estão declaradas em `backend/pom.xml` e `frontSpring/pom.xml`.

## Requisitos

- **JDK 27**, conforme configurado nos dois `pom.xml`.
- MySQL 8 acessível localmente ou em outro host.
- Docker apenas se for executar testes que dependam de containers ou preparar imagens.

Os projetos incluem Maven Wrapper, então não é necessário instalar Maven separadamente. No Windows, os comandos abaixo usam PowerShell e `mvnw.cmd`.

## Executar localmente

### 1. Criar o banco de dados

Crie o banco `secretaria_transporte` no MySQL e configure um usuário com permissões para acessá-lo. Na inicialização, o backend aplica as migrações Flyway encontradas em `backend/src/main/resources/db/migration`.

Exemplo de criação do schema:

```sql
CREATE DATABASE secretaria_transporte
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

### 2. Configurar e iniciar o backend

Abra um terminal PowerShell na raiz do repositório, configure as variáveis de ambiente e inicie a aplicação:

```powershell
cd backend

$env:DB_HOST = "localhost"
$env:DB_PORT = "3306"
$env:DB_BANCO = "secretaria_transporte"
$env:DB_USER = "<usuario-do-mysql>"
$env:DB_PASSWORD = "<senha-do-mysql>"
$env:JWT_SECRETS = "<segredo-forte-para-tokens>"
$env:JWT_ASSINATURA = "<chave-de-assinatura>"

.\mvnw.cmd spring-boot:run
```

Substitua os valores entre `<...>` pelos valores do seu ambiente. Não use credenciais de exemplo em ambientes compartilhados ou de produção.

O backend escuta na porta **8080** e publica a API sob o contexto **`/api`**.

### 3. Configurar e iniciar a interface

Em outro terminal PowerShell, na raiz do repositório:

```powershell
cd frontSpring

$env:API_BASE_URL = "http://localhost:8080/api"
$env:SERVER_PORT = "8081"

.\mvnw.cmd spring-boot:run
```

Com essa configuração, abra **http://localhost:8081/login**. O frontend usa `http://localhost:8080/api` como URL padrão da API quando `API_BASE_URL` não é definida. A porta 8081 é usada no exemplo para evitar conflito com a porta 80 configurada por padrão no módulo web.

### Configurações principais

| Variável | Módulo | Descrição |
|---|---|---|
| `DB_HOST` | Backend | Host do MySQL |
| `DB_PORT` | Backend | Porta do MySQL |
| `DB_BANCO` | Backend | Nome do banco de dados |
| `DB_USER` | Backend | Usuário do banco |
| `DB_PASSWORD` | Backend | Senha do banco |
| `JWT_SECRETS` | Backend | Segredo usado na configuração de tokens |
| `JWT_ASSINATURA` | Backend | Chave/configuração de assinatura dos tokens |
| `API_BASE_URL` | Frontend | URL base da API; padrão `http://localhost:8080/api` |
| `SERVER_PORT` | Frontend | Porta HTTP da interface; padrão definido no módulo |

As configurações adicionais ficam em `backend/src/main/resources/application.properties` e `frontSpring/src/main/resources/application.properties`.

## API

O endereço base é `http://localhost:8080/api`. Os principais grupos de recursos são:

| Recurso | Prefixo |
|---|---|
| Autenticação e usuários | `/auth` |
| Gestão de usuários e conta | `/usuarios` |
| Pessoas | `/pessoa` |
| Prioridades | `/prioridades` |
| Especificações | `/especificacao` |
| Cidades | `/cidade` |
| Destinos | `/destino` |
| Tipos de veículo | `/veiculo` |
| Listas e regras | `/lista` |
| Agendamentos | `/` (`/agendamentos` continua disponível) |
| Motoristas | `/motoristas` |
| Frota | `/frota` |
| Multas | `/multas` |

Exemplos de operações:

```text
POST   /api/auth/login
POST   /api/auth/atualizarToken
GET    /api/cidade
POST   /api/pessoa
GET    /api/lista/listar
POST   /api/agendamentos/dias/{data}/abrir
POST   /api/agendamentos/dias/{data}/separacao-automatica
```

Na separação automática de carros, cidades diferentes podem compartilhar um veículo se cada par de cidades já tiver sido associado ao mesmo veículo em uma data anterior. A combinação é válida nos dois sentidos e não dispensa as regras de capacidade e horário.

Consulte os controllers e DTOs do backend para os parâmetros, corpos de requisição, respostas e validações de cada operação. O endpoint `GET /api/health` verifica se a aplicação está respondendo.
Dados inválidos retornam HTTP 400; HTTP 401 indica falha de autenticação.

### Perfis de acesso

Os perfis são cumulativos: **Agendamento**, **Motoristas**, **Gestão operacional** e **Administração**. Usuários de agendamento podem cadastrar destinos; a edição e o arquivamento de localidades continuam restritos à gestão. Somente gestão e administração podem confirmar ou retirar a validação de pessoas. Uma pessoa validada não pode ser editada, arquivada, restaurada ou excluída até que sua validação seja retirada. Somente administradores gerenciam usuários; o último administrador ativo não pode perder o perfil, ser arquivado ou excluído.

A migração V24 converte o perfil antigo `USUARIO` em `AGENDAMENTO` e mantém os administradores. Sessões anteriores à atualização precisam entrar novamente. A alteração de senha invalida as demais sessões; nomes e senhas são alterados em **Minha conta** mediante confirmação da senha atual.

A migração V25 vincula novos cadastros de pessoas e agendamentos ao usuário autenticado. O autor permanece o mesmo após edições e é exibido pelo nome atual; registros anteriores aparecem como **Autor desconhecido**.

A migração V26 permite arquivar motoristas, categorias e usuários. Registros vinculados não podem ser excluídos; usuários arquivados perdem acesso e sessões anteriores não voltam a valer após a reativação. O administrador não pode arquivar ou excluir a própria conta.

## Testes e build

Execute os testes de cada módulo separadamente:

```powershell
cd backend
.\mvnw.cmd test
```

```powershell
cd frontSpring
.\mvnw.cmd test
```

Para gerar os artefatos:

```powershell
cd backend
.\mvnw.cmd clean package
```

```powershell
cd frontSpring
.\mvnw.cmd clean package
```

Os arquivos JAR são gerados no diretório `target/` de cada módulo.

## Estrutura do repositório

```text
.
├── backend/
│   ├── src/main/java/              # API, domínio, aplicações e adaptadores
│   ├── src/main/resources/
│   │   ├── db/migration/           # Migrações Flyway
│   │   └── application.properties  # Configuração do backend
│   ├── src/test/                   # Testes do backend
│   ├── Dockerfile
│   ├── pom.xml
│   └── mvnw.cmd
├── frontSpring/
│   ├── src/main/java/              # Controllers e aplicações da interface
│   ├── src/main/resources/
│   │   ├── templates/              # Páginas e fragmentos Thymeleaf
│   │   ├── static/                 # CSS, JavaScript e imagens
│   │   └── application.properties
│   ├── src/test/                   # Testes da interface
│   ├── pom.xml
│   └── mvnw.cmd
├── mysql-init/                     # Inicialização do MySQL via Docker
└── docker-compose.yml
```

## Docker e implantação

O Docker Compose sobe o MySQL, o backend e o frontend. Configure as variáveis do arquivo `.env.prod` antes de iniciar os serviços:

```powershell
docker compose --env-file .env.prod up --build
```

O Compose aguarda o MySQL ficar saudável antes de iniciar o backend e aguarda a API antes de iniciar o frontend. A interface fica disponível em `http://localhost:8081` e a API em `http://localhost:8080/api`. Os dados do MySQL são persistidos no volume `mysql_data`.

O usuário da aplicação e sua senha são provisionados a partir de `DB_USER` e `DB_PASSWORD`; não mantenha credenciais em scripts SQL versionados. `MYSQL_ROOT_PASSWORD` é opcional para uma instalação nova e, se omitida, mantém a senha padrão de desenvolvimento `root` para compatibilidade com volumes criados pela configuração anterior. Defina uma senha própria em ambientes não locais; a configuração de senha do MySQL não altera volumes já inicializados.

Antes de publicar ou implantar o sistema:

- forneça credenciais e segredos por um gerenciador de segredos ou variáveis de ambiente protegidas;
- substitua credenciais de desenvolvimento e revise os scripts de inicialização do banco;
- use segredos JWT fortes e exclusivos por ambiente;
- revise os perfis e os usuários administrativos antes de disponibilizar o sistema;
- restrinja o acesso ao banco e às rotas de administração conforme as regras de acesso desejadas;
- habilite HTTPS e revise CORS, logs e configurações de segurança.

## Observações

- As migrações Flyway são a fonte versionada da estrutura do banco; novas mudanças no schema devem ser feitas por novas migrações.
- A aplicação separa registros ativos e arquivados em funcionalidades como cidades, destinos, pessoas, veículos e listas.
- Este README documenta os módulos e comandos presentes no repositório; detalhes de payloads e regras específicas devem ser confirmados nos DTOs, controllers e testes correspondentes.
