package br.com.imbazzu.frontSpring.pessoa.adpter.in.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.util.UUID;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.especificacao.core.porta.in.EspecificacaoApplicationPorta;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;
import br.com.imbazzu.frontSpring.pessoa.core.porta.in.PessoaApplicationPorta;

class PessoaControllerTest {

    @Test
    void carregaDetalhesDaPessoaParaModal() {
        var application = mock(PessoaApplicationPorta.class);
        var especificacaoApplication = mock(EspecificacaoApplicationPorta.class);
        var controller = new PessoaController(application, especificacaoApplication, new ObjectMapper());
        var id = UUID.randomUUID();
        var especId = UUID.randomUUID();
        var pessoa = new PessoaResponseDto(
                id, "Maria da Silva", "Observação", especId, "Especificação 1", "ALTA", UUID.randomUUID(), 2, true, 2, false, null,
                "Rua Central, 10", "12345678900", "77999999999");
        var model = new ExtendedModelMap();
        when(application.buscar(id)).thenReturn(pessoa);

        var view = controller.detalhes(id, model);

        assertEquals("paginas/pessoa/detalhesPessoa :: detalhesPessoa", view);
        assertSame(pessoa, model.getAttribute("pessoa"));
        verify(application).buscar(id);
    }

    @Test
    void excluiPessoaEAtualizaLista() {
        var application = mock(PessoaApplicationPorta.class);
        var controller = new PessoaController(application, mock(EspecificacaoApplicationPorta.class), new ObjectMapper());
        var id = UUID.randomUUID();
        var response = new MockHttpServletResponse();
        var view = controller.deletar(id, false, "", null, null, 0, new ExtendedModelMap(), response);
        verify(application).deletar(id);
        assertEquals("layout/vazio :: vazio", view);
        assertEquals("atualizar-pessoas", response.getHeader("HX-Trigger-After-Settle"));
    }

    @Test
    void exibeMensagemDaApiQuandoPessoaPossuiViagem() {
        var application = mock(PessoaApplicationPorta.class);
        var controller = new PessoaController(application, mock(EspecificacaoApplicationPorta.class), new ObjectMapper());
        var id = UUID.randomUUID();
        var pessoa = new PessoaResponseDto(id, "Maria da Silva", "", UUID.randomUUID(), "Padrão",
                "ALTA", UUID.randomUUID(), 2, false, 0, false, null, "", null, "77999999999");
        when(application.buscarArquivado(id)).thenReturn(pessoa);
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null,
                "{\"mensagem\":\"Pessoa possui viagens\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))
                .when(application).deletar(id);
        var model = new ExtendedModelMap();
        var view = controller.deletar(id, true, "Maria", null, null, 1, model, new MockHttpServletResponse());
        assertEquals("paginas/pessoa/detalhesPessoa :: detalhesPessoa", view);
        assertEquals("Pessoa possui viagens", model.getAttribute("erroGlobal"));
        assertSame(pessoa, model.getAttribute("pessoa"));
        assertEquals(true, model.getAttribute("arquivado"));
    }

    @Test
    void arquivaPessoaEFechaModalComFragmentoVazio() {
        var application = mock(PessoaApplicationPorta.class);
        var especificacaoApplication = mock(EspecificacaoApplicationPorta.class);
        var controller = new PessoaController(application, especificacaoApplication, new ObjectMapper());
        var id = UUID.randomUUID();
        when(application.listar("", false, 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        when(especificacaoApplication.listar("", false, 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        when(especificacaoApplication.listar("", true, 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 20, 0, 0));
        var view = controller.arquivar(id, "", null, null, 0, new ExtendedModelMap());
        assertEquals("paginas/pessoa/tabPessoasAtivas :: atualizacaoLista", view);
        verify(application).arquivar(id);
    }
}
