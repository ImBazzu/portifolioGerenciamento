// Inicializa os controles da sidebar desktop e mobile
function initSidebarMenu() {
    const sidebar = document.querySelector('.sidebar');
    const overlay = document.getElementById('sidebarOverlay');
    const desktopToggle = document.getElementById('btnToggleSidebarDesktop');
    const sidebarStorageKey = 'sidebar-collapsed';

    if (sidebar && desktopToggle) {
        const collapsed = localStorage.getItem(sidebarStorageKey) === 'true';
        sidebar.classList.toggle('is-collapsed', collapsed);
        atualizarBotaoDesktop(collapsed);
    }

    function atualizarBotaoDesktop(collapsed) {
        if (!desktopToggle || !sidebar) return;
        const icon = desktopToggle.querySelector('i');
        desktopToggle.setAttribute('aria-expanded', String(!collapsed));
        desktopToggle.setAttribute('aria-label', collapsed ? 'Expandir menu' : 'Recolher menu');
        desktopToggle.title = collapsed ? 'Expandir menu' : 'Recolher menu';
        if (icon) {
            icon.classList.toggle('bi-chevron-double-left', !collapsed);
            icon.classList.toggle('bi-chevron-double-right', collapsed);
        }
    }

    function fecharMenu() {
        if (sidebar) sidebar.classList.remove('show');
        if (overlay) overlay.classList.remove('show');
    }

    function atualizarPaginaAtiva(caminho) {
        const atual = new URL(caminho, window.location.href).pathname.replace(/\/$/, '') || '/';
        sidebar?.querySelectorAll('a.nav-link[href]').forEach(link => {
            const destino = new URL(link.href, window.location.href).pathname.replace(/\/$/, '') || '/';
            const ativo = destino === atual || (destino === '/' && atual.startsWith('/agendamentos'));
            link.classList.toggle('active', ativo);
            if (ativo) {
                link.setAttribute('aria-current', 'page');
                link.closest('details')?.setAttribute('open', '');
            } else {
                link.removeAttribute('aria-current');
            }
        });
        fecharMenu();
    }

    document.addEventListener('htmx:afterSwap', event => {
        if (event.detail.target?.id === 'conteudo-principal') {
            atualizarPaginaAtiva(event.detail.pathInfo?.responsePath || window.location.href);
        }
    });
    document.addEventListener('htmx:historyRestore', () => atualizarPaginaAtiva(window.location.href));

    function abrirMenu() {
        if (sidebar) sidebar.classList.add('show');
        if (overlay) overlay.classList.add('show');
    }

    // Event listener global com delegação
    document.addEventListener('click', (e) => {
        // Abrir menu ao clicar no botão hambúrguer
        if (e.target instanceof Element && e.target.closest('#btnToggleSidebar')) {
            abrirMenu();
        }
        // Fechar menu ao clicar no overlay ou no botão "X"
        if (e.target instanceof Element &&
            (e.target.closest('#sidebarOverlay') || e.target.closest('#btnFecharSidebar'))) {
            fecharMenu();
        }
        if (e.target instanceof Element && e.target.closest('#btnToggleSidebarDesktop') && sidebar) {
            const collapsed = sidebar.classList.toggle('is-collapsed');
            localStorage.setItem(sidebarStorageKey, String(collapsed));
            atualizarBotaoDesktop(collapsed);
        }
    });
}

// Inicializa quando o DOM estiver pronto
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSidebarMenu);
} else {
    initSidebarMenu();
}

function formatarDocumentoPessoa(input, cursor = input.selectionStart) {
    const digitosAntesCursor = input.value.slice(0, cursor).replace(/\D/g, '').length;
    const digitos = input.value.replace(/\D/g, '').slice(0, 11);
    if (input.dataset.mascaraPessoa === 'cpf') {
        input.value = digitos.slice(0, 3)
            + (digitos.length > 3 ? '.' + digitos.slice(3, 6) : '')
            + (digitos.length > 6 ? '.' + digitos.slice(6, 9) : '')
            + (digitos.length > 9 ? '-' + digitos.slice(9) : '');
    } else {
        input.value = digitos ? '(' + digitos.slice(0, 2)
            + (digitos.length > 2 ? ') ' + digitos.slice(2, 3) : '')
            + (digitos.length > 3 ? ' ' + digitos.slice(3, 7) : '')
            + (digitos.length > 7 ? '-' + digitos.slice(7) : '') : '';
    }

    let posicao = 0;
    let contagem = 0;
    while (posicao < input.value.length && contagem < digitosAntesCursor) {
        if (/\d/.test(input.value[posicao])) contagem++;
        posicao++;
    }
    input.setSelectionRange(posicao, posicao);
}

