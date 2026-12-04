/**
 * Comportamento da página de Agendamentos.
 *
 * Responsabilidades:
 *  - Seleção inicial de data e atalhos rápidos (Hoje, Amanhã, +2 dias).
 *  - Filtros da tabela de passageiros cadastrados.
 *  - Filtro interno nos modais de atribuição direta.
 *  - Filtros dos passageiros de cada veículo.
 *  - Preenchimento do modal de edição de passageiro.
 *  - Seleção de pessoa nos resultados renderizados pelo Thymeleaf/HTMX.
 *  - Busca e atualização dinâmica de cidade e destino.
 *  - Verificação e escolha direta de veículos disponíveis.
 *  - Reabertura automática do modal de agendamento.
 *
 * IMPORTANTE:
 * A busca de pessoas, cidades e destinos é responsabilidade do HTMX:
 * o servidor devolve os <button> dos resultados a cada requisição.
 * Este arquivo não usa fetch() para buscar essas opções;
 * apenas trata o clique (delegação no document) e a limpeza dos campos.
 */

(() => {
    if (window.__agendamentoModalInit) return;
    window.__agendamentoModalInit = true;

    const $ = (id) => document.getElementById(id);
    const chaveRolagemCarros = "agendamentos-carros-rolagem";
    const chaveFiltroSaidaCarros = "agendamentos-carros-filtro-saida";
    const paginaCarros = window.location.pathname.endsWith("/agendamentos/carros");
    const chaveRetornoPessoa = "agendamentos-retorno-passageiros";
    let retornoEdicaoPessoa = null;

    if (paginaCarros) {
        const rolagemSalva = sessionStorage.getItem(chaveRolagemCarros);
        if (rolagemSalva !== null) {
            sessionStorage.removeItem(chaveRolagemCarros);
            const posicao = Number(rolagemSalva);
            if (Number.isFinite(posicao) && !window.location.hash) {
                requestAnimationFrame(() => window.scrollTo(0, posicao));
            }
        }
    }

    const ehElemento = (e, seletor) =>
        e.target instanceof Element && e.target.matches(seletor);

    const normalizar = (texto) =>
        (texto ?? "")
            .normalize("NFD")
            .replace(/[\u0300-\u036f]/g, "")
            .toLowerCase();

    const mensagem = (id, texto) => {
        const el = $(id);
        if (el) el.textContent = texto;
    };

    /** Esvazia uma lista de resultados renderizada pelo servidor (htmx). */
    const limpar = (id) => $(id)?.replaceChildren();

    function atualizarIndicacaoCamposAgendamento() {
        [
            ["pessoaBusca", "idPessoaAgendamento", "pessoaAgendamentoStatus", "Pessoa"],
            ["listaAgendamento", "listaAgendamento", "listaAgendamentoStatus", "Lista"],
            ["cidadeAgendamento", "idCidadeAgendamento", "cidadeAgendamentoStatus", "Cidade"],
            ["destinoAgendamento", "idDestinoAgendamento", "destinoAgendamentoStatus", "Destino"],
            ["chegadaAgendamento", "chegadaAgendamento", "horarioAgendamentoStatus", "Horário"]
        ].forEach(([campoId, valorId, statusId, nome]) => {
            const campo = $(campoId);
            if (!campo) return;
            const confirmado = Boolean($(valorId)?.value.trim());
            campo.classList.toggle("campo-confirmado", confirmado);
            mensagem(statusId, `${nome}: ${confirmado ? "confirmado" : "não confirmado"}.`);
        });
    }

    /* ------------------------------------------------------------------ */
    /* 0. Seleção Inicial de Data (UX Data-First)                         */
    /* ------------------------------------------------------------------ */

    function formatarDataLocalISO(diasOffset = 0) {
        const data = new Date();
        data.setDate(data.getDate() + diasOffset);
        const ano = data.getFullYear();
        const mes = String(data.getMonth() + 1).padStart(2, "0");
        const dia = String(data.getDate()).padStart(2, "0");
        return `${ano}-${mes}-${dia}`;
    }

    function aplicarAtalhoData(botao) {
        const offset = parseInt(botao.dataset.offset ?? "0", 10);
        const input = $("inputDataInicial");
        const form = $("formSelecaoDataInicial");
        if (!input) return;

        input.value = formatarDataLocalISO(offset);
        if (form) {
            form.requestSubmit();
        }
    }

    /* ------------------------------------------------------------------ */
    /* 1. Filtros da Tabela Principal de Passageiros                      */
    /* ------------------------------------------------------------------ */

    function aplicarFiltrosTabela() {
        const filtroTexto = $("filtroTexto");
        const filtroCidade = $("filtroCidade");
        const linhas = document.querySelectorAll(".linha-passageiro");
        const semResultados = $("semResultadosFiltro");
        const txt = normalizar(filtroTexto?.value);
        const cid = normalizar(filtroCidade?.value);
        const st = $("filtroStatus")?.value;
        const tipo = $("filtroTipoVeiculo")?.value;
        const residencia = $("filtroResidencia")?.value;

        let visiveis = 0;

        linhas.forEach((linha) => {
            const cidade = normalizar(linha.dataset.cidade);
            const bateTexto = !txt || ["nome", "telefone", "cpf", "destino", "lista", "especificacao"]
                .some(campo => normalizar(linha.dataset[campo]).includes(txt));
            const bateCidade = !cid || cidade.includes(cid);
            const mostrar = bateTexto && bateCidade && (!st || linha.dataset.status === st)
                && (!tipo || linha.dataset.tipo === tipo)
                && (!residencia || linha.dataset.residencia === residencia);

            linha.classList.toggle("d-none", !mostrar);
            const detalhes = linha.nextElementSibling;
            if (detalhes?.classList.contains("linha-passageiro-detalhes")) {
                detalhes.classList.toggle("d-none", !mostrar);
            }

            if (mostrar) visiveis++;
        });

        semResultados?.classList.toggle("d-none", visiveis > 0);
        mensagem("contagemPassageiros", `${visiveis} de ${linhas.length} passageiros`);
        if ($("btnPdfPassageiros")) $("btnPdfPassageiros").disabled = visiveis === 0;
    }

    function ordenarPassageiros() {
        const corpo = $("tabelaPassageiros")?.tBodies[0];
        if (!corpo) return;
        const campo = $("ordenacaoPassageiros")?.value;
        const direcao = $("direcaoOrdenacao")?.value === "desc" ? -1 : 1;
        const linhas = Array.from(corpo.querySelectorAll(".linha-passageiro")).map(linha => ({
            linha,
            detalhes: linha.nextElementSibling?.classList.contains("linha-passageiro-detalhes")
                ? linha.nextElementSibling
                : null
        }));
        linhas.sort((a, b) => {
            if (!campo) return Number(a.linha.dataset.ordemOriginal) - Number(b.linha.dataset.ordemOriginal);
            const primeiro = a.linha.dataset[campo] || "";
            const segundo = b.linha.dataset[campo] || "";
            if (!primeiro || !segundo) return primeiro ? -1 : segundo ? 1 : 0;
            return direcao * primeiro.localeCompare(segundo, "pt-BR", { sensitivity: "base", numeric: true });
        });
        const fim = $("semResultadosFiltro");
        linhas.forEach(({ linha, detalhes }) => {
            corpo.insertBefore(linha, fim);
            if (detalhes) corpo.insertBefore(detalhes, fim);
        });
    }

    function limparFiltrosTabela() {
        if ($("filtroTexto")) $("filtroTexto").value = "";
        if ($("filtroCidade")) $("filtroCidade").value = "";
        if ($("filtroStatus")) $("filtroStatus").value = "";
        if ($("filtroTipoVeiculo")) $("filtroTipoVeiculo").value = "";
        if ($("filtroResidencia")) $("filtroResidencia").value = "";
        if ($("ordenacaoPassageiros")) $("ordenacaoPassageiros").value = "";
        if ($("direcaoOrdenacao")) $("direcaoOrdenacao").value = "asc";

        ordenarPassageiros();
        aplicarFiltrosTabela();
    }

    function aplicarFiltroSaidaCarros() {
        const filtro = $("filtroSaidaCarros");
        if (!filtro) return;

        const carros = Array.from(document.querySelectorAll("[data-saida-confirmada]"));
        let visiveis = 0;
        let visiveisDepois0530 = 0;
        carros.forEach((carro) => {
            const confirmado = carro.dataset.saidaConfirmada === "true";
            const visivel = filtro.value === "todos"
                || (filtro.value === "confirmados" ? confirmado : !confirmado);
            carro.classList.toggle("d-none", !visivel);
            if (visivel) {
                visiveis++;
                if (carro.dataset.faixaHorario === "DEPOIS_0530") visiveisDepois0530++;
            }
        });
        document.querySelectorAll("[data-divisor-horario-carros]")
            .forEach((divisor) => divisor.classList.toggle("d-none", visiveisDepois0530 === 0));
        const semResultados = $("semCarrosFiltroSaida");
        if (semResultados) semResultados.hidden = carros.length === 0 || visiveis > 0;
    }

    function erroPersistenciaFiltroSaida() {
        const mensagem = $("erroFiltroSaidaCarros");
        if (mensagem) {
            mensagem.hidden = false;
            mensagem.textContent = "Não foi possível salvar o filtro neste navegador.";
        }
    }

    function filtrarPassageirosVeiculo(modal) {
        const valor = (campo) => normalizar(
            modal.querySelector(`[data-filtro='${campo}']`)?.value).trim();
        const pessoa = valor("pessoa");
        const cidade = valor("cidade");
        const destino = valor("destino");
        const digitos = /^[\d\s().+-]+$/.test(pessoa) ? pessoa.replace(/\D/g, "") : "";
        let visiveis = 0;

        modal.querySelectorAll(".js-passageiro-veiculo").forEach((linha) => {
            const batePessoa = !pessoa || ["nome", "telefone", "cpf"].some((campo) => {
                const texto = normalizar(linha.dataset[campo]);
                return texto.includes(pessoa) ||
                    (digitos && campo !== "nome" && texto.replace(/\D/g, "").includes(digitos));
            });
            const mostrar = batePessoa && normalizar(linha.dataset.cidade).includes(cidade)
                && normalizar(linha.dataset.destino).includes(destino);
            linha.classList.toggle("d-none", !mostrar);
            if (mostrar) visiveis++;
        });
        modal.querySelector(".js-sem-passageiros-veiculo")?.classList.toggle("d-none", visiveis > 0);
    }

    /* ------------------------------------------------------------------ */
    /* 2. Filtro nos Modais de Atribuição Direta ao Veículo               */
    /* ------------------------------------------------------------------ */

    function filtrarModalAtribuicao(modal, termoBruto) {
        if (!modal) return;

        const termo = normalizar(termoBruto).trim();

        let visiveis = 0;

        modal.querySelectorAll(".item-passageiro").forEach((item) => {
            const combina =
                !termo || normalizar(item.dataset.busca).includes(termo);

            item.classList.toggle("d-none", !combina);
            if (!combina) {
                const radio = item.querySelector("input[type='radio']");
                if (radio) radio.checked = false;
            }

            if (combina) visiveis++;
        });

        const botao = modal.querySelector(".js-atribuir-passageiro");
        if (botao) botao.disabled = visiveis === 0;
        modal
            .querySelector(".sem-resultados")
            ?.classList.toggle("d-none", visiveis > 0);
    }

    /* ------------------------------------------------------------------ */
    /* 3. Preenchimento do Modal de Edição do Passageiro                  */
    /* ------------------------------------------------------------------ */

    function preencherModalEdicao(botao) {
        const targetSelector = botao.getAttribute("data-bs-target");

        if (!targetSelector) return;

        const modal = document.querySelector(targetSelector);

        if (!modal) return;

        const {
            horario,
            acompanhantes,
            residencia,
            veiculoId,
            tipoVeiculoId
        } = botao.dataset;

        const selectTipoVeiculo =
            modal.querySelector("select[name='idTipoVeiculo']");

        if (selectTipoVeiculo && tipoVeiculoId) {
            selectTipoVeiculo.value = tipoVeiculoId;
        }

        reiniciarEdicaoEndereco(modal);

        const inputHorario =
            modal.querySelector("input[name='horarioChegada']");

        if (inputHorario && horario) {
            inputHorario.value = horario.substring(0, 5);
        }

        if (acompanhantes !== undefined) {
            modal.querySelectorAll("input[name='acompanhantes']").forEach((input) => {
                input.checked = input.value === acompanhantes;
            });
        }

        const checkResidencia =
            modal.querySelector(
                "input[id^='editarBusca-'][type='checkbox']"
            );

        if (checkResidencia && residencia !== undefined) {
            checkResidencia.checked = residencia === "true";
        }

        const selectVeiculo =
            modal.querySelector("select[name='idVeiculo']");

        if (selectVeiculo) {
            selectVeiculo.value = veiculoId || "";
        }
    }

    /* ------------------------------------------------------------------ */
    /* 4. Seleção de Pessoa (HTMX + Thymeleaf)                            */
    /* ------------------------------------------------------------------ */

    function limparSelecaoPessoa() {
        const id = $("idPessoaAgendamento");

        if (id) {
            id.value = "";
        }

        const selecionada = $("pessoaSelecionada");

        if (selecionada) {
            selecionada.classList.add("d-none");
        }
        const historico = $("buscarHistoricoPassageiro");
        if (historico) historico.disabled = true;
        limpar("historico-agendamento-container");
    }

    function selecionarPessoa({ id, nome, prioridade, cpf, telefone, especificacao, residencia }) {
        if (!id || !nome) {
            console.error(
                "Não foi possível selecionar a pessoa: ID ou nome ausente."
            );
            return;
        }

        const idInput = $("idPessoaAgendamento");
        const buscaInput = $("pessoaBusca");

        if (idInput) {
            idInput.value = id;
        }

        if (buscaInput) {
            buscaInput.value = nome;
        }

        const selecionada = $("pessoaSelecionada");

        if (selecionada) {
            const valores = {
                nome,
                cpf: cpf || "Não informado",
                telefone: telefone || "Não informado",
                especificacao: especificacao || "Não informada",
                prioridade: prioridade || "Consulte a especificação",
                residencia: residencia === true || residencia === "true" ? "Sim" : "Não"
            };
            selecionada.querySelectorAll("[data-pessoa-campo]").forEach((campo) => {
                campo.textContent = valores[campo.dataset.pessoaCampo];
            });
            selecionada.classList.remove("d-none");
        }

        const historico = $("buscarHistoricoPassageiro");
        if (historico) historico.disabled = false;
        limpar("historico-agendamento-container");
        mensagem("pessoaBuscaMensagem", "Pessoa selecionada.");

        $("pessoaResultados")?.replaceChildren();
        atualizarIndicacaoCamposAgendamento();
    }

    function aoDigitarPessoa() {
        limparSelecaoPessoa();
        limpar("pessoaResultados");

        mensagem(
            "pessoaBuscaMensagem",
            "Digite pelo menos 3 caracteres e selecione uma pessoa nos resultados."
        );
    }

    /* ------------------------------------------------------------------ */
    /* 5. Cidade e Destino                                                */
    /* ------------------------------------------------------------------ */

    function limparDestino() {
        const input = $("destinoAgendamento");

        if (input) {
            input.value = "";
        }

        const id = $("idDestinoAgendamento");

        if (id) {
            id.value = "";
        }

        limpar("destinoResultados");
    }

    function aoDigitarCidade(input) {
        const idCidadeInput = $("idCidadeAgendamento");

        if (idCidadeInput) {
            idCidadeInput.value = "";
        }

        const destino = $("destinoAgendamento");

        if (destino) {
            destino.disabled = true;
            destino.placeholder = "Selecione uma cidade primeiro";
        }

        limparDestino();

        mensagem(
            "destinoBuscaMensagem",
            "Selecione uma cidade antes de pesquisar o destino."
        );

        mensagem("cidadeBuscaMensagem", "Pesquise e selecione uma cidade.");
    }

    function selecionarCidade({ id, nome, estado }) {
        const idCidadeInput = $("idCidadeAgendamento");
        const anterior = idCidadeInput?.value;

        if ($("cidadeAgendamento")) {
            $("cidadeAgendamento").value = `${nome} - ${estado}`;
        }

        if (idCidadeInput) {
            idCidadeInput.value = id;
        }

        limpar("cidadeResultados");

        mensagem("cidadeBuscaMensagem", "Cidade selecionada.");

        const destino = $("destinoAgendamento");

        if (destino) {
            destino.disabled = false;
            destino.placeholder = "Digite o nome do destino";

            if (anterior !== id) {
                limparDestino();
            }

            mensagem(
                "destinoBuscaMensagem",
                "Pesquise e selecione um destino."
            );

            destino.focus();
        }
        atualizarIndicacaoCamposAgendamento();
    }

    function aoDigitarDestino(input) {
        const idDestino = $("idDestinoAgendamento");

        if (idDestino) {
            idDestino.value = "";
        }

        mensagem("destinoBuscaMensagem", "Pesquise e selecione um destino.");
    }

    function selecionarDestino(botao) {
        if ($("destinoAgendamento")) {
            $("destinoAgendamento").value = botao.textContent.trim();
        }

        if ($("idDestinoAgendamento")) {
            $("idDestinoAgendamento").value = botao.dataset.id;
        }

        limpar("destinoResultados");

        mensagem("destinoBuscaMensagem", "Destino selecionado.");
        atualizarIndicacaoCamposAgendamento();
    }

    function adicionarDestinoDinamico({ id, nome, idCidade }) {
        if (!id || !nome) return;

        if (idCidade && $("idCidadeAgendamento")) {
            $("idCidadeAgendamento").value = idCidade;
            const destinoInput = $("destinoAgendamento");
            if (destinoInput) destinoInput.disabled = false;
        }

        if ($("destinoAgendamento")) $("destinoAgendamento").value = nome;
        if ($("idDestinoAgendamento")) $("idDestinoAgendamento").value = id;

        limpar("destinoResultados");
        mensagem("destinoBuscaMensagem", "Destino selecionado.");
        atualizarIndicacaoCamposAgendamento();
    }

    function abrirCadastroDestino(botao) {
        const idCidade = $("idCidadeAgendamento")?.value;

        if (!idCidade) {
            mensagem(
                "cidadeBuscaMensagem",
                "Selecione uma cidade antes de cadastrar o destino."
            );

            $("cidadeAgendamento")?.focus();

            return;
        }

        const { urlPrefix, urlSuffix } = botao.dataset;

        window.htmx.ajax(
            "GET",
            `${urlPrefix}${idCidade}${urlSuffix}`,
            {
                target: "#modal",
                swap: "innerHTML"
            }
        );
    }

    /* ------------------------------------------------------------------ */
    /* 5b. Cidade e Destino nos modais de edição (htmx)                   */
    /* ------------------------------------------------------------------ */

    const grupoEdicao = (el) => el.closest(".js-endereco-edicao");

    function limparResultados(grupo) {
        grupo
            ?.querySelectorAll(".js-cidade-resultados, .js-destino-resultados")
            .forEach((el) => el.replaceChildren());
    }

    function restaurarDestinoOriginal(grupo) {
        const hidden = grupo?.querySelector("[name='idDestino']");

        if (hidden) hidden.value = hidden.dataset.original ?? "";
    }

    function bloquearDestino(grupo) {
        const destino = grupo.querySelector(".js-destino-input");

        destino.value = "";
        destino.disabled = true;
        destino.placeholder = "Selecione uma cidade primeiro";
    }

    function aoDigitarCidadeEdicao(input) {
        const grupo = grupoEdicao(input);

        if (!grupo) return;

        grupo.querySelector("[name='idCidade']").value = "";
        bloquearDestino(grupo);
        restaurarDestinoOriginal(grupo);
    }

    function selecionarCidadeEdicao(botao) {
        const grupo = grupoEdicao(botao);
        const { id, nome, estado } = botao.dataset;

        grupo.querySelector(".js-cidade-input").value = `${nome} - ${estado}`;
        grupo.querySelector("[name='idCidade']").value = id;
        limparResultados(grupo);

        const destino = grupo.querySelector(".js-destino-input");

        destino.disabled = false;
        destino.value = "";
        destino.placeholder = "Digite o nome do destino";
        restaurarDestinoOriginal(grupo);
        destino.focus();
    }

    function aoDigitarDestinoEdicao(input) {
        restaurarDestinoOriginal(grupoEdicao(input));
    }

    function selecionarDestinoEdicao(botao) {
        const grupo = grupoEdicao(botao);

        grupo.querySelector(".js-destino-input").value =
            botao.textContent.trim();
        grupo.querySelector("[name='idDestino']").value = botao.dataset.id;
        limparResultados(grupo);
    }

    function reiniciarEdicaoEndereco(modal) {
        modal.querySelectorAll(".js-endereco-edicao").forEach((grupo) => {
            grupo.querySelector(".js-cidade-input").value = "";
            grupo.querySelector("[name='idCidade']").value = "";
            bloquearDestino(grupo);
            restaurarDestinoOriginal(grupo);
            limparResultados(grupo);
        });
    }

    /* ------------------------------------------------------------------ */
    /* Mensagens de apoio depois que o htmx troca os resultados           */
    /* ------------------------------------------------------------------ */

    const TERMO_MINIMO_CIDADE = 2;

    function atualizarMensagemBusca(e) {
        const alvo = e.detail?.target;

        if (!alvo) return;

        const vazio = alvo.children.length === 0;

        if (alvo.id === "cidadeResultados") {
            const curto =
                ($("cidadeAgendamento")?.value ?? "").trim().length < TERMO_MINIMO_CIDADE;

            mensagem(
                "cidadeBuscaMensagem",
                curto
                    ? `Digite ao menos ${TERMO_MINIMO_CIDADE} letras para pesquisar.`
                    : vazio
                        ? "Nenhuma cidade encontrada."
                        : "Selecione uma cidade da lista."
            );
        } else if (alvo.id === "destinoResultados") {
            mensagem(
                "destinoBuscaMensagem",
                vazio
                    ? "Nenhum destino encontrado. Use “Cadastrar destino”."
                    : "Selecione um destino da lista."
            );
        }
    }

    /* ------------------------------------------------------------------ */
    /* 6. Verificação do agendamento                                      */
    /* ------------------------------------------------------------------ */

    function sincronizarVerificacao() {
        const resultado = $("resultadoVerificacao");
        const formulario = $("verificarAgendamentoForm");

        if (!resultado || !formulario) return;

        formulario.hidden = !resultado.hidden;
    }

    function editarDadosAgendamento() {
        const formulario = $("verificarAgendamentoForm");
        const resultado = $("resultadoVerificacao");

        if (formulario) {
            formulario.hidden = false;
        }

        if (resultado) {
            resultado.hidden = true;
        }
    }

    /* ------------------------------------------------------------------ */
    /* 7. Delegação Global de Eventos                                     */
    /* ------------------------------------------------------------------ */

    document.addEventListener("input", (e) => {
        if (ehElemento(e, "#pessoaBusca")) {
            aoDigitarPessoa();
        } else if (ehElemento(e, ".js-cidade-input")) {
            aoDigitarCidadeEdicao(e.target);
        } else if (ehElemento(e, ".js-destino-input")) {
            aoDigitarDestinoEdicao(e.target);
        } else if (ehElemento(e, "#cidadeAgendamento")) {
            aoDigitarCidade(e.target);
        } else if (ehElemento(e, "#destinoAgendamento")) {
            aoDigitarDestino(e.target);
        } else if (
            ehElemento(e, "#filtroTexto, #filtroCidade")
        ) {
            aplicarFiltrosTabela();
        } else if (ehElemento(e, ".busca-passageiro-input")) {
            filtrarModalAtribuicao(
                e.target.closest(".modal"),
                e.target.value
            );
        } else if (ehElemento(e, ".js-filtro-passageiro-veiculo")) {
            filtrarPassageirosVeiculo(e.target.closest(".modal"));
        }
        if (e.target instanceof Element && e.target.closest("#verificarAgendamentoForm")) {
            atualizarIndicacaoCamposAgendamento();
        }
    });

    document.addEventListener("change", (e) => {
        if (ehElemento(e, "#resultadoVerificacao input[name='acompanhantes']")) {
            document.querySelectorAll("#resultadoVerificacao .js-confirmar-agendamento")
                .forEach((botao) => { botao.disabled = true; });
            const status = e.target.form?.querySelector("[data-verificacao-status]");
            if (status) status.textContent = "Atualizando veículos permitidos...";
        }
    }, true);

    document.addEventListener("change", (e) => {
        if (e.target instanceof Element && e.target.closest("#verificarAgendamentoForm")) {
            atualizarIndicacaoCamposAgendamento();
        }
        if (ehElemento(e, "#filtroSaidaCarros")) {
            try {
                localStorage.setItem(chaveFiltroSaidaCarros, e.target.value);
            } catch (erro) {
                console.error("Não foi possível salvar o filtro de saída dos carros.", erro);
                erroPersistenciaFiltroSaida();
            }
            aplicarFiltroSaidaCarros();
        } else if (ehElemento(e, "#filtroStatus, #filtroTipoVeiculo, #filtroResidencia")) {
            aplicarFiltrosTabela();
        } else if (ehElemento(e, "#ordenacaoPassageiros, #direcaoOrdenacao")) {
            ordenarPassageiros();
        } else if (
            ehElemento(e, "#dataTopo") &&
            e.target.value
        ) {
            const urlAtual = window.location.pathname;

            const destino = urlAtual.includes("/carros")
                ? `${urlAtual}?data=${e.target.value}`
                : `/?data=${e.target.value}`;

            window.location.href = destino;
        }
    });

    document.addEventListener("click", (e) => {
        const alvo =
            e.target instanceof Element ? e.target : null;

        if (!alvo) return;

        const atalhoData = alvo.closest(".js-atalho-data");
        if (atalhoData) {
            aplicarAtalhoData(atalhoData);
            return;
        }

        document
            .querySelectorAll(".modal.show .js-endereco-edicao")
            .forEach((grupo) => {
                if (!grupo.contains(alvo)) limparResultados(grupo);
            });

        const btnEditarPassageiro =
            alvo.closest(".btn-abrir-edicao");

        if (btnEditarPassageiro) {
            preencherModalEdicao(btnEditarPassageiro);
            return;
        }

        if (alvo.closest("#btnLimparFiltros")) {
            limparFiltrosTabela();
            return;
        }

        const cidadeEdicao = alvo.closest(".js-cidade-resultados button");

        if (cidadeEdicao) {
            selecionarCidadeEdicao(cidadeEdicao);
            return;
        }

        const destinoEdicao = alvo.closest(".js-destino-resultados button");

        if (destinoEdicao) {
            selecionarDestinoEdicao(destinoEdicao);
            return;
        }

        const pessoa =
            alvo.closest("#pessoaResultados button");

        if (pessoa) {
            selecionarPessoa(pessoa.dataset);
            return;
        }

        const historico = alvo.closest("#buscarHistoricoPassageiro");
        if (historico) {
            const id = $("idPessoaAgendamento")?.value;
            const container = $("historico-agendamento-container");
            if (id && container && window.htmx) {
                container.textContent = "Carregando histórico...";
                window.htmx.ajax("GET",
                    `${historico.dataset.pessoasUrl}/${encodeURIComponent(id)}/historico-viagens?contextoAgendamento=true`,
                    {source: historico, target: container, swap: "innerHTML"});
            }
            return;
        }

        const cidade =
            alvo.closest("#cidadeResultados button");

        if (cidade) {
            selecionarCidade(cidade.dataset);
            return;
        }

        const destino =
            alvo.closest("#destinoResultados button");

        if (destino) {
            selecionarDestino(destino);
            return;
        }

        const cadastroDestino =
            alvo.closest("#abrirCadastroDestino");

        if (cadastroDestino) {
            abrirCadastroDestino(cadastroDestino);
            return;
        }

        if (alvo.closest("#editarDadosAgendamento")) {
            editarDadosAgendamento();
        }

        if (
            !alvo.closest(
                "#cidadeAgendamento, #cidadeResultados"
            )
        ) {
            limpar("cidadeResultados");
        }

        if (
            !alvo.closest(
                "#destinoAgendamento, #destinoResultados"
            )
        ) {
            limpar("destinoResultados");
        }
    });

    document.addEventListener("keydown", (e) => {
        if (
            e.key === "Enter" &&
            ehElemento(
                e,
                "#pessoaBusca, #cidadeAgendamento, #destinoAgendamento, .js-cidade-input, .js-destino-input"
            )
        ) {
            e.preventDefault();
        }
    });

    document.addEventListener("click", (e) => {
        if (
            paginaCarros &&
            e.target instanceof Element &&
            e.target.closest("[data-preservar-rolagem-carros]")
        ) {
            sessionStorage.setItem(chaveRolagemCarros, String(window.scrollY));
        }
    });

    document.addEventListener("click", (e) => {
        const botao = e.target.closest?.(".js-editar-pessoa-agendamento");
        const modal = botao?.closest(".modal-editar-agendamento");
        if (modal?.dataset.modalRetorno) {
            retornoEdicaoPessoa = modal.dataset.modalRetorno;
            delete modal.dataset.modalRetorno;
        }
    }, true);

    document.addEventListener("submit", (e) => {
        if (paginaCarros && e.target instanceof HTMLFormElement && e.target.method === "post") {
            sessionStorage.setItem(chaveRolagemCarros, String(window.scrollY));
        }
        if (!ehElemento(e, "#formPdfPassageiros")) return;
        const ids = $("idsPdfPassageiros");
        const linhas = document.querySelectorAll(".linha-passageiro:not(.d-none)");
        if (!linhas.length) {
            e.preventDefault();
            return;
        }
        ids.replaceChildren();
        linhas.forEach(linha => {
            const input = document.createElement("input");
            input.type = "hidden";
            input.name = "ids";
            input.value = linha.dataset.id;
            ids.appendChild(input);
        });
    });

    /* ------------------------------------------------------------------ */
    /* 8. Eventos dos Modais Bootstrap                                    */
    /* ------------------------------------------------------------------ */

    document.addEventListener("show.bs.modal", (e) => {
        if (e.target.matches?.(".modal-editar-agendamento")) {
            const retorno = e.relatedTarget?.dataset.modalRetorno || "";
            e.target.dataset.modalRetorno = retorno;
            e.target.querySelector("input[name='retornarAoVeiculo']").value =
                retorno.replace(/^passageirosVeiculoModal-/, "");
        }
        const input =
            e.target.querySelector(".busca-passageiro-input");

        if (!input) return;

        input.value = "";

        filtrarModalAtribuicao(e.target, "");
    });

    document.addEventListener("shown.bs.modal", (e) => {
        e.target
            .querySelector(".busca-passageiro-input")
            ?.focus();
    });

    document.addEventListener("hidden.bs.modal", (e) => {
        if (e.target.matches?.("[id^='editarAgendamentoModal-']")) {
            reiniciarEdicaoEndereco(e.target);
            e.target.querySelectorAll("input[name='acompanhantes']").forEach((input) => {
                input.checked = input.defaultChecked;
            });
            const busca = e.target.querySelector("input[name='buscarNaResidencia'][type='checkbox']");
            if (busca) busca.checked = busca.defaultChecked;
        }
        const retorno = e.target.dataset?.modalRetorno;
        if (retorno) {
            delete e.target.dataset.modalRetorno;
            const modal = $(retorno);
            if (modal) window.bootstrap.Modal.getOrCreateInstance(modal).show();
        }
    });

    /* ------------------------------------------------------------------ */
    /* 9. Eventos HTMX                                                    */
    /* ------------------------------------------------------------------ */

    document.addEventListener("htmx:beforeRequest", (e) => {
        if (e.detail?.elt?.matches?.(".js-editar-agendamento-form")) {
            const erro = e.detail.elt.querySelector(".js-erro-edicao-agendamento");
            if (erro) erro.hidden = true;
        }
        if (e.detail?.elt?.id === "pessoaBusca" &&
            (e.detail.elt.value.trim().length < 3 || $("idPessoaAgendamento")?.value)) {
            e.preventDefault();
        }
    });

    function historicoDaPessoaAtual(e) {
        const id = $("idPessoaAgendamento")?.value;
        const caminho = e.detail?.requestConfig?.path;
        return !!id && !!caminho &&
            caminho.split("?")[0].includes(`/${encodeURIComponent(id)}/historico-viagens`);
    }

    document.addEventListener("htmx:beforeSwap", (e) => {
        if (e.detail?.target?.id === "pessoaResultados") {
            const busca = $("pessoaBusca");
            if (!busca || busca.value.trim().length < 3 || $("idPessoaAgendamento")?.value ||
                e.detail.requestConfig?.parameters?.termo !== busca.value) {
                e.preventDefault();
            }
        }
        if (e.detail?.target?.id === "historico-agendamento-container" && !historicoDaPessoaAtual(e)) {
            e.preventDefault();
        }
    });

    document.addEventListener("htmx:beforeOnLoad", (e) => {
        if (retornoEdicaoPessoa && e.detail?.xhr?.getResponseHeader("HX-Refresh") === "true"
                && e.detail?.target?.id === "modal") {
            sessionStorage.setItem(chaveRetornoPessoa, JSON.stringify({
                pagina: window.location.pathname + window.location.search,
                modal: retornoEdicaoPessoa
            }));
        }
    });

    function informarFalhaHistorico(e) {
        if (e.detail?.target?.id === "historico-agendamento-container" && historicoDaPessoaAtual(e)) {
            e.detail.target.textContent = "Não foi possível carregar o histórico. Tente novamente.";
        }
    }
    document.addEventListener("htmx:responseError", informarFalhaHistorico);
    document.addEventListener("htmx:sendError", informarFalhaHistorico);

    document.addEventListener("htmx:afterSwap", (e) => {
        if (e.detail?.target?.id === "resultadoVerificacao") {
            sincronizarVerificacao();
        }
        if (e.detail?.target?.id === "modal-motorista-carro") {
            const modal = $("selecionarMotoristaModal");
            if (modal) {
                const retorno = e.detail.requestConfig?.elt?.dataset.modalRetorno;
                const anterior = retorno && $(retorno);
                if (anterior?.classList.contains("show")) {
                    modal.dataset.modalRetorno = retorno;
                    anterior.addEventListener("hidden.bs.modal", () =>
                        window.bootstrap.Modal.getOrCreateInstance(modal).show(), { once: true });
                    window.bootstrap.Modal.getOrCreateInstance(anterior).hide();
                } else {
                    window.bootstrap.Modal.getOrCreateInstance(modal).show();
                }
            }
        }
        if (e.detail?.target?.id === "modal" && retornoEdicaoPessoa
                && !e.detail.target.querySelector(".custom-modal-card")) {
            const retorno = $(retornoEdicaoPessoa);
            retornoEdicaoPessoa = null;
            if (retorno) window.bootstrap.Modal.getOrCreateInstance(retorno).show();
        }
    });

    function atualizarCartaoCarro(e, modalId) {
        const modal = (modalId && $(modalId)) || document.querySelector(".modal.show");
        const id = e.detail.veiculo;
        const data = e.detail.data;
        const atualizar = () => window.htmx.ajax("GET",
            `/agendamentos/carros/veiculos/${encodeURIComponent(id)}/cartao?data=${encodeURIComponent(data)}`,
            { target: `#carro-${id}`, swap: "outerHTML" });
        if (modal && modal.classList.contains("show")) {
            modal.addEventListener("hidden.bs.modal", atualizar, { once: true });
            window.bootstrap.Modal.getOrCreateInstance(modal).hide();
        } else {
            atualizar();
        }
    }
    document.addEventListener("motorista-atualizado", (e) => {
        if (paginaCarros) {
            atualizarCartaoCarro(e, "selecionarMotoristaModal");
            return;
        }
        const modal = $("selecionarMotoristaModal");
        const id = e.detail.veiculo;
        const data = e.detail.data;
        const atualizar = () => window.htmx.ajax("GET",
            `/agendamentos/veiculos/${encodeURIComponent(id)}/motorista-resumo?data=${encodeURIComponent(data)}`,
            { target: `#motorista-resumo-${id}`, swap: "outerHTML" });
        if (modal?.classList.contains("show")) {
            modal.addEventListener("hidden.bs.modal", atualizar, { once: true });
            window.bootstrap.Modal.getOrCreateInstance(modal).hide();
        } else {
            atualizar();
        }
    });
    document.addEventListener("passageiro-agendado-carro", (e) => atualizarCartaoCarro(e, "agendamentoModal"));
    document.addEventListener("carro-atualizado", (e) => atualizarCartaoCarro(e));

    function informarFalhaModalCarro(e) {
        const elemento = e.detail?.elt;
        const erro = $("erro-modal-motorista");
        if (elemento?.matches?.(".js-editar-agendamento-form")) {
            const aviso = elemento.querySelector(".js-erro-edicao-agendamento");
            if (aviso) {
                const resposta = e.detail?.xhr;
                const texto = resposta?.getResponseHeader("Content-Type")?.startsWith("text/plain")
                    ? resposta.responseText.trim() : "";
                aviso.textContent = texto || "Não foi possível salvar o agendamento. Tente novamente.";
                aviso.hidden = false;
            }
        } else if (elemento?.matches?.(".js-editar-pessoa-agendamento") && retornoEdicaoPessoa) {
            const retorno = $(retornoEdicaoPessoa);
            retornoEdicaoPessoa = null;
            window.alert("Não foi possível abrir a edição da pessoa. Tente novamente.");
            const anterior = elemento.closest(".modal");
            if (retorno && anterior?.classList.contains("show")) {
                anterior.addEventListener("hidden.bs.modal", () =>
                    window.bootstrap.Modal.getOrCreateInstance(retorno).show(), { once: true });
                window.bootstrap.Modal.getOrCreateInstance(anterior).hide();
            } else if (retorno) {
                window.bootstrap.Modal.getOrCreateInstance(retorno).show();
            }
        } else if (erro && elemento?.closest?.("#selecionarMotoristaModal")) {
            erro.hidden = false;
            erro.textContent = "Não foi possível concluir a operação. Verifique os dados e tente novamente.";
        } else if (elemento?.closest?.("#agendamentoModal") && $("erro-agendamento-carro")) {
            const erroAgendamento = $("erro-agendamento-carro");
            erroAgendamento.hidden = false;
            erroAgendamento.textContent = "Não foi possível concluir o agendamento. Verifique os dados e tente novamente.";
        } else if (e.detail?.target?.id === "modal-motorista-carro"
                || e.detail?.target?.id?.startsWith("motorista-resumo-")) {
            window.alert("Não foi possível atualizar o motorista. Tente novamente.");
        } else if (paginaCarros && (e.detail?.target?.id === "modal-agendamento-carro"
                || e.detail?.target?.id?.startsWith("carro-")
                || elemento?.closest?.("[id^='carro-']"))) {
            window.alert("Não foi possível atualizar o carro. Tente novamente.");
        }
    }
    document.addEventListener("htmx:responseError", informarFalhaModalCarro);
    document.addEventListener("htmx:sendError", informarFalhaModalCarro);

    document.addEventListener("htmx:afterSwap", atualizarMensagemBusca);

    function informarFalhaVerificacao(e) {
        const formulario = e.detail?.elt;
        if (!formulario?.matches?.(".js-reverificar-acompanhantes")) return;
        const status = formulario.querySelector("[data-verificacao-status]");
        if (status) status.textContent = "Não foi possível atualizar os veículos. Tente novamente.";
    }

    document.addEventListener("htmx:responseError", informarFalhaVerificacao);
    document.addEventListener("htmx:sendError", informarFalhaVerificacao);

    document.addEventListener("pessoa-criada", (e) => {
        if (e.detail) {
            selecionarPessoa(e.detail);
        }

        $("modal")?.replaceChildren();
    });

    document.addEventListener("destino-criado", (e) => {
        if (e.detail) {
            adicionarDestinoDinamico(e.detail);
        }

        $("modal")?.replaceChildren();
    });

    /* ------------------------------------------------------------------ */
    /* 10. Inicialização e Restauração de Estado                          */
    /* ------------------------------------------------------------------ */

    function iniciarPagina(raiz) {
        const filtroSaida = $("filtroSaidaCarros");
        if (filtroSaida && !filtroSaida.dataset.inicializado) {
            try {
                const salvo = localStorage.getItem(chaveFiltroSaidaCarros);
                if (Array.from(filtroSaida.options).some((opcao) => opcao.value === salvo)) {
                    filtroSaida.value = salvo;
                }
            } catch (erro) {
                console.error("Não foi possível restaurar o filtro de saída dos carros.", erro);
                erroPersistenciaFiltroSaida();
            }
            filtroSaida.dataset.inicializado = "true";
        }
        aplicarFiltroSaidaCarros();
        const retornoPessoa = sessionStorage.getItem(chaveRetornoPessoa);
        if (retornoPessoa && raiz === document.body && window.bootstrap) {
            sessionStorage.removeItem(chaveRetornoPessoa);
            const retorno = JSON.parse(retornoPessoa);
            if (retorno.pagina === window.location.pathname + window.location.search) {
                const modal = $(retorno.modal);
                if (modal) window.bootstrap.Modal.getOrCreateInstance(modal).show();
            }
        }
        const retornoEdicao = $("abrirPassageirosAposEdicao");
        if (retornoEdicao && raiz?.contains?.(retornoEdicao) && window.bootstrap) {
            const modal = $(retornoEdicao.dataset.modalId);
            retornoEdicao.remove();
            if (modal) window.bootstrap.Modal.getOrCreateInstance(modal).show();
        }
        const agendamentoCarro = $("abrirAgendamentoCarroAposCriacao");
        if (agendamentoCarro && raiz?.contains?.(agendamentoCarro) && window.htmx) {
            agendamentoCarro.remove();
            window.htmx.ajax("GET", agendamentoCarro.dataset.url, { target: "#modal-agendamento-carro", swap: "innerHTML" });
        }
        const abertura = $("abrirInsercaoAposCriacao");
        if (abertura && raiz?.contains?.(abertura) && window.bootstrap) {
            const modalInsercao = $(abertura.dataset.modalId);
            if (modalInsercao) {
                abertura.remove();
                window.bootstrap.Modal.getOrCreateInstance(modalInsercao).show();
            } else {
                abertura.hidden = false;
                abertura.className = "alert alert-warning d-block";
                abertura.textContent = "Não foi possível abrir a seleção de passageiros para o veículo. Atualize a página e tente novamente.";
            }
        }
        const tabela = $("tabelaPassageiros");
        if (tabela && raiz?.contains?.(tabela) && !tabela.dataset.filtrosInicializados) {
            const tipos = new Map();
            tabela.querySelectorAll(".linha-passageiro").forEach((linha, indice) => {
                linha.dataset.ordemOriginal = indice;
                tipos.set(linha.dataset.tipo, linha.dataset.tipoNome);
            });
            Array.from(tipos).sort((a, b) => a[1].localeCompare(b[1], "pt-BR")).forEach(([id, nome]) => {
                $("filtroTipoVeiculo").add(new Option(nome, id));
            });
            tabela.dataset.filtrosInicializados = "true";
        }
        aplicarFiltrosTabela();
        const inputDataInicial = $("inputDataInicial");
        if (inputDataInicial && !inputDataInicial.value) {
            inputDataInicial.value = formatarDataLocalISO(0);
            inputDataInicial.focus();
        }

        const modal = $("agendamentoModal");

        if (!modal || !raiz?.contains?.(modal)) return;

        const idCidade = $("idCidadeAgendamento")?.value;
        const destinoInput = $("destinoAgendamento");

        if (idCidade && destinoInput) {
            destinoInput.disabled = false;
            destinoInput.placeholder = "Digite o nome do destino";
        }

        atualizarIndicacaoCamposAgendamento();
        sincronizarVerificacao();
        $("listaAgendamento")?.dispatchEvent(new Event("change", { bubbles: true }));

        const resultado = $("resultadoVerificacao");

        const temEstado =
            modal.dataset.abrirAoCarregar === "true" ||
            $("idPessoaAgendamento")?.value ||
            $("idDestinoAgendamento")?.value ||
            (resultado && !resultado.hidden);

        if (temEstado && window.bootstrap) {
            const anterior = document.querySelector(".modal.show");
            if (anterior && anterior !== modal) {
                anterior.addEventListener("hidden.bs.modal", () => window.bootstrap.Modal.getOrCreateInstance(modal).show(), { once: true });
                window.bootstrap.Modal.getOrCreateInstance(anterior).hide();
            } else {
                window.bootstrap.Modal.getOrCreateInstance(modal).show();
            }
        }
    }

    if (window.htmx) {
        window.htmx.onLoad(iniciarPagina);
    } else if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", () => {
            iniciarPagina(document.body);
        });
    } else {
        iniciarPagina(document.body);
    }
})();
