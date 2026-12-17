const analisesInicializadas = new WeakSet();
function iniciarAnalise(raiz) {
    const form = document.getElementById('filtroAnalise');
    if (!form || !raiz.contains(form) || analisesInicializadas.has(form)) return;
    analisesInicializadas.add(form);
    const pagina = form.closest('.app-page');

    const inicio = document.getElementById('analiseInicio');
    const fim = document.getElementById('analiseFim');
    const erro = document.getElementById('erroAnalise');
    const status = document.getElementById('statusAnalise');
    const graficos = [];
    const dataLocal = data => {
        const ajustar = valor => String(valor).padStart(2, '0');
        return `${data.getFullYear()}-${ajustar(data.getMonth() + 1)}-${ajustar(data.getDate())}`;
    };
    const hoje = new Date();
    if (!inicio.value) inicio.value = dataLocal(new Date(hoje.getFullYear(), hoje.getMonth(), 1));
    if (!fim.value) fim.value = dataLocal(hoje);

    function renderizarGrafico(container) {
        const pontos = Array.from(container.querySelectorAll('.js-ponto'));
        let categorias = pontos.map(ponto => ponto.dataset.categoria);
        let valores = pontos.map(ponto => Number(ponto.dataset.ativos));
        if (container.dataset.inicio && container.dataset.fim) {
            const porDia = new Map(pontos.map(ponto => [ponto.dataset.data, Number(ponto.dataset.ativos)]));
            const cursor = new Date(`${container.dataset.inicio}T12:00:00Z`);
            const ultimo = new Date(`${container.dataset.fim}T12:00:00Z`);
            const diaSemana = new Intl.DateTimeFormat('pt-BR', { weekday: 'long', timeZone: 'UTC' });
            categorias = [];
            valores = [];
            while (cursor <= ultimo) {
                const data = cursor.toISOString().slice(0, 10);
                const [ano, mes, dia] = data.split('-');
                categorias.push(`${dia}/${mes}/${ano} · ${diaSemana.format(cursor)}`);
                valores.push(porDia.get(data) || 0);
                cursor.setUTCDate(cursor.getUTCDate() + 1);
            }
        }
        const series = [{ name: container.dataset.serieAtiva, data: valores }];
        if (container.dataset.serieCancelada) {
            series.push({ name: container.dataset.serieCancelada, data: pontos.map(ponto => Number(ponto.dataset.cancelados)) });
        }
        container.replaceChildren();
        if (!categorias.length || series.every(serie => serie.data.every(valor => valor === 0))) {
            container.textContent = 'Sem dados para o período selecionado.';
            return;
        }
        carregarApexCharts().then(ApexCharts => {
            if (!container.isConnected) return;
            const grafico = new ApexCharts(container, {
                chart: { type: container.dataset.tipo, height: 360, toolbar: { show: true } },
                series,
                xaxis: { categories: categorias, labels: { rotate: -45 } },
                yaxis: { min: 0, forceNiceScale: true },
                plotOptions: { bar: { horizontal: container.dataset.horizontal === 'true', distributed: false } },
                dataLabels: { enabled: false },
                noData: { text: 'Sem dados para o período selecionado.' },
                legend: { position: 'top' },
                tooltip: { shared: false }
            });
            graficos.push(grafico);
            return grafico.render();
        }).catch(falha => {
            console.error('Erro ao renderizar gráfico da análise:', falha);
            if (container.isConnected) container.textContent = 'Não foi possível exibir este gráfico.';
        });
    }

    form.addEventListener('htmx:beforeRequest', event => {
        if (event.detail.elt !== form) return;
        if (!inicio.value || !fim.value || inicio.value > fim.value) {
            event.preventDefault();
            erro.textContent = 'Informe um período válido. A data inicial não pode ser posterior à data final.';
            erro.hidden = false;
            return;
        }
        erro.hidden = true;
        status.textContent = 'Carregando agendamentos...';
    });

    pagina.addEventListener('htmx:beforeSwap', event => {
        if (event.detail.target?.id === 'resultadosAnalise' && event.detail.shouldSwap) {
            graficos.splice(0).forEach(grafico => grafico.destroy());
        }
    });
    pagina.addEventListener('htmx:afterSwap', event => {
        if (event.detail.target?.id !== 'resultadosAnalise') return;
        const resultado = event.detail.target.querySelector('.js-resultados-analise');
        if (!resultado) {
            erro.textContent = 'Não foi possível interpretar os dados deste relatório.';
            erro.hidden = false;
            status.textContent = '';
            return;
        }
        status.textContent = `${new Intl.NumberFormat('pt-BR').format(Number(resultado.dataset.total))} marcação(ões) no período.`;
        resultado.querySelectorAll('.js-grafico-analise').forEach(renderizarGrafico);
        resultado.querySelectorAll('.js-tabela-analise').forEach(corpo => {
            PaginacaoTabelas.paginar(corpo, Array.from(corpo.querySelectorAll('tr[data-linha]')), 'Páginas da tabela');
        });
    });
    for (const evento of ['htmx:responseError', 'htmx:sendError']) {
        form.addEventListener(evento, event => {
            if (event.detail.elt !== form) return;
            console.error('Erro ao carregar análise de relatórios:', event.detail.xhr?.status);
            erro.textContent = 'Não foi possível carregar os dados deste relatório. Verifique a conexão e tente novamente.';
            erro.hidden = false;
            status.textContent = '';
        });
    }
    if (!window.htmx) {
        erro.textContent = 'Não foi possível carregar os dados deste relatório. Atualize a página e tente novamente.';
        erro.hidden = false;
    } else {
        window.htmx.trigger(form, 'carregar-analise');
    }
}

if (window.htmx) {
    window.htmx.onLoad(iniciarAnalise);
} else if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => iniciarAnalise(document.body));
} else {
    iniciarAnalise(document.body);
}
