class RelatorioAnalise {
    constructor(elemento) {
        this.elemento = elemento;
        this.secao = elemento.dataset.secao;
        this.url = elemento.dataset.apiPeriodo;
        this.formulario = document.getElementById('filtroAnalise');
        this.inicio = document.getElementById('analiseInicio');
        this.fim = document.getElementById('analiseFim');
        this.status = document.getElementById('statusAnalise');
        this.erro = document.getElementById('erroAnalise');
        this.botao = document.getElementById('aplicarAnalise');
        this.controller = null;
        this.graficos = {};

        const hoje = new Date();
        const primeiroDia = new Date(hoje.getFullYear(), hoje.getMonth(), 1);
        this.inicio.value = this.dataLocal(primeiroDia);
        this.fim.value = this.dataLocal(hoje);
        this.formulario.addEventListener('submit', event => {
            event.preventDefault();
            this.carregar();
        });
        this.carregar();
    }

    dataLocal(data) {
        const ajustar = valor => String(valor).padStart(2, '0');
        return `${data.getFullYear()}-${ajustar(data.getMonth() + 1)}-${ajustar(data.getDate())}`;
    }

    async carregar() {
        if (!this.inicio.value || !this.fim.value || this.inicio.value > this.fim.value) {
            this.erro.textContent = 'Informe um período válido. A data inicial não pode ser posterior à data final.';
            this.erro.hidden = false;
            return;
        }

        if (this.controller) this.controller.abort();
        const controller = new AbortController();
        this.controller = controller;
        this.erro.hidden = true;
        this.status.textContent = 'Carregando agendamentos...';
        this.botao.disabled = true;
        const params = new URLSearchParams({ dataInicio: this.inicio.value, dataFim: this.fim.value });

        try {
            const response = await fetch(`${this.url}?${params}`, {
                headers: { Accept: 'application/json' },
                signal: controller.signal
            });
            if (!response.ok) {
                const corpo = await response.text();
                let detalhe = corpo;
                try {
                    const respostaErro = JSON.parse(corpo);
                    detalhe = respostaErro.mensagem || respostaErro.message || corpo;
                } catch (erroDeFormato) {
                    if (!(erroDeFormato instanceof SyntaxError)) throw erroDeFormato;
                }
                throw new Error(`HTTP ${response.status}${detalhe ? `: ${detalhe}` : ''}`);
            }
            if (!response.headers.get('content-type')?.includes('application/json')) {
                throw new Error('A API não retornou JSON.');
            }
            const agendamentos = await response.json();
            if (!Array.isArray(agendamentos)) throw new Error('Formato de resposta inválido');
            if (controller.signal.aborted) return;
            this.renderizar(agendamentos);
            this.status.textContent = `${new Intl.NumberFormat('pt-BR').format(agendamentos.length)} marcação(ões) no período.`;
        } catch (error) {
            if (error.name === 'AbortError') return;
            console.error('Erro ao carregar análise de relatórios:', error);
            this.erro.textContent = `Não foi possível carregar os dados deste relatório. ${error.message}`;
            this.erro.hidden = false;
            this.status.textContent = '';
        } finally {
            if (this.controller === controller) this.botao.disabled = false;
        }
    }

    renderizar(agendamentos) {
        if (this.secao === 'listas') this.renderizarListas(agendamentos);
        if (this.secao === 'cidades-destinos') this.renderizarDestinos(agendamentos);
        if (this.secao === 'agendamentos') this.renderizarAgendamentos(agendamentos);
    }

    agrupar(agendamentos, chave) {
        const grupos = new Map();
        agendamentos.forEach(agendamento => {
            const identificador = chave(agendamento);
            const grupo = grupos.get(identificador.key) || { ...identificador, ativos: 0, cancelados: 0 };
            if (agendamento.cancelado) grupo.cancelados++;
            else grupo.ativos++;
            grupos.set(identificador.key, grupo);
        });
        return Array.from(grupos.values());
    }

    renderizarListas(agendamentos) {
        const linhas = this.agrupar(agendamentos, item => ({
            key: item.idLista || item.lista,
            nome: item.lista || 'Lista não informada'
        })).sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'));
        this.grafico('graficoAnaliseListas', 'bar', linhas.map(item => item.nome), [
            { name: 'Não canceladas', data: linhas.map(item => item.ativos) },
            { name: 'Canceladas', data: linhas.map(item => item.cancelados) }
        ], true);
        this.tabela('tabelaAnaliseListas', linhas.map(item => [
            item.nome, item.ativos + item.cancelados, item.ativos, item.cancelados
        ]), 4);
    }

    renderizarDestinos(agendamentos) {
        const linhas = this.agrupar(agendamentos, item => ({
            key: `${item.idCidade || item.cidade}:${item.idDestino || item.destino}`,
            cidade: item.cidade || 'Cidade não informada',
            destino: item.destino || 'Destino não informado'
        })).sort((a, b) => a.cidade.localeCompare(b.cidade, 'pt-BR')
            || a.destino.localeCompare(b.destino, 'pt-BR'));
        const cidades = this.agrupar(agendamentos, item => ({
            key: item.idCidade || item.cidade,
            nome: item.cidade || 'Cidade não informada'
        })).sort((a, b) => b.ativos + b.cancelados - a.ativos - a.cancelados
            || a.nome.localeCompare(b.nome, 'pt-BR'));
        this.grafico('graficoAnaliseCidades', 'bar', cidades.map(item => item.nome), [
            { name: 'Não cancelados', data: cidades.map(item => item.ativos) },
            { name: 'Cancelados', data: cidades.map(item => item.cancelados) }
        ], true);
        this.tabela('tabelaAnaliseDestinos', linhas.map(item => [
            item.cidade, item.destino, item.ativos, item.cancelados
        ]), 4);
    }

