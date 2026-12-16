const PaginacaoTabelas = (() => {
    const navegacoes = new WeakMap();
    const tamanhoPagina = 10;

    function limpar(corpo) {
        navegacoes.get(corpo)?.remove();
        navegacoes.delete(corpo);
        const tabela = corpo.closest('table');
        const ancora = tabela.parentElement.classList.contains('table-responsive') ? tabela.parentElement : tabela;
        if (ancora.nextElementSibling?.hasAttribute('data-paginacao-gerada')) {
            ancora.nextElementSibling.remove();
        }
    }

    function paginar(corpo, linhas, rotulo) {
        limpar(corpo);
        const total = Math.ceil(linhas.length / tamanhoPagina);
        linhas.forEach(linha => { linha.hidden = false; });
        if (total <= 1) return;

        const nav = document.createElement('nav');
        nav.setAttribute('aria-label', rotulo);
        nav.setAttribute('data-paginacao-gerada', '');
        nav.className = 'd-flex flex-wrap justify-content-between align-items-center gap-2 py-2 w-100';
        const tabela = corpo.closest('table');
        const ancora = tabela.parentElement.classList.contains('table-responsive') ? tabela.parentElement : tabela;
        ancora.insertAdjacentElement('afterend', nav);
        navegacoes.set(corpo, nav);

        function exibir(atual) {
            linhas.forEach((linha, indice) => {
                linha.hidden = indice < atual * tamanhoPagina || indice >= (atual + 1) * tamanhoPagina;
            });
            nav.replaceChildren();
            const texto = document.createElement('span');
            texto.className = 'text-muted small';
            texto.textContent = `Página ${atual + 1} de ${total}`;
            const grupo = document.createElement('div');
            grupo.className = 'btn-group btn-group-sm flex-wrap';
            grupo.setAttribute('role', 'group');
            nav.append(texto, grupo);

            function botao(textoBotao, pagina, desabilitado = false) {
                const elemento = document.createElement('button');
                elemento.type = 'button';
                elemento.className = 'btn btn-outline-secondary';
                elemento.textContent = textoBotao;
                elemento.disabled = desabilitado;
                if (pagina === atual && !desabilitado) {
                    elemento.classList.add('active');
                    elemento.setAttribute('aria-current', 'page');
                }
                elemento.addEventListener('click', () => exibir(pagina));
                grupo.append(elemento);
            }

            function reticencias() {
                const elemento = document.createElement('span');
                elemento.className = 'btn btn-outline-secondary disabled';
                elemento.setAttribute('aria-hidden', 'true');
                elemento.textContent = '…';
                grupo.append(elemento);
            }

            botao('Anterior', atual - 1, atual === 0);
            const primeiro = Math.max(0, atual - 2);
            const ultimo = Math.min(total - 1, atual + 2);
            if (primeiro > 0) botao('1', 0);
            if (primeiro > 1) reticencias();
            for (let i = primeiro; i <= ultimo; i++) botao(String(i + 1), i);
            if (ultimo < total - 2) reticencias();
            if (ultimo < total - 1) botao(String(total), total - 1);
            botao('Próxima', atual + 1, atual === total - 1);
        }

        exibir(0);
    }

    const inicializados = new WeakSet();
    function iniciar(raiz) {
        raiz.querySelectorAll('tbody[data-paginacao]').forEach(corpo => {
            if (inicializados.has(corpo)) return;
            inicializados.add(corpo);
            paginar(corpo, Array.from(corpo.rows), corpo.dataset.paginacao);
        });
    }

    if (window.htmx) {
        window.htmx.onLoad(iniciar);
    } else if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => iniciar(document.body));
    } else {
        iniciar(document.body);
    }

    return { limpar, paginar };
})();