document.addEventListener('input', function (event) {
    const input = event.target;
    if (input instanceof HTMLInputElement && input.matches('[data-mascara-pessoa]')) {
        formatarDocumentoPessoa(input);
    }
});

document.addEventListener('beforeinput', function (event) {
    const input = event.target;
    if (!(input instanceof HTMLInputElement) || !input.matches('[data-mascara-pessoa]')
            || input.selectionStart !== input.selectionEnd) return;

    const cursor = input.selectionStart;
    const retroceder = event.inputType === 'deleteContentBackward';
    const avancar = event.inputType === 'deleteContentForward';
    const vizinho = retroceder ? cursor - 1 : cursor;
    if ((!retroceder && !avancar) || vizinho < 0 || vizinho >= input.value.length
            || /\d/.test(input.value[vizinho])) return;

    let indice = vizinho;
    while (indice >= 0 && indice < input.value.length && !/\d/.test(input.value[indice])) {
        indice += retroceder ? -1 : 1;
    }
    if (indice < 0 || indice >= input.value.length) return;
    event.preventDefault();
    input.value = input.value.slice(0, indice) + input.value.slice(indice + 1);
    formatarDocumentoPessoa(input, retroceder ? indice : cursor);
});

// Fechamento automático de modais em requisições HTMX
document.body.addEventListener('htmx:afterSwap', function (evt) {
    if (!evt.detail.target) return;
    if (evt.detail.target.id === 'especificacaoResultados') {
        const grupo = evt.detail.target.closest('.js-especificacao-grupo');
        const busca = grupo?.querySelector('.js-especificacao-busca');
        const mensagem = grupo?.querySelector('#especificacaoBuscaMensagem');
        const termoCurto = (busca?.value ?? '').trim().length < 2;
        if (mensagem) {
            mensagem.textContent = termoCurto
                ? 'Digite ao menos duas letras para pesquisar.'
                : evt.detail.target.children.length === 0
                    ? 'Nenhuma especificação encontrada.'
                    : 'Selecione uma especificação da lista.';
        }
    }

    if (evt.detail.target.id === 'modal') {
        evt.detail.target.querySelectorAll('[data-mascara-pessoa]').forEach(input => {
            formatarDocumentoPessoa(input, input.value.length);
        });
        document.querySelectorAll('[data-lista-regras]').forEach(container => {
            atualizarTitulosRegras(container, container.dataset.listaRegras);
        });
    }

    const tabelasQueFechamModal = ['tabela-motoristas', 'tabela-cidades-container'];
    if (tabelasQueFechamModal.includes(evt.detail.target.id)) {
        const modalEl = document.getElementById('modalBasico');
        if (modalEl) {
            const modal = bootstrap.Modal.getInstance(modalEl);
            if (modal) {
                modal.hide();
                document.querySelectorAll('.modal-backdrop').forEach(el => el.remove());
                document.body.classList.remove('modal-open');
                document.body.style.overflow = '';
                document.body.style.paddingRight = '';
            }
        }
    }
});

