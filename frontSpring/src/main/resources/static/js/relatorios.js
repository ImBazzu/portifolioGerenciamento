class RelatorioManager {
    constructor() {
        this.dados = {};
        this.graficos = {};
        this.baseUrl = document.querySelector('.relatorios').dataset.apiRelatorios;
        this.abortController = null;
        this.aba = 'agendamentos';
        document.querySelectorAll('.tab-btn').forEach(button => {
            button.addEventListener('click', () => this.trocarAba(button));
        });
        document.getElementById('btnFiltrar').addEventListener('click', () => this.carregar());
        document.getElementById('btnLimpar').addEventListener('click', () => {
            document.getElementById('filtroForm').reset();
            this.carregar();
        });
        document.getElementById('filtroForm').addEventListener('submit', event => {
            event.preventDefault();
            this.carregar();
        });
        this.carregar();
    }

    trocarAba(button) {
        document.querySelectorAll('.tab-btn, .relatorios .tab-content').forEach(element => element.classList.remove('active'));
        button.classList.add('active');
        this.aba = button.dataset.tab;
        document.getElementById(this.aba).classList.add('active');
        if (this.dados[this.aba]) this.renderizar(this.aba, this.dados[this.aba]);
        if (this.aba === 'agendamentos' && this.dados.operacional) this.renderizar('operacional', this.dados.operacional);
    }

    async carregar() {
        const inicio = document.getElementById('dataInicio').value;
        const fim = document.getElementById('dataFim').value;
        const alerta = document.getElementById('erroRelatorio');
        if (inicio && fim && inicio > fim) {
            alerta.textContent = 'A data de início não pode ser posterior à data de fim.';
            alerta.hidden = false;
            return;
        }
        alerta.hidden = true;
        if (this.abortController) this.abortController.abort();
        const controller = new AbortController();
        this.abortController = controller;
        this.dados = {};
        Object.values(this.graficos).forEach(chart => chart.destroy());
        this.graficos = {};
        document.querySelectorAll('.grafico-relatorio').forEach(element => {
            element.textContent = 'Carregando...';
        });
        this.mensagemTabela('tabelaAgendamentosDetalhes', 3, 'Carregando...');
        this.mensagemTabela('tabelaPessoasFrequentes', 4, 'Carregando...');
        const params = new URLSearchParams();
        if (inicio) params.set('dataInicio', inicio);
        if (fim) params.set('dataFim', fim);

        await Promise.all(['agendamentos', 'pessoas', 'veiculos', 'operacional'].map(async tipo => {
            const metricas = document.getElementById(`metrics${tipo[0].toUpperCase()}${tipo.slice(1)}`);
            metricas.textContent = 'Carregando...';
            try {
                const response = await fetch(`${this.baseUrl}/${tipo}?${params}`, {
                    headers: { Accept: 'application/json' }, signal: controller.signal
                });
                if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) {
                    throw new Error(`HTTP ${response.status}`);
                }
                const dados = await response.json();
                if (controller.signal.aborted) return;
                this.dados[tipo] = dados;
                this.renderizarMetricas(tipo, dados);
                if (this.aba === tipo || (this.aba === 'agendamentos' && tipo === 'operacional')) this.renderizar(tipo, dados);
            } catch (error) {
                if (error.name === 'AbortError') return;
                console.error(`Erro ao consultar ${tipo}:`, error);
                metricas.textContent = `Não foi possível carregar ${tipo}.`;
                const elementos = {
                    agendamentos: ['chartAgendamentosPeriodo', 'chartAgendamentosDestino'],
                    pessoas: ['chartPessoasEspecificacao', 'chartPessoasMaisFrequentes'],
                    veiculos: ['chartVeiculosSituacao'],
                    operacional: ['chartOperacionalDistribuicao']
                };
                elementos[tipo].forEach(id => {
                    document.getElementById(id).textContent = 'Não foi possível carregar os dados deste gráfico.';
                });
                if (tipo === 'agendamentos') this.mensagemTabela('tabelaAgendamentosDetalhes', 3, 'Não foi possível carregar os dados.');
                if (tipo === 'pessoas') this.mensagemTabela('tabelaPessoasFrequentes', 4, 'Não foi possível carregar os dados.');
                alerta.textContent = 'Não foi possível carregar todos os relatórios. Verifique a conexão e tente novamente.';
                alerta.hidden = false;
            }
        }));
    }

    renderizarMetricas(tipo, dados) {
        const itens = {
            agendamentos: [['Total de agendamentos', dados.totalAgendamentos], ['Cancelados', dados.agendamentosCancelados]],
            pessoas: [['Pessoas cadastradas', dados.totalPessoas], ['Ativas', dados.pessoasAtivas], ['Arquivadas', dados.pessoasArquivadas]],
            veiculos: [['Tipos cadastrados', dados.totalVeiculos], ['Tipos ativos', dados.veiculosAtivos], ['Tipos arquivados', dados.veiculosArquivados]],
            operacional: [['Não cancelados com veículo', dados.agendamentosAlocados], ['Não cancelados sem veículo', dados.agendamentosSemVeiculo]]
        };
        const container = document.getElementById(`metrics${tipo[0].toUpperCase()}${tipo.slice(1)}`);
        container.replaceChildren();
        itens[tipo].forEach(([rotulo, valor]) => {
            const card = document.createElement('div');
            card.className = 'metric-card';
            const titulo = document.createElement('div');
            titulo.className = 'metric-label';
            titulo.textContent = rotulo;
            const numero = document.createElement('p');
            numero.className = 'metric-value';
            numero.textContent = valor == null ? 'Indisponível' : new Intl.NumberFormat('pt-BR').format(valor);
            card.append(titulo, numero);
            container.append(card);
        });
    }

    renderizar(tipo, dados) {
        if (tipo === 'agendamentos') {
            this.grafico('chartAgendamentosPeriodo', 'bar', dados.agendamentosPorData,
                item => this.formatarData(item.data), item => item.quantidade, false, 'Agendamentos', [
                    { name: 'Não cancelados', data: (dados.agendamentosPorData || []).map(item => item.quantidade - item.cancelados) },
                    { name: 'Cancelados', data: (dados.agendamentosPorData || []).map(item => item.cancelados) }
                ]);
            this.grafico('chartAgendamentosDestino', 'bar', (dados.agendamentosPorDestino || []).slice(0, 10),
                item => item.destino, item => item.quantidade, true);
            this.tabela('tabelaAgendamentosDetalhes', dados.agendamentosPorData,
                item => [this.formatarData(item.data), item.quantidade, item.cancelados], 3);
        } else if (tipo === 'pessoas') {
            this.grafico('chartPessoasEspecificacao', 'donut', dados.pessoasPorEspecificacao, item => item.especificacao, item => item.quantidade, false, 'Pessoas');
            this.grafico('chartPessoasMaisFrequentes', 'bar', dados.pessoasMaisFrequentes, item => item.nome, item => item.totalAgendamentos, true);
            this.tabela('tabelaPessoasFrequentes', dados.pessoasMaisFrequentes,
                (item, index) => [index + 1, item.nome, item.especificacao, item.totalAgendamentos], 4);
        } else if (tipo === 'veiculos') {
            this.grafico('chartVeiculosSituacao', 'bar', [
                { situacao: 'Ativos', quantidade: dados.veiculosAtivos },
                { situacao: 'Arquivados', quantidade: dados.veiculosArquivados }
            ], item => item.situacao, item => item.quantidade, false, 'Tipos de veículo');
        } else if (tipo === 'operacional') {
            this.grafico('chartOperacionalDistribuicao', 'donut', [
                { categoria: 'Com veículo', quantidade: dados.agendamentosAlocados },
                { categoria: 'Sem veículo', quantidade: dados.agendamentosSemVeiculo },
                { categoria: 'Cancelados', quantidade: dados.agendamentosCancelados }
            ], item => item.categoria, item => item.quantidade);
        }
    }

    formatarData(data) {
        const partes = data.split('-');
        return partes.length === 3 ? `${partes[2]}/${partes[1]}/${partes[0]}` : data;
    }

    grafico(id, tipo, dados, rotulo, valor, horizontal = false, nomeSerie = 'Agendamentos', series = null) {
        const container = document.getElementById(id);
        if (this.graficos[id]) {
            this.graficos[id].destroy();
            delete this.graficos[id];
        }
        container.replaceChildren();
        if (!dados || dados.length === 0 || (tipo === 'donut' && dados.every(item => valor(item) === 0))) {
            container.textContent = 'Sem dados para o período selecionado.';
            return;
        }
        if (typeof ApexCharts === 'undefined') {
            container.textContent = 'Não foi possível carregar a biblioteca de gráficos.';
            return;
        }
        const categorias = dados.map(rotulo);
        const valores = dados.map(valor);
        const options = {
            chart: { type: tipo, height: 400, stacked: !!series, toolbar: { show: false } },
            series: tipo === 'donut' ? valores : (series || [{ name: nomeSerie, data: valores }]),
            labels: tipo === 'donut' ? categorias : undefined,
            xaxis: tipo === 'donut' ? undefined : { categories: categorias },
            plotOptions: { bar: { horizontal, borderRadius: 3 } },
            colors: id === 'chartOperacionalDistribuicao' ? ['#2563eb', '#f59e0b', '#dc2626'] : ['#2563eb', '#dc2626', '#0d9488', '#f59e0b'],
            tooltip: { shared: false }
        };
        const chart = new ApexCharts(container, options);
        this.graficos[id] = chart;
        chart.render().catch(error => {
            console.error(`Erro ao renderizar ${id}:`, error);
            if (this.graficos[id] === chart) container.textContent = 'Não foi possível exibir este gráfico.';
        });
    }

    mensagemTabela(id, colunas, mensagem) {
        const corpo = document.getElementById(id);
        PaginacaoTabelas.limpar(corpo);
        corpo.replaceChildren();
        const celula = corpo.insertRow().insertCell();
        celula.colSpan = colunas;
        celula.textContent = mensagem;
    }

    tabela(id, dados, valores, colunas) {
        const corpo = document.getElementById(id);
        PaginacaoTabelas.limpar(corpo);
        corpo.replaceChildren();
        if (!dados || dados.length === 0) {
            this.mensagemTabela(id, colunas, 'Sem dados para o período selecionado.');
            return;
        }
        dados.forEach((item, index) => {
            const linha = corpo.insertRow();
            valores(item, index).forEach(valor => {
                linha.insertCell().textContent = valor ?? '—';
            });
        });
        PaginacaoTabelas.paginar(corpo, Array.from(corpo.rows), 'Páginas da tabela');
    }
}

