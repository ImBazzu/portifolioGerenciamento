(() => {
    if (window.__agendamentoSelecaoViagemInit) return;
    window.__agendamentoSelecaoViagemInit = true;

    const $ = (id) => document.getElementById(id);
    const normalizar = (texto) =>
        (texto ?? "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

    function filtrarVeiculos(container, termo) {
        const busca = normalizar(termo).trim();
        container.querySelectorAll(".js-opcao-veiculo-viagem").forEach(opcao => {
            opcao.hidden = !normalizar(opcao.dataset.nome).includes(busca);
        });
    }

    function selecionarVeiculoViagem(form, id) {
        const campo = form.querySelector(".js-busca-veiculo-viagem");
        const opcao = Array.from(form.querySelectorAll(".js-resultados-veiculos .js-opcao-veiculo-viagem"))
            .find(item => item.dataset.id === id);
        form.elements.veiculoFrotaId.value = opcao?.dataset.id || "";
        campo.value = opcao?.dataset.nome || "";
        campo.setCustomValidity("");
        form.querySelector(".js-resultados-veiculos").hidden = true;
    }

    document.addEventListener("htmx:afterSwap", (e) => {
        if (e.detail?.target?.matches?.(".js-viagem-motorista")) {
            const form = e.detail.target.querySelector(".js-form-motorista-viagem");
            if (form) selecionarVeiculoViagem(form, form.elements.veiculoFrotaId.value);
        }
    });

    document.addEventListener("input", (e) => {
        if (!(e.target instanceof Element)) return;
        if (e.target.matches(".js-busca-motorista-viagem")) {
            const form = e.target.closest("form");
            form.elements.motoristaId.value = "";
            e.target.setCustomValidity(e.target.value.trim() ? "Selecione um motorista da lista." : "");
        } else if (e.target.matches(".js-busca-veiculo-viagem")) {
            const form = e.target.closest("form");
            form.elements.veiculoFrotaId.value = "";
            e.target.setCustomValidity(e.target.value.trim() ? "Selecione um veículo da lista." : "");
            const resultados = form.querySelector(".js-resultados-veiculos");
            filtrarVeiculos(resultados, e.target.value);
            resultados.hidden = !e.target.value.trim();
        } else if (e.target.matches(".js-filtro-catalogo-veiculos")) {
            const dialogo = e.target.closest("dialog");
            const lista = dialogo.querySelector(".js-lista-catalogo-veiculos");
            filtrarVeiculos(lista, e.target.value);
            const semResultados = dialogo.querySelector(".js-sem-resultados-veiculos");
            if (semResultados) semResultados.hidden = !!lista.querySelector(".js-opcao-veiculo-viagem:not([hidden])");
        }
    });

    document.addEventListener("click", (e) => {
        const removerMotorista = e.target.closest?.(".js-remover-motorista-viagem");
        if (removerMotorista) {
            const form = removerMotorista.closest("form");
            const busca = form.querySelector(".js-busca-motorista-viagem");
            if (window.htmx) window.htmx.trigger(busca, "htmx:abort");
            busca.value = "";
            busca.setCustomValidity("");
            form.elements.motoristaId.value = "";
            $(busca.getAttribute("aria-controls"))?.replaceChildren();
            removerMotorista.closest("dialog").close();
            return;
        }
        const removerVeiculo = e.target.closest?.(".js-remover-veiculo-viagem");
        if (removerVeiculo) {
            selecionarVeiculoViagem(removerVeiculo.closest("form"), "");
            removerVeiculo.closest("dialog").close();
            return;
        }
        const abrir = e.target.closest?.(".js-abrir-catalogo-viagem");
        if (abrir) {
            const dialogo = $(abrir.dataset.dialogo);
            dialogo.showModal();
            const catalogo = dialogo.querySelector(".js-catalogo-motoristas");
            if (catalogo && !catalogo.dataset.carregado) {
                if (window.htmx) {
                    catalogo.dataset.carregado = "true";
                    catalogo.textContent = "Carregando motoristas...";
                    window.htmx.trigger(catalogo, "abrir-catalogo");
                } else {
                    catalogo.textContent = "Não foi possível carregar os motoristas.";
                }
            }
            return;
        }
        const fechar = e.target.closest?.(".js-fechar-catalogo-viagem");
        if (fechar) {
            fechar.closest("dialog").close();
            return;
        }
        const veiculo = e.target.closest?.(".js-opcao-veiculo-viagem");
        if (veiculo) {
            selecionarVeiculoViagem(veiculo.closest("form"), veiculo.dataset.id);
            veiculo.closest("dialog")?.close();
            return;
        }
        const opcao = e.target.closest?.(".js-opcao-motorista-viagem");
        if (!opcao) return;
        const form = opcao.closest("form");
        const busca = form.querySelector(".js-busca-motorista-viagem");
        if (window.htmx) window.htmx.trigger(busca, "htmx:abort");
        busca.value = opcao.dataset.nome;
        busca.setCustomValidity("");
        form.elements.motoristaId.value = opcao.dataset.id;
        selecionarVeiculoViagem(form, opcao.dataset.veiculo || "");
        const dialogo = opcao.closest("dialog");
        if (dialogo) dialogo.close();
        else opcao.parentElement.replaceChildren();
    });

    document.addEventListener("htmx:beforeSwap", (e) => {
        if (e.detail?.target?.id?.startsWith("motoristaResultados-")) {
            const busca = e.detail.target.closest("form")?.querySelector(".js-busca-motorista-viagem");
            if (!busca || busca.value.trim() !== (e.detail.requestConfig?.parameters?.nome || "").trim()
                    || busca.closest("form").elements.motoristaId.value) e.preventDefault();
        }
    });
})();