document.addEventListener('click', function (event) {
    if (!(event.target instanceof Element)) return;

    const addButton = event.target.closest('[data-adicionar-regra]');
    if (addButton) {
        const tipo = addButton.dataset.adicionarRegra;
        const template = document.getElementById(`regra-${tipo}-template`);
        const container = document.querySelector(`[data-lista-regras="${tipo}"]`);
        if (!template || !container) return;

        const emptyState = container.querySelector('[data-vazio]');
        if (emptyState) emptyState.remove();
        container.append(template.content.cloneNode(true));
        atualizarTitulosRegras(container, tipo);
        return;
    }

    const removeButton = event.target.closest('[data-remover-regra]');
    if (!removeButton) return;

    const card = removeButton.closest('[data-regra]');
    const tipo = card?.dataset.regra;
    const container = card?.parentElement;
    if (!card || !tipo || !container) return;
    card.remove();
    atualizarTitulosRegras(container, tipo);

    if (!container.querySelector('[data-regra]')) {
        const emptyState = document.createElement('div');
        emptyState.className = 'lista-rule-empty';
        emptyState.dataset.vazio = tipo;
        const icon = document.createElement('i');
        icon.className = 'bi bi-inbox';
        const message = document.createElement('span');
        message.textContent = `Nenhuma regra de ${tipo} adicionada.`;
        emptyState.append(icon, message);
        container.append(emptyState);
    }
});

document.addEventListener('change', function (event) {
    const input = event.target;
    if (input instanceof HTMLInputElement && input.matches('[data-busca-residencia]')) {
        const formulario = input.closest('form');
        const endereco = formulario?.querySelector('[data-endereco-residencia]');
        const enderecoPreservado = formulario?.querySelector('[data-endereco-preservado]');
        if (!(endereco instanceof HTMLInputElement) || !(enderecoPreservado instanceof HTMLInputElement)) return;

        if (!input.checked) enderecoPreservado.value = endereco.value;
        endereco.disabled = !input.checked;
        enderecoPreservado.disabled = input.checked;
        return;
    }

    if (input instanceof HTMLInputElement && input.matches('[data-filtrar-residencia]')) {
        const filtrar = input.checked;
        const itens = Array.from(document.querySelectorAll('[data-residencia-item]'));
        itens.forEach(item => {
            const ocultar = filtrar && item.dataset.residencia !== 'true';
            item.hidden = ocultar;
        });
        const visiveis = itens.filter(item => !item.hidden).length;
        const status = input.closest('section')?.querySelector('[data-residencia-status]')
            || document.querySelector('[data-residencia-status]');
        if (status) {
            status.textContent = filtrar
                ? `${visiveis} passageiro(s) para buscar na residência.`
                : 'Filtro de residência desativado.';
        }
        return;
    }

    if (input instanceof HTMLInputElement && input.id === 'informarHorarioSaidaCheckbox') {
        const hidden = document.getElementById('informarHorarioSaida');
        const label = document.getElementById('horarioAgendamentoLabel');
        if (hidden) hidden.value = String(input.checked);
        if (label) label.textContent = input.checked
            ? 'Horário de saída do veículo'
            : 'Chegada desejada';
        return;
    }

    if (input instanceof HTMLSelectElement && input.id === 'listaAgendamento') {
        atualizarOpcaoHorarioSaida();
        return;
    }

    if (!(input instanceof HTMLInputElement) || !input.matches('[data-campo]')) return;

    if (input.checked && input.matches('[data-selecao-unica]')) {
        const grupo = input.closest('[data-grupo-obrigatorio]');
        grupo?.querySelectorAll('[data-selecao-unica]').forEach(opcao => {
            if (opcao !== input) opcao.checked = false;
        });
    }

    const grupo = input.closest('[data-grupo-obrigatorio]');
    if (grupo) validarGrupoRegra(grupo);
});

function atualizarOpcaoHorarioSaida() {
    const lista = document.getElementById('listaAgendamento');
    const opcao = lista?.selectedOptions[0];
    const container = document.getElementById('opcaoHorarioSaidaEmergencia');
    const checkbox = document.getElementById('informarHorarioSaidaCheckbox');
    const hidden = document.getElementById('informarHorarioSaida');
    const label = document.getElementById('horarioAgendamentoLabel');
    if (!lista || !opcao || !container || !checkbox || !hidden || !label) return;

    const nomeLista = (opcao.dataset.listName || opcao.textContent || '')
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase();
    const permiteSaida = container.dataset.origemEspecial === 'true'
        || nomeLista.includes('emergencia') || nomeLista.includes('alta');
    container.hidden = !permiteSaida;
    if (!permiteSaida) checkbox.checked = false;
    hidden.value = String(permiteSaida && checkbox.checked);
    label.textContent = checkbox.checked
        ? 'Horário de saída do veículo'
        : 'Chegada desejada';
}