    renderizarAgendamentos(agendamentos) {
        const ativos = agendamentos.filter(item => !item.cancelado);
        const dias = new Map();
        const meses = new Map();
        const horarios = new Map();

        ativos.forEach(item => {
            const data = item.data;
            dias.set(data, (dias.get(data) || 0) + 1);
            const mes = data.slice(0, 7);
            meses.set(mes, (meses.get(mes) || 0) + 1);

            const horario = item.horarioSaida ? item.horarioSaida.slice(0, 5) : 'Não informado';
            const cidadeKey = item.idCidade || item.cidade;
            const key = `${horario}:${cidadeKey}`;
            const linha = horarios.get(key) || {
                horario,
                cidade: item.cidade || 'Cidade não informada',
                quantidade: 0
            };
            linha.quantidade++;
            horarios.set(key, linha);
        });

        const linhasDias = [];
        const cursor = new Date(`${this.inicio.value}T12:00:00Z`);
        const fim = new Date(`${this.fim.value}T12:00:00Z`);
        const nomesDias = new Intl.DateTimeFormat('pt-BR', { weekday: 'long', timeZone: 'UTC' });
        while (cursor <= fim) {
            const data = this.dataLocalUtc(cursor);
            linhasDias.push({
                data,
                dia: nomesDias.format(cursor),
                quantidade: dias.get(data) || 0
            });
            cursor.setUTCDate(cursor.getUTCDate() + 1);
        }
        const linhasMeses = Array.from(meses.entries()).sort(([a], [b]) => a.localeCompare(b))
            .map(([mes, quantidade]) => {
                const [ano, numero] = mes.split('-');
                return { mes: `${numero}/${ano}`, quantidade };
            });
        const linhasHorarios = Array.from(horarios.values())
            .sort((a, b) => a.horario.localeCompare(b.horario)
                || b.quantidade - a.quantidade
                || a.cidade.localeCompare(b.cidade, 'pt-BR'))
            .map(item => [item.horario, item.cidade, item.quantidade]);

        this.grafico('graficoAnaliseDias', 'area',
            linhasDias.map(item => `${this.dataExibicao(item.data)} · ${item.dia}`), [
            { name: 'Agendamentos', data: linhasDias.map(item => item.quantidade) }
        ]);
        this.grafico('graficoAnaliseMeses', 'bar', linhasMeses.map(item => item.mes), [
            { name: 'Agendamentos', data: linhasMeses.map(item => item.quantidade) }
        ]);
        this.tabela('tabelaAnaliseMes', linhasMeses.map(item => [item.mes, item.quantidade]), 2);
        this.grafico('graficoAnaliseSaidas', 'bar',
            linhasHorarios.map(item => `${item[0]} · ${item[1]}`),
            [{ name: 'Agendamentos', data: linhasHorarios.map(item => item[2]) }], true);
        this.tabela('tabelaAnaliseHorarios', linhasHorarios, 3);
    }

    dataLocalUtc(data) {
        const ajustar = valor => String(valor).padStart(2, '0');
        return `${data.getUTCFullYear()}-${ajustar(data.getUTCMonth() + 1)}-${ajustar(data.getUTCDate())}`;
    }

    dataExibicao(data) {
        const [ano, mes, dia] = data.split('-');
        return `${dia}/${mes}/${ano}`;
    }

    grafico(id, tipo, categorias, series, horizontal = false) {
        const container = document.getElementById(id);
        if (this.graficos[id]) {
            this.graficos[id].destroy();
            delete this.graficos[id];
        }
        container.replaceChildren();
        if (categorias.length === 0 || series.every(serie => serie.data.every(valor => valor === 0))) {
            container.textContent = 'Sem dados para o período selecionado.';
            return;
        }
        if (typeof ApexCharts === 'undefined') {
            container.textContent = 'Não foi possível carregar a biblioteca de gráficos.';
            return;
        }
        const options = {
            chart: { type: tipo, height: 360, toolbar: { show: true } },
            series,
            xaxis: { categories: categorias, labels: { rotate: -45 } },
            yaxis: { min: 0, forceNiceScale: true },
            plotOptions: { bar: { horizontal, distributed: false } },
            dataLabels: { enabled: false },
            noData: { text: 'Sem dados para o período selecionado.' },
            legend: { position: 'top' },
            tooltip: { shared: false }
        };
        this.graficos[id] = new ApexCharts(container, options);
        this.graficos[id].render();
    }

    tabela(id, linhas, colunas) {
        const corpo = document.getElementById(id);
        PaginacaoTabelas.limpar(corpo);
        corpo.replaceChildren();
        if (linhas.length === 0) {
            const celula = corpo.insertRow().insertCell();
            celula.colSpan = colunas;
            celula.textContent = 'Sem dados para o período selecionado.';
            return;
        }
        linhas.forEach(valores => {
            const linha = corpo.insertRow();
            valores.forEach(valor => {
                linha.insertCell().textContent = valor;
            });
        });
        PaginacaoTabelas.paginar(corpo, Array.from(corpo.rows), 'Páginas da tabela');
    }
}

document.addEventListener('DOMContentLoaded', () => {
    const pagina = document.querySelector('.relatorio-analise');
    if (pagina) new RelatorioAnalise(pagina);
});