document.addEventListener('DOMContentLoaded', () => {
    if (document.getElementById('formPdfPassageiros')) configurarPdfPassageiros();
    if (document.getElementById('filtroForm')) window.relatorioManager = new RelatorioManager();
});

function configurarPdfPassageiros() {
    const form = document.getElementById('formPdfPassageiros');
    const erro = document.getElementById('erroPdfPassageiros');
    const status = document.getElementById('statusPdfPassageiros');
    const cidade = document.getElementById('pdfCidade');
    const destino = document.getElementById('pdfDestino');
    const botao = document.getElementById('carregarFiltrosPdf');
    let destinos = [];
    let controller;

    function preencher(select, valores, rotuloTodos) {
        const selecionados = new Set(Array.from(select.selectedOptions, option => option.value));
        select.replaceChildren();
        if (rotuloTodos) select.add(new Option(rotuloTodos, ''));
        valores.forEach(item => select.add(new Option(item.nome, item.id, false, selecionados.has(item.id))));
    }

    form.addEventListener('submit', event => {
        const inicio = document.getElementById('pdfInicio').value;
        const fim = document.getElementById('pdfFim').value;
        if (inicio && fim && inicio > fim) {
            event.preventDefault();
            erro.textContent = 'A data de início não pode ser posterior à data de fim.';
            erro.hidden = false;
        }
    });
    cidade.addEventListener('change', () => {
        preencher(destino, destinos.filter(item => !cidade.value || item.idCidade === cidade.value), 'Todos');
    });

    async function carregarOpcoes() {
        if (controller) controller.abort();
        controller = new AbortController();
        const requisicao = controller;
        botao.disabled = true;
        erro.hidden = true;
        status.textContent = 'Carregando opções dos filtros...';
        try {
            const response = await fetch(form.dataset.opcoesUrl, {
                headers: { Accept: 'application/json' }, signal: requisicao.signal
            });
            if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) {
                throw new Error(`HTTP ${response.status}`);
            }
            const dados = await response.json();
            if (requisicao.signal.aborted) return;
            preencher(document.getElementById('pdfListas'), dados.listas);
            preencher(cidade, dados.cidades, 'Todas');
            destinos = dados.destinos;
            preencher(destino, destinos.filter(item => !cidade.value || item.idCidade === cidade.value), 'Todos');
            preencher(document.getElementById('pdfTipoVeiculo'), dados.tiposVeiculo, 'Todos');
            status.textContent = 'Opções carregadas. Sem seleção, o relatório inclui todos.';
        } catch (error) {
            if (error.name === 'AbortError') return;
            console.error('Erro ao carregar filtros do PDF:', error);
            status.textContent = '';
            erro.textContent = 'Não foi possível carregar os filtros. Verifique se o frontend e o backend estão atualizados e em execução; depois tente atualizar as opções.';
            erro.hidden = false;
        } finally {
            if (controller === requisicao) botao.disabled = false;
        }
    }
    botao.addEventListener('click', carregarOpcoes);
    carregarOpcoes();
}
