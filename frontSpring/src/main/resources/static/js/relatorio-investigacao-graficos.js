document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('.relatorio-investigacao-grafico').forEach(elemento => {
        const tabela = document.getElementById(elemento.dataset.fonte);
        if (!tabela) {
            elemento.textContent = 'Sem dados para os filtros selecionados.';
            return;
        }
        const porCategoria = new Map();
        tabela.querySelectorAll('tr[data-grafico-categoria]').forEach(linha => {
            const categoria = linha.dataset.graficoCategoria;
            const valor = Number(linha.dataset.graficoValor || 1);
            porCategoria.set(categoria, (porCategoria.get(categoria) || 0) + valor);
        });

        if (porCategoria.size === 0) {
            elemento.textContent = 'Sem dados para os filtros selecionados.';
            return;
        }
        if (typeof ApexCharts === 'undefined') {
            elemento.textContent = 'Não foi possível carregar a biblioteca de gráficos.';
            return;
        }

        const veiculos = elemento.dataset.tipo === 'veiculos';
        const categorias = Array.from(porCategoria.keys());
        const grafico = new ApexCharts(elemento, {
            chart: { type: 'bar', height: 360, toolbar: { show: true } },
            series: [{
                name: veiculos ? 'Veículos atribuídos' : 'Agendamentos nesta página',
                data: Array.from(porCategoria.values())
            }],
            xaxis: { categories: categorias, labels: { rotate: -35 } },
            yaxis: { min: 0, forceNiceScale: true },
            plotOptions: { bar: { horizontal: true } },
            dataLabels: { enabled: false }
        });
        grafico.render();
    });
});