document.addEventListener('show.bs.modal', function (event) {
    const horario = event.target.querySelector('[data-horario-abertura]');
    if (!horario || horario.value) return;
    const agora = new Date();
    horario.value = `${String(agora.getHours()).padStart(2, '0')}:${String(agora.getMinutes()).padStart(2, '0')}`;
});

document.addEventListener('shown.bs.modal', function (event) {
    const modal = event.target;
    if (!(modal instanceof HTMLElement)) return;

    const primeiroCampo = Array.from(modal.querySelectorAll(
        'input:not([type="hidden"]):not(:disabled), select:not(:disabled), textarea:not(:disabled)'
    )).find(campo => campo.getClientRects().length > 0);
    primeiroCampo?.focus();
});

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => {
        atualizarOpcaoHorarioSaida();
    });
} else {
    atualizarOpcaoHorarioSaida();
}

document.addEventListener('input', function (event) {
    const campoBusca = event.target;
    if (!(campoBusca instanceof HTMLInputElement) || !campoBusca.matches('[data-busca-cidades]')) return;

    const grupo = campoBusca.closest('.lista-checkbox-group');
    const opcoes = grupo?.querySelector('[data-opcoes-cidades]');
    if (!grupo || !opcoes) return;

    const termo = normalizarTexto(campoBusca.value.trim());
    let opcoesVisiveis = 0;

    opcoes.querySelectorAll('.lista-checkbox-option').forEach(opcao => {
        const corresponde = normalizarTexto(opcao.textContent).includes(termo);
        opcao.hidden = !corresponde;
        if (corresponde) opcoesVisiveis++;
    });

    const semResultado = grupo.querySelector('[data-cidades-sem-resultado]');
    if (semResultado) semResultado.hidden = opcoesVisiveis > 0;
});

document.addEventListener('input', function (event) {
    const busca = event.target;
    if (!(busca instanceof HTMLInputElement) || !busca.matches('.js-especificacao-busca')) return;

    const grupo = busca.closest('.js-especificacao-grupo');
    const idEspecificacao = grupo?.querySelector('#especificacaoId');
    if (idEspecificacao) idEspecificacao.value = '';
    busca.setCustomValidity('');

    const mensagem = grupo?.querySelector('#especificacaoBuscaMensagem');
    if (mensagem) mensagem.textContent = 'Digite e selecione uma especificação da lista.';
});

document.addEventListener('submit', function (event) {
    const formulario = event.target;
    if (!(formulario instanceof HTMLFormElement)) return;

    const busca = formulario.querySelector('.js-especificacao-busca');
    const idEspecificacao = formulario.querySelector('#especificacaoId');
    if (!busca || !idEspecificacao || idEspecificacao.value) return;

    busca.setCustomValidity('Selecione uma especificação da lista.');
    busca.reportValidity();
    event.preventDefault();
}, true);

document.addEventListener('click', function (event) {
    const alvo = event.target;
    if (!(alvo instanceof Element)) return;

    const abrirCatalogo = alvo.closest('[data-abrir-catalogo-especificacoes]');
    if (abrirCatalogo) {
        const catalogo = abrirCatalogo.closest('form')?.querySelector('#catalogoEspecificacao');
        if (catalogo && !catalogo.open) {
            catalogo.showModal();
            catalogo.querySelector('#catalogoEspecificacaoFiltro')?.focus();
        }
        return;
    }

    const fecharCatalogo = alvo.closest('[data-fechar-catalogo-especificacoes]');
    if (fecharCatalogo) {
        fecharCatalogo.closest('dialog')?.close();
        return;
    }

    const opcao = alvo.closest('#especificacaoResultados button, [data-selecionar-especificacao]');
    if (opcao) {
        const grupo = opcao.closest('.js-especificacao-grupo')
            || opcao.closest('form')?.querySelector('.js-especificacao-grupo');
        const busca = grupo?.querySelector('.js-especificacao-busca');
        const idEspecificacao = grupo?.querySelector('#especificacaoId');
        if (!busca || !idEspecificacao) return;

        busca.value = opcao.dataset.label || opcao.textContent.trim();
        busca.setCustomValidity('');
        idEspecificacao.value = opcao.dataset.id || '';
        grupo.querySelector('#especificacaoResultados')?.replaceChildren();

        const mensagem = grupo.querySelector('#especificacaoBuscaMensagem');
        if (mensagem) mensagem.textContent = 'Especificação selecionada.';
        opcao.closest('dialog')?.close();
        busca.focus();
        return;
    }

    if (!alvo.closest('#especificacaoBusca, #especificacaoResultados')) {
        document.querySelectorAll('#especificacaoResultados').forEach(resultados => resultados.replaceChildren());
    }
});

