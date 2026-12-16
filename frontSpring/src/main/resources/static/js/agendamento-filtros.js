(() => {
    if (window.__agendamentoFiltrosInit) return;
    window.__agendamentoFiltrosInit = true;

    const $ = (id) => document.getElementById(id);
    const chaveFiltroSaidaCarros = "agendamentos-carros-filtro-saida";
    const filtrosSaidaInicializados = new WeakSet();
    const normalizar = (texto) =>
        (texto ?? "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

    function aplicarFiltrosTabela() {
        const txt = normalizar($("filtroTexto")?.value);
        const cid = normalizar($("filtroCidade")?.value);
        const st = $("filtroStatus")?.value;
        const tipo = $("filtroTipoVeiculo")?.value;
        const residencia = $("filtroResidencia")?.value;
        const linhas = document.querySelectorAll(".linha-passageiro");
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

        $("semResultadosFiltro")?.classList.toggle("d-none", visiveis > 0);
        const contagem = $("contagemPassageiros");
        if (contagem) contagem.textContent = `${visiveis} de ${linhas.length} passageiros`;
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

    document.addEventListener("htmx:historyItemCreated", (e) => {
        if (!$("tabelaPassageiros")) return;
        const fragmento = document.createElement("template");
        fragmento.innerHTML = e.detail.item.content;
        [
            "filtroTexto", "filtroCidade", "filtroStatus", "filtroTipoVeiculo",
            "filtroResidencia", "ordenacaoPassageiros", "direcaoOrdenacao"
        ].forEach((id) => {
            const atual = $(id);
            const salvo = fragmento.content.querySelector(`#${id}`);
            if (atual instanceof HTMLInputElement && salvo instanceof HTMLInputElement) {
                salvo.setAttribute("value", atual.value);
            } else if (atual instanceof HTMLSelectElement && salvo instanceof HTMLSelectElement) {
                Array.from(salvo.options).forEach((opcao, indice) => {
                    opcao.toggleAttribute("selected", atual.options[indice]?.selected ?? false);
                });
            }
        });
        e.detail.item.content = fragmento.innerHTML;
    });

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

    function filtrarModalAtribuicao(modal, termoBruto) {
        if (!modal) return;
        const termo = normalizar(termoBruto).trim();
        let visiveis = 0;
        let selecionados = 0;
        let assentosSelecionados = 0;
        modal.querySelectorAll(".item-passageiro").forEach((item) => {
            const combina = !termo || normalizar(item.dataset.busca).includes(termo);
            item.classList.toggle("d-none", !combina);
            const checkbox = item.querySelector("input[name='idAgendamentos']");
            if (checkbox?.checked) {
                selecionados++;
                assentosSelecionados += Number(checkbox.dataset.pessoas || 1);
            }
            if (combina) visiveis++;
        });
        const botao = modal.querySelector(".js-atribuir-passageiro");
        const vagas = Number(modal.dataset.vagasDisponiveis);
        const totalPassageiros = modal.querySelectorAll(".item-passageiro").length;
        if (botao) botao.disabled = totalPassageiros === 0 || selecionados === 0 || assentosSelecionados > vagas;
        const resumo = modal.querySelector(".agenda-selecao-passageiros");
        if (resumo) {
            if (selecionados === 0) {
                resumo.textContent = `Selecione passageiros. Há ${vagas} vaga(s) disponível(is).`;
                resumo.classList.remove("text-danger");
            } else if (assentosSelecionados > vagas) {
                resumo.textContent = `${selecionados} passageiro(s) selecionado(s), ocupando ${assentosSelecionados} lugares. A viagem tem ${vagas} vaga(s); ajuste a seleção.`;
                resumo.classList.add("text-danger");
            } else {
                resumo.textContent = `${selecionados} passageiro(s) selecionado(s), ocupando ${assentosSelecionados} de ${vagas} vagas.`;
                resumo.classList.remove("text-danger");
            }
        }
        modal.querySelector(".sem-resultados")?.classList.toggle("d-none", visiveis > 0);
    }

    document.addEventListener("input", (e) => {
        if (!(e.target instanceof Element)) return;
        if (e.target.matches("#filtroTexto, #filtroCidade")) {
            aplicarFiltrosTabela();
        } else if (e.target.matches(".busca-passageiro-input")) {
            filtrarModalAtribuicao(e.target.closest(".modal"), e.target.value);
        } else if (e.target.matches(".js-filtro-passageiro-veiculo")) {
            filtrarPassageirosVeiculo(e.target.closest(".modal"));
        }
    });

    document.addEventListener("change", (e) => {
        if (!(e.target instanceof Element)) return;
        if (e.target.matches("#filtroSaidaCarros")) {
            try {
                localStorage.setItem(chaveFiltroSaidaCarros, e.target.value);
            } catch (erro) {
                console.error("Não foi possível salvar o filtro de saída dos carros.", erro);
                erroPersistenciaFiltroSaida();
            }
            aplicarFiltroSaidaCarros();
        } else if (e.target.matches("#filtroStatus, #filtroTipoVeiculo, #filtroResidencia")) {
            aplicarFiltrosTabela();
        } else if (e.target.matches("#ordenacaoPassageiros, #direcaoOrdenacao")) {
            ordenarPassageiros();
        } else if (e.target.matches("input[name='idAgendamentos']")) {
            filtrarModalAtribuicao(e.target.closest(".modal"), e.target.closest(".modal")?.querySelector(".busca-passageiro-input")?.value || "");
        }
    });

    document.addEventListener("click", (e) => {
        if (e.target instanceof Element && e.target.closest("#btnLimparFiltros")) limparFiltrosTabela();
    });

    document.addEventListener("show.bs.modal", (e) => {
        const input = e.target.querySelector(".busca-passageiro-input");
        if (!input) return;
        input.value = "";
        filtrarModalAtribuicao(e.target, "");
    });

    function iniciarFiltros(raiz) {
        const filtroSaida = $("filtroSaidaCarros");
        if (filtroSaida && !filtrosSaidaInicializados.has(filtroSaida)) {
            try {
                const salvo = localStorage.getItem(chaveFiltroSaidaCarros);
                if (Array.from(filtroSaida.options).some((opcao) => opcao.value === salvo)) {
                    filtroSaida.value = salvo;
                }
            } catch (erro) {
                console.error("Não foi possível restaurar o filtro de saída dos carros.", erro);
                erroPersistenciaFiltroSaida();
            }
            filtrosSaidaInicializados.add(filtroSaida);
        }
        aplicarFiltroSaidaCarros();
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
    }

    if (window.htmx) {
        window.htmx.onLoad(iniciarFiltros);
    } else if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", () => iniciarFiltros(document.body));
    } else {
        iniciarFiltros(document.body);
    }
})();
