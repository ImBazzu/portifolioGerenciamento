package br.com.imbazzu.frontSpring.localidade.adpter.in.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalTime;
import java.util.UUID;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.ResourceAccessException;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.imbazzu.frontSpring.localidade.adpter.in.controller.LocalidadeFormularioController.CidadeFormulario;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeRequestDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.CidadeResponseDto;
import br.com.imbazzu.frontSpring.localidade.core.dto.DestinoRequestDto;
import br.com.imbazzu.frontSpring.localidade.core.excecoes.LocalidadeNaoEncontradaException;
import br.com.imbazzu.frontSpring.localidade.core.porta.in.LocalidadeApplicationPorta;
import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;

class LocalidadeFormularioControllerTest {

    @Test
    void converteTempoDoFormularioParaRequisicao() {
        var application = mock(LocalidadeApplicationPorta.class);
        var controller = new LocalidadeFormularioController(application);
        var cidade = new CidadeFormulario("Cidade", "BA", LocalTime.of(23, 59));
        when(application.listarCidades("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 10, 0, 0));

        controller.salvar(cidade, new BeanPropertyBindingResult(cidade, "cidade"), "", 0, new ExtendedModelMap());

        verify(application).salvarCidade(new CidadeRequestDto("Cidade", "BA", 23, 59));
    }

    @Test
    void recebeTempoComoCampoUnicoDoFormulario() throws Exception {
        var application = mock(LocalidadeApplicationPorta.class);
        when(application.listarCidades("", 0)).thenReturn(new ResultadoPaginado<>(List.of(), 0, 10, 0, 0));
        var mvc = MockMvcBuilders.standaloneSetup(new LocalidadeFormularioController(application)).build();

        mvc.perform(post("/localidade").header("HX-Request", "true")
                .param("nome", "Cidade").param("estado", "BA").param("tempoViagem", "01:05"))
                .andExpect(status().isOk());

        verify(application).salvarCidade(new CidadeRequestDto("Cidade", "BA", 1, 5));
    }

    @Test
    void avisaSobreDuracaoAntigaQueNaoCabeNoCampo() {
        var application = mock(LocalidadeApplicationPorta.class);
        var id = UUID.randomUUID();
        when(application.buscarCidade(id)).thenReturn(new CidadeResponseDto(id, "Cidade", "BA", "25:15", 0));
        var model = new ExtendedModelMap();

        new LocalidadeFormularioController(application).formEditar(id, false, model);

        assertNull(((CidadeFormulario) model.get("cidade")).tempoViagem());
        assertNotNull(model.get("duracaoAntiga"));
    }

    @Test
    void carregaDuracaoExistenteSemZerosAEsquerda() {
        var application = mock(LocalidadeApplicationPorta.class);
        var id = UUID.randomUUID();
        when(application.buscarCidade(id)).thenReturn(new CidadeResponseDto(id, "Cidade", "BA", "1:5", 0));
        var model = new ExtendedModelMap();

        new LocalidadeFormularioController(application).formEditar(id, false, model);

        assertEquals(LocalTime.of(1, 5), ((CidadeFormulario) model.get("cidade")).tempoViagem());
    }

    @Test
    void informaQueDestinoFoiAtualizadoQuandoConsultaPosteriorFalha() {
        var application = mock(LocalidadeApplicationPorta.class);
        var cidade = UUID.randomUUID();
        var id = UUID.randomUUID();
        var destino = new DestinoRequestDto(cidade, "Hospital");
        var model = new ExtendedModelMap();
        doThrow(new ResourceAccessException("Falha de comunicação")).when(application).buscarCidade(cidade);

        var view = new LocalidadeDestinoController(application, new ObjectMapper()).editar(
                id, cidade, destino, new BeanPropertyBindingResult(destino, "destino"), model);

        verify(application).editarDestino(id, "Hospital");
        assertEquals("localidade/formDestino :: erroAtualizacao", view);
        assertEquals("Destino atualizado, mas não foi possível atualizar a cidade. Recarregue a página.",
                model.get("erroAtualizacao"));
    }

    @Test
    void informaQueDestinoFoiSalvoQuandoCidadeNaoEstaMaisDisponivel() throws Exception {
        var application = mock(LocalidadeApplicationPorta.class);
        var cidade = UUID.randomUUID();
        var destino = new DestinoRequestDto(cidade, "Hospital");
        var model = new ExtendedModelMap();
        when(application.salvarDestino(destino)).thenReturn(UUID.randomUUID());
        when(application.buscarCidade(cidade)).thenThrow(new LocalidadeNaoEncontradaException(cidade));

        var view = new LocalidadeDestinoController(application, new ObjectMapper()).salvar(
                destino, new BeanPropertyBindingResult(destino, "destino"), false, model, null);

        assertEquals("localidade/formDestino :: erroAtualizacao", view);
        assertEquals("Destino salvo, mas não foi possível atualizar a cidade. Recarregue a página.",
                model.get("erroAtualizacao"));
    }
}
