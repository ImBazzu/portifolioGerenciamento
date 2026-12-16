package br.com.imbazzu.frontSpring.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.frontSpring.especificacao.application.EspecificacaoApplication;
import br.com.imbazzu.frontSpring.especificacao.core.porta.out.EspecificacaoApiPorta;
import br.com.imbazzu.frontSpring.lista.application.ListaApplication;
import br.com.imbazzu.frontSpring.lista.core.porta.out.ListaApiPorta;
import br.com.imbazzu.frontSpring.localidade.application.LocalidadeApplication;
import br.com.imbazzu.frontSpring.localidade.core.porta.out.LocalidadeApiPorta;
import br.com.imbazzu.frontSpring.pessoa.application.PessoaApplication;
import br.com.imbazzu.frontSpring.pessoa.core.porta.out.PessoaApiPorta;

class TamanhoPaginacaoTest {

    @Test
    void pessoasUsamVinteItensInclusiveComFiltros() {
        var api = mock(PessoaApiPorta.class);
        var application = new PessoaApplication(api);
        var especificacao = UUID.randomUUID();
        application.listar("Ana", false, 1);
        application.listar("Ana", true, 1);
        application.listarPorEspecificacao("Ana", especificacao, false, 1);
        application.listarComFiltros("Ana", especificacao, false, true, 1);
        verify(api).listar("Ana", false, 1, 20);
        verify(api).listar("Ana", true, 1, 20);
        verify(api).listarPorEspecificacao("Ana", especificacao, false, 1, 20);
        verify(api).listarComFiltros("Ana", especificacao, false, true, 1, 20);
    }

    @Test
    void especificacoesUsamVinteItensParaAtivasEArquivadas() {
        var api = mock(EspecificacaoApiPorta.class);
        var application = new EspecificacaoApplication(api);
        application.listar("Saúde", false, 1);
        application.listar("Saúde", true, 1);
        verify(api).listar("Saúde", false, 1, 20);
        verify(api).listar("Saúde", true, 1, 20);
    }

    @Test
    void cidadesEDestinosUsamVinteItensParaAtivosEArquivados() {
        var api = mock(LocalidadeApiPorta.class);
        var application = new LocalidadeApplication(api);
        var cidade = UUID.randomUUID();
        application.listarCidades("Busca", 1);
        application.listarCidadesArquivadas("Busca", 1);
        application.listarDestinos(cidade, "Busca", 1);
        application.listarDestinosArquivados(cidade, "Busca", 1);
        verify(api).listarCidades("Busca", 1, 20);
        verify(api).listarCidadesArquivadas("Busca", 1, 20);
        verify(api).listarDestinos(cidade, "Busca", 1, 20);
        verify(api).listarDestinosArquivados(cidade, "Busca", 1, 20);
    }

    @Test
    void listasUsamVinteItensParaAtivasEArquivadas() {
        var api = mock(ListaApiPorta.class);
        var application = new ListaApplication(api);
        application.listarAtivas("Centro", 1);
        application.listarArquivadas("Centro", 1);
        verify(api).listarAtivas("Centro", 1, 20);
        verify(api).listarArquivadas("Centro", 1, 20);
    }
}
