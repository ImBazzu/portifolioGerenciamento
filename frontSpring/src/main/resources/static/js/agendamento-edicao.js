/**
 * Comportamento da página de Agendamentos.
 *
 * Responsabilidades:
 *  - Seleção inicial de data e atalhos rápidos (Hoje, Amanhã, +2 dias).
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
    const horarioAtual = () => {
        const agora = new Date();
        return `${String(agora.getHours()).padStart(2, "0")}:${String(agora.getMinutes()).padStart(2, "0")}`;
    };
    const chaveRolagemCarros = "agendamentos-carros-rolagem";
    const paginaCarros = () => Boolean(document.querySelector(".pagina-carros"));
    const chaveRetornoPessoa = "agendamentos-retorno-passageiros";
    let retornoEdicaoPessoa = null;

    if (paginaCarros()) {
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
        if (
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

        if (alvo.closest("#btnLimparFiltros")) return;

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

        if (alvo.closest("#buscarHistoricoPassageiro")) return;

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
            paginaCarros() &&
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
        if (paginaCarros() && e.target instanceof HTMLFormElement && e.target.method === "post"
                && !e.target.hasAttribute("hx-post") && e.target.getAttribute("hx-boost") !== "true") {
            sessionStorage.setItem(chaveRolagemCarros, String(window.scrollY));
        }
        if (!ehElemento(e, ".agenda-ui #formPdfPassageiros")) return;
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
        if (!window.htmx && e.target.matches?.("[id^='gerenciarCarroModal-'], [id^='passageirosVeiculoModal-']")) {
            e.target.querySelectorAll(".js-visao-viagem").forEach(resumo => {
                resumo.textContent = "Não foi possível carregar chegada, motorista e veículo.";
            });
        }
        if (e.target.matches?.(".js-editor-viagem")) {
            const retorno = e.relatedTarget?.dataset.modalRetorno || e.target.dataset.modalPrincipal;
            if (retorno) {
                e.target.dataset.modalPrincipal = retorno;
                e.target.dataset.modalRetorno = retorno;
            }
        }
        if (e.target.matches?.("[id^='excluirVeiculoModal-']")) {
            e.target.dataset.modalRetorno = e.relatedTarget?.dataset.modalRetorno || "";
        }
        if (e.target.matches?.("[id^='atribuirPassageiroCarroModal-'], [id^='atribuirPassageiroModal-']")) {
            e.target.dataset.modalRetorno = e.relatedTarget?.dataset.modalRetorno || "";
        }
        if (e.target.matches?.(".modal-editar-agendamento")) {
            const retorno = e.relatedTarget?.dataset.modalRetorno || "";
            e.target.dataset.modalRetorno = retorno;
            e.target.querySelectorAll("input[name='retornarAoVeiculo']").forEach(input => {
                input.value = retorno.replace(/^(passageirosVeiculoModal-|gerenciarCarroModal-)/, "");
            });
        }
    });

    document.addEventListener("shown.bs.modal", (e) => {
        if (e.target.dataset?.focarResumo) {
            delete e.target.dataset.focarResumo;
            e.target.querySelector(".resumo-viagem button")?.focus();
        }
        e.target
            .querySelector(".busca-passageiro-input")
            ?.focus();
    });

    document.addEventListener("click", (e) => {
        const botao = e.target.closest?.(".js-preencher-horario");
        if (!botao) return;
        const campo = $(botao.dataset.horarioAlvo);
        if (!campo || campo.type !== "time") return;
        if (botao.dataset.horario) {
            campo.value = botao.dataset.horario;
        } else {
            campo.value = horarioAtual();
        }
        campo.dispatchEvent(new Event("input", { bubbles: true }));
        campo.dispatchEvent(new Event("change", { bubbles: true }));
        campo.focus();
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
            if (modal && e.target.matches?.(".js-editor-viagem")) modal.dataset.focarResumo = "true";
            if (modal) window.bootstrap.Modal.getOrCreateInstance(modal).show();
        }
    });

    /* ------------------------------------------------------------------ */
    /* 9. Eventos HTMX                                                    */
    /* ------------------------------------------------------------------ */

    document.addEventListener("htmx:beforeSwap", (e) => {
        if (!paginaCarros() || !e.detail?.shouldSwap || e.detail.target?.id !== "conteudo-principal") return;
        const modal = document.querySelector(".modal.show");
        if (modal && window.bootstrap) {
            delete modal.dataset.modalRetorno;
            modal.classList.remove("fade");
            window.bootstrap.Modal.getOrCreateInstance(modal).hide();
        }
    });

    document.addEventListener("htmx:beforeRequest", (e) => {
        if (e.detail?.elt?.matches?.(".js-editar-agendamento-form")) {
            const erro = e.detail.elt.querySelector(".js-erro-edicao-agendamento");
            if (erro) erro.hidden = true;
        }
        if (e.detail?.elt?.id === "pessoaBusca" &&
            (e.detail.elt.value.trim().length < 3 || $("idPessoaAgendamento")?.value)) {
            e.preventDefault();
        }
        if (e.detail?.elt?.id === "buscarHistoricoPassageiro") {
            if (!$("idPessoaAgendamento")?.value) {
                e.preventDefault();
            } else {
                e.detail.target.textContent = "Carregando histórico...";
            }
        }
        if (e.detail?.elt?.matches?.(".js-visao-viagem")) {
            e.detail.target.textContent = "Carregando chegada, motorista e veículo...";
        }
    });

    function historicoDaPessoaAtual(e) {
        const id = $("idPessoaAgendamento")?.value;
        const caminho = e.detail?.requestConfig?.path;
        return !!id && !!caminho && (
            e.detail.requestConfig.parameters?.idPessoa === id ||
            caminho.split("?")[0].includes(`/${encodeURIComponent(id)}/historico-viagens`));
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
        if (e.detail?.target?.classList.contains("js-chegada-viagem")) {
            const chegada = e.detail.target.querySelector(".js-chegada-conteudo");
            const cartao = chegada && document.querySelector(`.viagem-cartao[data-viagem-id="${chegada.dataset.viagemId}"]`);
            if (cartao) {
                const horario = chegada.dataset.horarioChegada;
                const saiu = cartao.dataset.viagemSaiu === "true";
                cartao.classList.remove("viagem-prevista", "viagem-saiu", "viagem-chegada");
                cartao.classList.add(horario ? "viagem-chegada" : (saiu ? "viagem-saiu" : "viagem-prevista"));
                cartao.querySelector(".js-horario-chegada-cartao").textContent = horario || "—";
                cartao.querySelector(".viagem-situacao").textContent = horario
                    ? "Chegada registrada" : (saiu ? "Saiu" : "Não saiu");
            }
        }
        if (e.detail?.target?.id === "modal-motorista-carro") {
            const modal = $("selecionarMotoristaModal");
            if (modal) {
                const retorno = e.detail.requestConfig?.elt?.dataset.modalRetorno;
                const anterior = retorno && $(retorno);
                if (anterior?.classList.contains("show")) {
                    modal.dataset.modalRetorno = retorno;
                    if (anterior.matches(".js-editor-viagem")) delete anterior.dataset.modalRetorno;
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

    function posicionarCartaoCarro(cartao, faixaAnterior) {
        const linha = cartao.parentElement;
        const ordem = faixa => faixa === "ANTES_0530" ? 0 : faixa === "DEPOIS_0530" ? 1 : 2;
        if (cartao.dataset.faixaHorario !== faixaAnterior) {
            const proximo = Array.from(linha.querySelectorAll(":scope > [data-faixa-horario]"))
                .find(outro => outro !== cartao
                    && ordem(outro.dataset.faixaHorario) > ordem(cartao.dataset.faixaHorario));
            linha.insertBefore(cartao, proximo || null);
        }

        linha.querySelector("[data-divisor-horario-carros]")?.remove();
        const carros = Array.from(linha.querySelectorAll(":scope > [data-faixa-horario]"));
        const primeiroDepois = carros.find(item => item.dataset.faixaHorario === "DEPOIS_0530");
        if (primeiroDepois && carros.some(item => item.dataset.faixaHorario === "ANTES_0530")) {
            const divisor = document.createElement("div");
            divisor.className = "col-12 py-2";
            divisor.dataset.divisorHorarioCarros = "";
            const conteudo = document.createElement("div");
            conteudo.className = "d-flex align-items-center gap-3 text-primary fw-semibold";
            const titulo = document.createElement("span");
            titulo.textContent = "Veículos a partir das 05:30";
            const linhaHorizontal = document.createElement("hr");
            linhaHorizontal.className = "flex-grow-1 border-primary border-2 opacity-50";
            conteudo.append(titulo, linhaHorizontal);
            divisor.append(conteudo);
            linha.insertBefore(divisor, primeiroDepois);
        }
        $("filtroSaidaCarros")?.dispatchEvent(new Event("change", { bubbles: true }));
    }

    function atualizarAgendaOob(e, carros, modalId) {
        const indicado = modalId && $(modalId);
        const modal = indicado?.classList.contains("show") ? indicado : document.querySelector(".modal.show");
        const id = e.detail.veiculo;
        const data = e.detail.data;
        const retorno = modal?.dataset.modalRetorno
            || (modal?.id?.startsWith("gerenciarCarroModal-") ? modal.id : null);
        if (retorno) delete modal.dataset.modalRetorno;
        const atualizar = () => {
            const cartaoId = `carro-${id}`;
            const faixaAnterior = carros && $(cartaoId)?.dataset.faixaHorario;
            const fonte = $("agenda-atualizacao-htmx");
            if (!fonte) {
                window.alert("Não foi possível atualizar a agenda. Recarregue a página.");
                return;
            }
            const idsAtualizados = carros
                ? (e.detail.pendencias ? ["pendencias-carros", cartaoId] : [cartaoId])
                : ["agenda-veiculos", "agenda-insercao", "agenda-passageiros"];
            const anteriores = idsAtualizados.map(idAtualizado => $(idAtualizado));
            const filtros = carros ? [] : [
                "filtroTexto", "filtroCidade", "filtroStatus", "filtroTipoVeiculo", "filtroResidencia",
                "ordenacaoPassageiros", "direcaoOrdenacao"
            ].map(campo => [campo, $(campo)?.value]).filter(([, valor]) => valor !== undefined);
            const restaurarFiltros = (evento) => {
                if (evento.detail?.elt?.id !== "agenda-passageiros") return;
                document.removeEventListener("htmx:load", restaurarFiltros);
                filtros.forEach(([campo, valor]) => {
                    const elemento = $(campo);
                    if (!elemento) return;
                    elemento.value = valor;
                    elemento.dispatchEvent(new Event(elemento.tagName === "SELECT" ? "change" : "input", { bubbles: true }));
                });
            };
            if (!carros) document.addEventListener("htmx:load", restaurarFiltros);
            const carregados = new Set();
            let requisicaoConcluida = false;
            const concluir = () => {
                if (!requisicaoConcluida || carregados.size !== idsAtualizados.length) return;
                document.removeEventListener("htmx:load", acompanharCarregamento);
                const cartao = carros && $(cartaoId);
                if (cartao) posicionarCartaoCarro(cartao, faixaAnterior);
                const modalAtualizado = retorno && $(retorno);
                if (modalAtualizado) window.bootstrap.Modal.getOrCreateInstance(modalAtualizado).show();
            };
            const acompanharCarregamento = (evento) => {
                const elemento = evento.detail?.elt;
                if (idsAtualizados.includes(elemento?.id) && elemento !== anteriores[idsAtualizados.indexOf(elemento.id)]) {
                    carregados.add(elemento.id);
                    concluir();
                }
            };
            document.addEventListener("htmx:load", acompanharCarregamento);
            const aposRequisicao = (evento) => {
                if (evento.detail?.elt !== fonte) return;
                document.removeEventListener("htmx:afterRequest", aposRequisicao);
                const atualizado = evento.detail.successful && idsAtualizados.every((idAtualizado, indice) => {
                    const atual = $(idAtualizado);
                    return atual && atual !== anteriores[indice];
                });
                if (atualizado) {
                    requisicaoConcluida = true;
                    concluir();
                } else {
                    document.removeEventListener("htmx:load", restaurarFiltros);
                    document.removeEventListener("htmx:load", acompanharCarregamento);
                    window.alert("Não foi possível atualizar a agenda. Recarregue a página.");
                    const modalAtualizado = retorno && $(retorno);
                    if (modalAtualizado) window.bootstrap.Modal.getOrCreateInstance(modalAtualizado).show();
                }
            };
            document.addEventListener("htmx:afterRequest", aposRequisicao);
            const url = carros
                ? `/agendamentos/carros/atualizacao-oob?data=${encodeURIComponent(data)}&idVeiculo=${encodeURIComponent(id)}&pendencias=${!!e.detail.pendencias}`
                : `/agendamentos/atualizacao-oob?data=${encodeURIComponent(data)}`;
            window.htmx.ajax("GET", url, { source: fonte, target: fonte, swap: "none" });
        };
        if (modal && modal.classList.contains("show")) {
            modal.addEventListener("hidden.bs.modal", atualizar, { once: true });
            window.bootstrap.Modal.getOrCreateInstance(modal).hide();
        } else {
            atualizar();
        }
    }
    document.addEventListener("motorista-atualizado", (e) => {
        if (paginaCarros()) {
            atualizarAgendaOob(e, true, "selecionarMotoristaModal");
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
    document.addEventListener("passageiro-agendado-carro", (e) => atualizarAgendaOob(e, true, "agendamentoModal"));
    document.addEventListener("carro-atualizado", (e) => atualizarAgendaOob(e, true));
    document.addEventListener("agenda-atualizada", (e) => atualizarAgendaOob(e, false));

    document.addEventListener("htmx:beforeRequest", (e) => {
        if (e.detail?.elt?.id !== "abrirCadastroDestino") return;
        if (!$("idCidadeAgendamento")?.value) {
            e.preventDefault();
            mensagem("cidadeBuscaMensagem", "Selecione uma cidade antes de cadastrar o destino.");
            $("cidadeAgendamento")?.focus();
            return;
        }
        mensagem("destinoBuscaMensagem", $("idDestinoAgendamento")?.value
            ? "Destino selecionado." : "Pesquise e selecione um destino.");
    });

    function informarFalhaModalCarro(e) {
        const elemento = e.detail?.elt;
        if (elemento?.id === "abrirCadastroDestino") {
            mensagem("destinoBuscaMensagem", "Não foi possível abrir o cadastro de destino. Tente novamente.");
            return;
        }
        const visao = e.detail?.target?.closest?.(".js-visao-viagem");
        if (visao) {
            visao.textContent = "Não foi possível carregar chegada, motorista e veículo. Feche e abra a viagem para tentar novamente.";
            return;
        }
        const erro = $("erro-modal-motorista");
        const chegada = elemento?.closest?.(".js-chegada-viagem") || e.detail?.target?.closest?.(".js-chegada-viagem");
        if (chegada) {
            const aviso = chegada.querySelector(".js-erro-chegada");
            if (aviso) {
                aviso.textContent = "Não foi possível salvar a chegada. Tente novamente.";
                aviso.hidden = false;
            } else {
                chegada.textContent = "Não foi possível carregar a chegada. Feche e abra o modal para tentar novamente.";
            }
            return;
        }
        const resumo = elemento?.closest?.(".js-viagem-motorista") || e.detail?.target?.closest?.(".js-viagem-motorista");
        if (resumo) {
            const catalogo = e.detail?.target?.closest?.(".js-catalogo-motoristas");
            if (catalogo) {
                catalogo.dataset.carregado = "";
                catalogo.textContent = "Não foi possível carregar os motoristas. Feche e abra a busca para tentar novamente.";
                return;
            }
            const aviso = resumo.querySelector(".js-erro-motorista-viagem");
            if (aviso) {
                aviso.textContent = "Não foi possível concluir a operação. Tente novamente.";
                aviso.hidden = false;
            } else {
                resumo.insertAdjacentText("beforeend", " Não foi possível carregar motorista e veículo. Feche e abra o modal para tentar novamente.");
            }
        } else if (elemento?.matches?.(".js-editar-agendamento-form")) {
            const aviso = elemento.querySelector(".js-erro-edicao-agendamento");
            if (aviso) {
                const resposta = e.detail?.xhr;
                const texto = resposta?.getResponseHeader("Content-Type")?.startsWith("text/plain")
                    ? resposta.responseText.trim() : "";
                aviso.textContent = texto || "Não foi possível salvar o agendamento. Tente novamente.";
                aviso.hidden = false;
            }
        } else if (elemento?.matches?.(".js-atribuir-form")) {
            window.alert("Não foi possível inserir os passageiros. Verifique a seleção e tente novamente.");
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
        } else if (paginaCarros() && (e.detail?.target?.id === "modal-agendamento-carro"
                || e.detail?.target?.id === "pendencias-carros"
                || e.detail?.target?.id?.startsWith("carro-")
                || elemento?.closest?.("[id^='carro-'], #pendencias-carros"))) {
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
        if (!document.querySelector(".agenda-ui")) return;
        if (e.detail) {
            selecionarPessoa(e.detail);
        }

        $("modal")?.replaceChildren();
    });

    document.addEventListener("destino-criado", (e) => {
        if (!document.querySelector(".agenda-ui")) return;
        if (e.detail) {
            adicionarDestinoDinamico(e.detail);
        }

        $("modal")?.replaceChildren();
    });

    /* ------------------------------------------------------------------ */
    /* 10. Inicialização e Restauração de Estado                          */
    /* ------------------------------------------------------------------ */

    function iniciarPagina(raiz) {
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
        const inputDataInicial = $("inputDataInicial");
        if (inputDataInicial && !inputDataInicial.value) {
            inputDataInicial.value = formatarDataLocalISO(0);
            inputDataInicial.focus();
        }

        const modal = $("agendamentoModal");

        if (!modal || !raiz?.contains?.(modal)) return;

        const horario = modal.querySelector('[data-horario-atual="true"]');
        if (horario) {
            if (!horario.value) horario.value = horarioAtual();
            delete horario.dataset.horarioAtual;
        }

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
                if (anterior.dataset.modalRetorno) {
                    modal.dataset.modalRetorno = anterior.dataset.modalRetorno;
                    delete anterior.dataset.modalRetorno;
                }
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
