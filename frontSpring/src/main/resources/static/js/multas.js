const multasInicializadas = new WeakSet();

function iniciarMultas(raiz) {
    const pagina = document.getElementById("novaMultaModal");
    if (!pagina || !raiz.contains(pagina) || multasInicializadas.has(pagina)) return;
    multasInicializadas.add(pagina);
    const veiculo = document.getElementById("veiculoId");
    const placa = document.getElementById("placa");
    const renavam = document.getElementById("renavam");

    if (veiculo && placa && renavam) {
        function atualizarDadosVeiculo() {
            const opcao = veiculo.options[veiculo.selectedIndex];
            const selecionado = Boolean(veiculo.value);
            placa.readOnly = selecionado;
            renavam.readOnly = selecionado;
            if (selecionado) {
                placa.value = opcao.dataset.placa;
                renavam.value = opcao.dataset.renavam;
            }
        }

        const codigo = document.getElementById("codigoInfracao");
        const opcoes = document.getElementById("codigosInfracao");
        const descricao = document.getElementById("descricaoInfracao");
        if (codigo && opcoes && descricao) {
            function atualizarTipificacao() {
                const opcao = Array.from(opcoes.options).find(item => item.value === codigo.value.trim());
                descricao.textContent = opcao ? opcao.dataset.descricao : "Código não cadastrado em Tipificações.";
                codigo.setCustomValidity(opcao ? "" : "Selecione um código de infração cadastrado.");
            }
            codigo.addEventListener("input", atualizarTipificacao);
            atualizarTipificacao();
        }

        veiculo.addEventListener("change", atualizarDadosVeiculo);
        atualizarDadosVeiculo();
    }

    const modal = document.getElementById("novaMultaModal");
    if (modal) {
        const form = modal.querySelector("form");
        const titulo = document.getElementById("tituloMulta");
        function selecionar(select, valor, nome, dados) {
            select.querySelectorAll("[data-temporario]").forEach(item => item.remove());
            if (valor && !Array.from(select.options).some(item => item.value === valor)) {
                const opcao = new Option(nome || valor, valor);
                opcao.dataset.temporario = "true";
                if (dados) Object.assign(opcao.dataset, dados);
                select.add(opcao);
            }
            select.value = valor || "";
        }
        modal.addEventListener("show.bs.modal", function (event) {
            const botao = event.relatedTarget;
            const dados = botao && botao.dataset.editUrl ? botao.dataset : null;
            form.reset();
            form.action = dados ? dados.editUrl : form.dataset.createUrl;
            titulo.textContent = dados ? "Editar multa" : "Cadastrar multa";
            if (dados) {
                selecionar(veiculo, dados.veiculo, dados.placa + " · veículo arquivado",
                    {placa: dados.placa, renavam: dados.renavam});
                selecionar(form.elements.motoristaId, dados.motorista, dados.motoristaNome);
                selecionar(form.elements.cidadeId, dados.cidade, dados.municipio);
                for (const [campo, valor] of Object.entries({
                    placa: dados.placa, renavam: dados.renavam, data: dados.data,
                    hora: dados.hora, codigoInfracao: dados.codigo, numeroAuto: dados.auto,
                    pontos: dados.pontos, valor: dados.valor, codigoBoleto: dados.boleto
                })) {
                    form.elements[campo].value = valor || "";
                }
            } else {
                form.querySelectorAll("[data-temporario]").forEach(item => item.remove());
            }
            veiculo.dispatchEvent(new Event("change"));
            if (dados) {
                placa.value = dados.placa;
                renavam.value = dados.renavam;
            }
            form.elements.codigoInfracao.dispatchEvent(new Event("input"));
        });
    }
    if (modal && modal.dataset.autoOpen === "true") {
        bootstrap.Modal.getOrCreateInstance(modal).show();
    }
}

if (window.htmx) {
    window.htmx.onLoad(iniciarMultas);
} else if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", () => iniciarMultas(document.body));
} else {
    iniciarMultas(document.body);
}