document.addEventListener('keydown', function (event) {
    if (event.key === 'Enter' && event.target instanceof HTMLInputElement
            && event.target.id === 'catalogoEspecificacaoFiltro') {
        event.preventDefault();
        htmx.trigger(event.target, 'search');
    }
});

for (const evento of ['htmx:responseError', 'htmx:sendError']) {
    document.body.addEventListener(evento, function (event) {
        const target = event.detail.target;
        if (target?.id === 'conteudo-principal') {
            window.alert('Não foi possível carregar o conteúdo. Verifique a conexão e tente novamente.');
        }
        if (target?.id === 'catalogoEspecificacaoResultados') {
            target.textContent = 'Não foi possível carregar as especificações. Tente novamente.';
        }
    });
}

document.addEventListener('submit', function (event) {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || !form.matches('[data-lista-form]')) return;

    const gruposInvalidos = Array.from(form.querySelectorAll('[data-grupo-obrigatorio]'))
        .filter(grupo => !validarGrupoRegra(grupo));
    if (gruposInvalidos.length > 0) {
        event.preventDefault();
        event.stopImmediatePropagation();
        gruposInvalidos[0].querySelector('input[type="checkbox"]')?.focus();
        return;
    }

    const regrasCadastro = Array.from(form.querySelectorAll('[data-regra="cadastro"]')).map(card => {
        const inicio = card.querySelector('[data-campo="inicioHorario"]');
        const final = card.querySelector('[data-campo="finalHorario"]');
        let mensagemHorario = '';
        if (Boolean(inicio.value) !== Boolean(final.value)) {
            mensagemHorario = 'Preencha o horário inicial e final ou deixe ambos vazios.';
        } else if (inicio.value && inicio.value === final.value) {
            mensagemHorario = 'Os horários inicial e final devem ser diferentes.';
        }
        inicio.setCustomValidity(mensagemHorario);
        if (mensagemHorario) {
            event.preventDefault();
            event.stopImmediatePropagation();
            inicio.reportValidity();
            return null;
        }

        const intervaloRepetacao = card.querySelector('[data-campo="intervaloRepetacao"]');
        const intervaloValue = intervaloRepetacao.value ? parseInt(intervaloRepetacao.value) : 1;
        
        if (intervaloValue < 1 || intervaloValue > 52) {
            intervaloRepetacao.setCustomValidity('O intervalo deve estar entre 1 e 52 semanas.');
            event.preventDefault();
            event.stopImmediatePropagation();
            intervaloRepetacao.reportValidity();
            return null;
        }
        intervaloRepetacao.setCustomValidity('');

        return {
            idsVeiculos: valoresSelecionados(card, 'idsVeiculos'),
            idsCidades: valoresSelecionados(card, 'idsCidades'),
            prioridades: valoresSelecionados(card, 'prioridades'),
            inicioHorario: inicio.value || null,
            finalHorario: final.value || null,
            obrigacaoAnexo: card.querySelector('[data-campo="obrigacaoAnexo"]').checked,
            descricao: card.querySelector('[data-campo="descricao"]').value.trim() || null,
            diasSemana: valoresSelecionados(card, 'diasSemana'),
            intervaloRepetacao: intervaloValue
        };
    });

    if (regrasCadastro.includes(null)) {
        return;
    }

    const regrasSeparacao = Array.from(form.querySelectorAll('[data-regra="separacao"]')).map(card => {
        const [horas, minutos] = card.querySelector('[data-campo="tempoTolerancia"]').value
            .split(':')
            .map(Number);
        return {
            idTipoVeiculo: valoresSelecionados(card, 'idTipoVeiculo')[0],
            tempoToleranciaSegundos: horas * 3600 + minutos * 60,
            tempoToleranciaNanos: 0
        };
    });

    form.querySelector('[data-regras-json]').value = JSON.stringify({ regrasCadastro, regrasSeparacao });
}, true);

