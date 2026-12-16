const carregarApexCharts = (() => {
    let carregamento;
    return () => {
        if (window.ApexCharts) return Promise.resolve(window.ApexCharts);
        if (!carregamento) {
            carregamento = new Promise((resolve, reject) => {
                const script = document.createElement('script');
                script.src = 'https://cdn.jsdelivr.net/npm/apexcharts@latest/dist/apexcharts.min.js';
                script.onload = () => window.ApexCharts
                    ? resolve(window.ApexCharts) : reject(new Error('Biblioteca de gráficos indisponível.'));
                script.onerror = () => reject(new Error('Não foi possível carregar a biblioteca de gráficos.'));
                document.head.appendChild(script);
            }).catch(erro => {
                carregamento = null;
                throw erro;
            });
        }
        return carregamento;
    };
})();

const relatoriosInicializados = new WeakSet();
function iniciarRelatorios(raiz) {
    const pdf = document.getElementById('formPdfPassageiros');
    const painel = document.getElementById('filtroForm');
    if (pdf?.closest('.relatorios') && raiz.contains(pdf) && !relatoriosInicializados.has(pdf)) {
        relatoriosInicializados.add(pdf);
        configurarPdfPassageiros();
    }
    if (painel && raiz.contains(painel) && !relatoriosInicializados.has(painel)) {
        relatoriosInicializados.add(painel);
        configurarPainel();
    }
}

if (window.htmx) {
    window.htmx.onLoad(iniciarRelatorios);
} else if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => iniciarRelatorios(document.body));
} else {
    iniciarRelatorios(document.body);
}