function valoresSelecionados(card, campo) {
    return Array.from(
        card.querySelectorAll(`[data-campo="${campo}"]:checked`),
        input => input.value
    );
}

function validarGrupoRegra(grupo) {
    const valido = grupo.querySelectorAll('input[type="checkbox"]:checked').length > 0;
    grupo.classList.toggle('is-invalid', !valido);
    grupo.setAttribute('aria-invalid', String(!valido));

    const mensagem = grupo.querySelector('[data-erro-selecao]');
    if (mensagem) mensagem.hidden = valido;

    return valido;
}

function normalizarTexto(texto) {
    return texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase('pt-BR');
}

function atualizarTitulosRegras(container, tipo) {
    const nome = tipo === 'cadastro' ? 'cadastro' : 'separação';
    container.querySelectorAll('[data-regra]').forEach((card, index) => {
        card.querySelector('[data-titulo-regra]').textContent = `Regra de ${nome} ${index + 1}`;
    });
}

const formulariosEmEnvio = new WeakSet();
const requisicoesComBotoes = new WeakMap();
const botoesEmRequisicao = new WeakMap();
let agendamentoEmEnvio = false;
let agendamentoConcluido = false;
let botoesAgendamentoConcluido = [];
const modaisEmExibicao = new Set();

document.addEventListener('show.bs.modal', event => {
    const modal = event.target;
    const removerModal = () => modaisEmExibicao.delete(modal);
    modaisEmExibicao.add(modal);
    modal.addEventListener('hidden.bs.modal', removerModal, { once: true });
    queueMicrotask(() => {
        if (event.defaultPrevented) {
            removerModal();
            modal.removeEventListener('hidden.bs.modal', removerModal);
        }
    });
});

function limparEstadoTransitorioHistorico(item) {
    if (!item.content.includes('data-bloqueio-requisicao') && !item.content.includes('modal')) return;
    const fragmento = document.createElement('template');
    fragmento.innerHTML = item.content;
    fragmento.content.querySelectorAll('[data-bloqueio-requisicao]').forEach(botao => {
        botao.disabled = botao.dataset.bloqueioRequisicao === 'true';
        delete botao.dataset.bloqueioRequisicao;
    });
    fragmento.content.querySelectorAll('.modal.show').forEach(modal => {
        modal.classList.remove('show');
        modal.style.display = 'none';
        modal.style.paddingLeft = '';
        modal.style.paddingRight = '';
        modal.setAttribute('aria-hidden', 'true');
        modal.removeAttribute('aria-modal');
        modal.removeAttribute('role');
        delete modal.dataset.modalRetorno;
    });
    item.content = fragmento.innerHTML;
}

document.body.addEventListener('htmx:historyItemCreated', event => {
    limparEstadoTransitorioHistorico(event.detail.item);
});

function fecharModaisParaHistorico() {
    const modais = new Set([...modaisEmExibicao, ...document.querySelectorAll('.modal.show')]);
    modais.forEach(modal => {
        const instancia = window.bootstrap?.Modal.getInstance(modal);
        if (!instancia) return;
        modaisEmExibicao.delete(modal);
        const pertenciaAoConteudo = Boolean(modal.closest('#conteudo-principal, #modal'));
        const fecharAposAbertura = () => {
            delete modal.dataset.modalRetorno;
            instancia.hide();
        };
        modal.addEventListener('shown.bs.modal', fecharAposAbertura, { once: true });
        modal.addEventListener('hidden.bs.modal', () => {
            modal.removeEventListener('shown.bs.modal', fecharAposAbertura);
            if (pertenciaAoConteudo && !modal.closest('#conteudo-principal, #modal')) modal.remove();
        }, { once: true });
        delete modal.dataset.modalRetorno;
        modal.classList.remove('fade');
        instancia.hide();
    });
    document.getElementById('modal')?.replaceChildren();
}