function configurarPainel() {
    const form = document.getElementById('filtroForm');
    const pagina = form.closest('.app-page');
    const alerta = document.getElementById('erroRelatorio');
    const graficos = {};
    const versoes = new WeakMap();
    const falhas = new Set();
    const secoes = {
        agendamentos: { graficos: ['chartAgendamentosPeriodo', 'chartAgendamentosDestino'], tabela: 'tabelaAgendamentosDetalhes', colunas: 3 },
        pessoas: { graficos: ['chartPessoasEspecificacao', 'chartPessoasMaisFrequentes'], tabela: 'tabelaPessoasFrequentes', colunas: 4 },
        veiculos: { graficos: ['chartVeiculosSituacao'] },
        operacional: { graficos: ['chartOperacionalDistribuicao'] }
    };

    function atualizarAlerta() {
        alerta.hidden = falhas.size === 0;
        alerta.textContent = falhas.size ? 'Não foi possível carregar todos os relatórios. Verifique a conexão e tente novamente.' : '';
    }

    function mensagemTabela(secao, mensagem) {
        if (!secao.tabela) return;
        const corpo = document.getElementById(secao.tabela);
        PaginacaoTabelas.limpar(corpo);
        corpo.replaceChildren();
        const celula = corpo.insertRow().insertCell();
        celula.colSpan = secao.colunas;
        celula.textContent = mensagem;
    }

    function iniciar(tipo) {
        const secao = secoes[tipo];
        document.getElementById(`metrics${tipo[0].toUpperCase()}${tipo.slice(1)}`).textContent = 'Carregando...';
        secao.graficos.forEach(id => {
            const container = document.getElementById(id);
            versoes.set(container, (versoes.get(container) || 0) + 1);
            if (graficos[id]) {
                graficos[id].destroy();
                delete graficos[id];
            }
            container.textContent = 'Carregando...';
        });
        mensagemTabela(secao, 'Carregando...');
    }

    function falhar(tipo) {
        falhas.add(tipo);
        atualizarAlerta();
        const secao = secoes[tipo];
        document.getElementById(`metrics${tipo[0].toUpperCase()}${tipo.slice(1)}`).textContent = `Não foi possível carregar ${tipo}.`;
        secao.graficos.forEach(id => {
            const container = document.getElementById(id);
            versoes.set(container, (versoes.get(container) || 0) + 1);
            container.textContent = 'Não foi possível carregar os dados deste gráfico.';
        });
        mensagemTabela(secao, 'Não foi possível carregar os dados.');
    }

    function renderizar(container) {
        const dados = container.querySelector('.js-grafico-painel');
        if (!dados) return;
        const pontos = Array.from(dados.querySelectorAll('.js-ponto'));
        const categorias = pontos.map(ponto => ponto.dataset.categoria);
        const valores = pontos.map(ponto => Number(ponto.dataset.valor));
        const extras = pontos.map(ponto => Number(ponto.dataset.extra));
        const tipo = dados.dataset.tipo;
        const empilhado = dados.dataset.empilhado === 'true';
        if (pontos.some(ponto => !ponto.hasAttribute('data-valor') || (empilhado && !ponto.hasAttribute('data-extra')))
                || valores.some(valor => !Number.isFinite(valor)) || (empilhado && extras.some(valor => !Number.isFinite(valor)))) {
            container.textContent = 'Não foi possível interpretar os dados deste gráfico.';
            return;
        }
        container.replaceChildren();
        if (!pontos.length || (tipo === 'donut' && valores.every(valor => valor === 0))) {
            container.textContent = 'Sem dados para o período selecionado.';
            return;
        }
        const series = tipo === 'donut' ? valores : [{ name: dados.dataset.serie, data: valores }];
        if (empilhado) series.push({ name: dados.dataset.serieExtra, data: extras });
        const versao = (versoes.get(container) || 0) + 1;
        versoes.set(container, versao);
        carregarApexCharts().then(ApexCharts => {
            if (!container.isConnected || versoes.get(container) !== versao) return;
            if (graficos[container.id]) graficos[container.id].destroy();
            const chart = new ApexCharts(container, {
                chart: { type: tipo, height: 400, stacked: empilhado, toolbar: { show: false } },
                series,
                labels: tipo === 'donut' ? categorias : undefined,
                xaxis: tipo === 'donut' ? undefined : { categories: categorias },
                plotOptions: { bar: { horizontal: dados.dataset.horizontal === 'true', borderRadius: 3 } },
                colors: dados.dataset.operacional === 'true' ? ['#2563eb', '#f59e0b', '#dc2626'] : ['#2563eb', '#dc2626', '#0d9488', '#f59e0b'],
                tooltip: { shared: false }
            });
            graficos[container.id] = chart;
            return chart.render();
        }).catch(error => {
            console.error(`Erro ao renderizar ${container.id}:`, error);
            if (container.isConnected && versoes.get(container) === versao) {
                container.textContent = 'Não foi possível exibir este gráfico.';
            }
        });
    }

    function renderizarAba() {
        document.querySelectorAll('.relatorios .tab-content.active .grafico-relatorio').forEach(renderizar);
    }

    document.querySelectorAll('.tab-btn').forEach(botao => botao.addEventListener('click', () => {
        document.querySelectorAll('.tab-btn, .relatorios .tab-content').forEach(elemento => elemento.classList.remove('active'));
        botao.classList.add('active');
        document.getElementById(botao.dataset.tab).classList.add('active');
        renderizarAba();
    }));

    form.addEventListener('submit', event => {
        event.preventDefault();
        const inicio = document.getElementById('dataInicio').value;
        const fim = document.getElementById('dataFim').value;
        if (inicio && fim && inicio > fim) {
            event.stopImmediatePropagation();
            alerta.textContent = 'A data de início não pode ser posterior à data de fim.';
            alerta.hidden = false;
        }
    }, true);
    pagina.addEventListener('htmx:beforeRequest', event => {
        const fonte = event.detail.elt;
        if (!fonte?.classList.contains('js-painel-fonte')) return;
        const inicio = document.getElementById('dataInicio').value;
        const fim = document.getElementById('dataFim').value;
        if (inicio && fim && inicio > fim) {
            event.preventDefault();
            alerta.textContent = 'A data de início não pode ser posterior à data de fim.';
            alerta.hidden = false;
            return;
        }
        falhas.delete(fonte.dataset.tipo);
        atualizarAlerta();
        iniciar(fonte.dataset.tipo);
    });
    pagina.addEventListener('htmx:afterSwap', event => {
        const fonte = event.detail.target;
        if (!fonte?.classList.contains('js-painel-fonte')) return;
        const tipo = fonte.dataset.tipo;
        const secao = secoes[tipo];
        if (!document.getElementById(`metrics${tipo[0].toUpperCase()}${tipo.slice(1)}`).querySelector('.metric-card')
                || secao.graficos.some(id => !document.getElementById(id).querySelector('.js-grafico-painel'))) {
            falhar(tipo);
            return;
        }
        if (secao.tabela) {
            const corpo = document.getElementById(secao.tabela);
            PaginacaoTabelas.paginar(corpo, Array.from(corpo.querySelectorAll('tr[data-linha]')), 'Páginas da tabela');
        }
        renderizarAba();
    });
    for (const evento of ['htmx:responseError', 'htmx:sendError']) {
        pagina.addEventListener(evento, event => {
            const fonte = event.detail.elt;
            if (!fonte?.classList.contains('js-painel-fonte')) return;
            console.error(`Erro ao consultar ${fonte.dataset.tipo}:`, event.detail.xhr?.status);
            falhar(fonte.dataset.tipo);
        });
    }
    if (!window.htmx) {
        alerta.textContent = 'Não foi possível carregar os relatórios. Atualize a página e tente novamente.';
        alerta.hidden = false;
    }
}

function configurarPdfPassageiros() {
    const form = document.getElementById('formPdfPassageiros');
    const erro = document.getElementById('erroPdfPassageiros');
    const gerar = form.querySelector('button[type="submit"]');
    form.addEventListener('submit', event => {
        const inicio = document.getElementById('pdfInicio').value;
        const fim = document.getElementById('pdfFim').value;
        if (inicio && fim && inicio > fim) {
            event.preventDefault();
            erro.textContent = 'A data de início não pode ser posterior à data de fim.';
            erro.hidden = false;
        } else {
            erro.hidden = true;
        }
    });
    form.addEventListener('htmx:beforeRequest', event => {
        if (event.detail.target?.id === 'filtrosPdfPassageiros') {
            erro.hidden = true;
            gerar.disabled = true;
        }
    });
    form.addEventListener('htmx:afterSwap', event => {
        if (event.detail.target?.id === 'filtrosPdfPassageiros') gerar.disabled = false;
    });
    for (const evento of ['htmx:responseError', 'htmx:sendError']) {
        form.addEventListener(evento, event => {
            if (event.detail.target?.id !== 'filtrosPdfPassageiros') return;
            erro.textContent = 'Não foi possível carregar os filtros. Verifique a conexão e tente atualizar as opções.';
            erro.hidden = false;
        });
    }
}