document.body.addEventListener('htmx:historyCacheHit', event => {
    limparEstadoTransitorioHistorico(event.detail.item);
    fecharModaisParaHistorico();
});
document.body.addEventListener('htmx:historyCacheMissLoad', fecharModaisParaHistorico);

function mostrarCarregamentoPagina() {
    document.body.classList.add('page-loading');
}

window.addEventListener('beforeunload', mostrarCarregamentoPagina);
window.addEventListener('pageshow', () => {
    document.body.classList.remove('page-loading');
    document.querySelectorAll('form').forEach(form => formulariosEmEnvio.delete(form));
    agendamentoEmEnvio = false;
    agendamentoConcluido = false;
    botoesAgendamentoConcluido = [];
});

document.addEventListener('submit', event => {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || event.defaultPrevented) return;
    const destino = event.submitter?.getAttribute('formtarget') ?? form.target;
    if (destino && destino.toLowerCase() !== '_self') return;

    const confirmacao = form.querySelector('.js-confirmar-agendamento');
    if (formulariosEmEnvio.has(form) || (confirmacao && agendamentoEmEnvio)) {
        event.preventDefault();
        return;
    }

    formulariosEmEnvio.add(form);
    if (confirmacao) agendamentoEmEnvio = true;
    setTimeout(() => {
        if (event.defaultPrevented) {
            formulariosEmEnvio.delete(form);
            if (confirmacao) agendamentoEmEnvio = false;
        } else {
            mostrarCarregamentoPagina();
        }
    }, 0);
});

document.body.addEventListener('htmx:beforeRequest', event => {
    const elemento = event.detail.elt;
    const form = elemento instanceof HTMLFormElement ? elemento : null;
    const confirmacao = form?.querySelector('.js-confirmar-agendamento');
    if (confirmacao && agendamentoEmEnvio) {
        event.preventDefault();
        return;
    }

    const botoes = confirmacao
        ? Array.from(document.querySelectorAll('#resultadoVerificacao .js-confirmar-agendamento'))
        : form
            ? Array.from(form.querySelectorAll('button[type="submit"], input[type="submit"]'))
            : elemento instanceof HTMLButtonElement ? [elemento] : [];
    if (confirmacao) agendamentoEmEnvio = true;
    botoes.forEach(botao => {
        const estado = botoesEmRequisicao.get(botao) || { quantidade: 0, disabled: botao.disabled };
        botao.dataset.bloqueioRequisicao = String(estado.disabled);
        estado.quantidade++;
        botoesEmRequisicao.set(botao, estado);
        botao.disabled = true;
    });
    requisicoesComBotoes.set(event.detail.xhr, { botoes, confirmacao: Boolean(confirmacao) });
});

document.body.addEventListener('htmx:afterRequest', event => {
    const requisicao = requisicoesComBotoes.get(event.detail.xhr);
    if (!requisicao) return;
    requisicoesComBotoes.delete(event.detail.xhr);
    requisicao.botoes.forEach(botao => {
        const estado = botoesEmRequisicao.get(botao);
        if (--estado.quantidade === 0) {
            if (requisicao.confirmacao && event.detail.successful) {
                botoesAgendamentoConcluido.push({ botao, disabled: estado.disabled });
            } else {
                botao.disabled = estado.disabled;
                delete botao.dataset.bloqueioRequisicao;
            }
            botoesEmRequisicao.delete(botao);
        }
    });
    if (requisicao.confirmacao) {
        agendamentoConcluido = event.detail.successful;
        const modal = document.getElementById('agendamentoModal');
        if (!agendamentoConcluido || !modal || modal.getAttribute('aria-hidden') === 'true') {
            liberarAgendamento();
        }
    }
});

function liberarAgendamento() {
    agendamentoEmEnvio = false;
    agendamentoConcluido = false;
    botoesAgendamentoConcluido.forEach(({ botao, disabled }) => {
        botao.disabled = disabled;
        delete botao.dataset.bloqueioRequisicao;
    });
    botoesAgendamentoConcluido = [];
}

document.addEventListener('hidden.bs.modal', event => {
    if (event.target.id === 'agendamentoModal' && agendamentoConcluido) liberarAgendamento();
});