package br.com.imbazzu.frontSpring.agendamento.adpter.in.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.time.LocalTime;
import java.util.UUID;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.client.HttpClientErrorException;
import org.xml.sax.InputSource;

import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.CarregadorOpcoesAgendamento;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.apoio.MontadorDetalhesPassageiros;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.OpcoesAgendamento;
import br.com.imbazzu.frontSpring.agendamento.adpter.in.controller.view.PassageiroDetalheView;
import br.com.imbazzu.frontSpring.agendamento.adpter.out.api.AgendamentoApi;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AgendaDiaResponseDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AbrirVeiculoRequestDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.VerificacaoVeiculosResponseDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.VeiculoPermitidoDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.VeiculoAbertoResponseDto;
import br.com.imbazzu.frontSpring.agendamento.core.dto.AgendamentoResponseDto;
import br.com.imbazzu.frontSpring.lista.core.dto.ListaResponseDto;
import br.com.imbazzu.frontSpring.motorista.MotoristaApi;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;
import br.com.imbazzu.frontSpring.pessoa.core.porta.in.PessoaApplicationPorta;
import br.com.imbazzu.frontSpring.veiculo.core.FinalidadeAberturaVeiculo;
import br.com.imbazzu.frontSpring.veiculo.core.dto.TipoVeiculoResponseDto;
import br.com.imbazzu.frontSpring.veiculo.core.porta.in.VeiculoApplicationPorta;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class AgendamentoInsercaoWebTest {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AgendamentoApi api;
    @MockitoBean
    private CarregadorOpcoesAgendamento carregador;
    @MockitoBean
    private MontadorDetalhesPassageiros detalhes;
    @MockitoBean
    private MotoristaApi motoristas;
    @MockitoBean
    private PessoaApplicationPorta pessoas;
    @MockitoBean
    private VeiculoApplicationPorta tiposVeiculo;

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void atendimentoEspecialAbreFormularioEEnviaHorarioAoAgendar() throws Exception {
        var data = LocalDate.of(2034, 2, 1);
        var tipo = new TipoVeiculoResponseDto(UUID.randomUUID(), "Carro", 4);
        var lista = new ListaResponseDto(UUID.randomUUID(), "Emergência", "", 0, 0, false,
                List.of(), List.of(), List.of(), List.of(), "EMERGENCIA");
        var opcoes = new OpcoesAgendamento(List.of(lista), List.of(tipo), List.of(), List.of());
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", opcoes.listas());
            model.addAttribute("tiposVeiculo", opcoes.tiposVeiculo());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/agendamentos/carros/atendimento").param("data", data.toString())
                        .param("idLista", lista.id().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"agendamentoModal\"")))
                .andExpect(content().string(containsString("data-origem-especial=\"true\"")))
                .andExpect(content().string(containsString("name=\"idLista\" value=\"" + lista.id() + "\"")))
                .andExpect(content().string(matchesPattern("(?s).*<button(?=[^>]*id=\"abrirCadastroPessoa\")(?=[^>]*tabindex=\"-1\")[^>]*>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<button(?=[^>]*id=\"abrirCadastroDestino\")(?=[^>]*tabindex=\"-1\")[^>]*>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*id=\"chegadaAgendamento\")(?=[^>]*data-horario-atual=\"true\")[^>]*>.*")));

        var pessoa = new PessoaResponseDto(UUID.randomUUID(), "Ana Souza", "", UUID.randomUUID(),
                "Padrão", "Normal", UUID.randomUUID(), 0, false, 0, true, null, "", null, null);
        var destino = UUID.randomUUID();
        when(pessoas.buscar(pessoa.id())).thenReturn(pessoa);
        when(api.verificarVeiculos(eq(data), any())).thenReturn(new VerificacaoVeiculosResponseDto(
                List.of(new VeiculoPermitidoDto(tipo.id(), "Carro", 4, List.of())), List.of()));
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(), List.of()));
        mvc.perform(post("/agendamentos/verificar-veiculos").header("HX-Request", "true")
                        .param("data", data.toString()).param("idPessoa", pessoa.id().toString())
                        .param("idLista", lista.id().toString()).param("idDestino", destino.toString())
                        .param("horarioChegada", "09:00").param("informarHorarioSaida", "true")
                        .param("origemCarros", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"abrirCarroEspecial\" value=\"true\"")))
                .andExpect(content().string(containsString("Abrir carro e agendar")));
        mvc.perform(post("/agendamentos/passageiros").header("HX-Request", "true")
                        .param("data", data.toString()).param("idPessoa", pessoa.id().toString())
                        .param("idLista", lista.id().toString()).param("idTipoVeiculo", tipo.id().toString())
                        .param("idDestino", destino.toString()).param("horarioChegada", "09:00")
                        .param("informarHorarioSaida", "true").param("origemCarros", "true")
                        .param("abrirCarroEspecial", "true").param("solicitante", "Hospital").param("motivo", "Alta"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("HX-Redirect", "/agendamentos/carros?data=" + data));
        verify(api).criar(eq(data), org.mockito.ArgumentMatchers.argThat(request ->
                request.abrirCarroEspecial() && request.informarHorarioSaida()
                        && LocalTime.of(9, 0).equals(request.horarioChegada()) && request.idVeiculo() == null));
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO"})
    void atendimentoEspecialRejeitaListaIndisponivelAoUsuario() throws Exception {
        when(carregador.carregarParaUsuario())
                .thenReturn(new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of()));
        mvc.perform(post("/agendamentos/passageiros").header("HX-Request", "true")
                        .param("data", "2034-02-01").param("idPessoa", UUID.randomUUID().toString())
                        .param("idLista", UUID.randomUUID().toString()).param("idTipoVeiculo", UUID.randomUUID().toString())
                        .param("idDestino", UUID.randomUUID().toString()).param("horarioChegada", "09:00")
                        .param("informarHorarioSaida", "true").param("origemCarros", "true")
                        .param("abrirCarroEspecial", "true"))
                .andExpect(status().isForbidden());
        verify(api, never()).criar(any(), any());
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void agendaVaziaPermiteIniciarCadastroSemAbrirDia() throws Exception {
        var data = LocalDate.of(2034, 2, 1);
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Iniciar agendamento")))
                .andExpect(content().string(containsString("Abrir veículo físico")))
                .andExpect(content().string(not(containsString("Abrir agenda do dia"))));
        mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Abrir atendimento")))
                .andExpect(content().string(not(containsString("Não há agenda aberta"))));
        for (String caminho : List.of("/", "/agendamentos/carros")) {
            mvc.perform(get(caminho).param("data", data.toString())
                            .header("HX-History-Restore-Request", "true"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("hx-history-elt")))
                    .andExpect(content().string(containsString("\"historyRestoreAsHxRequest\":false")));
        }
    }

    @Test
    void edicaoParcialDoHorarioAtualizaOCarroSemRedirecionar() throws Exception {
        var id = UUID.randomUUID();
        mvc.perform(post("/agendamentos/veiculos/{id}/editar", id)
                        .header("HX-Request", "true")
                        .param("data", "2026-12-01")
                        .param("horarioSaida", "05:29"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("HX-Trigger", containsString(id.toString())));
        verify(api).atualizarVeiculo(eq(id), any());
    }

    @Test
    void erroNaEdicaoParcialNaoInformaSucesso() throws Exception {
        var id = UUID.randomUUID();
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito", null, null, null))
                .when(api).atualizarVeiculo(eq(id), any());
        mvc.perform(post("/agendamentos/veiculos/{id}/editar", id)
                        .header("HX-Request", "true")
                        .param("data", "2026-12-01")
                        .param("horarioSaida", "05:30"))
                .andExpect(status().isConflict())
                .andExpect(header().doesNotExist("HX-Trigger"));
    }

    @Test
    void atribuicaoParcialAtualizaCarroEPendencias() throws Exception {
        var carro = UUID.randomUUID();
        var primeiro = UUID.randomUUID();
        var segundo = UUID.randomUUID();
        mvc.perform(post("/agendamentos/atribuir-direto")
                        .header("HX-Request", "true").param("data", "2026-12-01")
                        .param("idVeiculo", carro.toString())
                        .param("paginaCarros", "true")
                        .param("idAgendamentos", primeiro.toString(), segundo.toString()))
                .andExpect(status().isNoContent())
                .andExpect(header().string("HX-Trigger", containsString("\"pendencias\":true")));
        verify(api).atribuirVarios(List.of(primeiro, segundo), carro);
        mvc.perform(post("/agendamentos/atribuir-direto")
                        .header("HX-Request", "true").param("data", "2026-12-01")
                        .param("idVeiculo", carro.toString()).param("idAgendamentos", primeiro.toString()))
                .andExpect(status().isNoContent())
                .andExpect(header().string("HX-Trigger", containsString("\"agenda-atualizada\"")));
        verify(api).atribuir(primeiro, carro);
        mvc.perform(post("/agendamentos/atribuir-direto")
                        .header("HX-Request", "true").param("data", "2026-12-01")
                        .param("idVeiculo", carro.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("HX-Trigger"));
    }

    @Test
    void remocaoParcialAtualizaCarroRealEPendencias() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var passageiro = UUID.randomUUID();
        var carro = UUID.randomUUID();
        when(api.buscarPorId(passageiro)).thenReturn(new AgendamentoResponseDto(passageiro, data,
                UUID.randomUUID(), UUID.randomUUID(), null, UUID.randomUUID(), UUID.randomUUID(),
                LocalTime.NOON, null, false, 0, carro, List.of()));
        mvc.perform(post("/agendamentos/{id}/remover-veiculo", passageiro)
                        .header("HX-Request", "true").param("data", data.toString()))
                .andExpect(status().isNoContent())
                .andExpect(header().string("HX-Trigger", containsString(carro.toString())))
                .andExpect(header().string("HX-Trigger", containsString("\"pendencias\":true")));
        verify(api).removerDoVeiculo(passageiro);
        mvc.perform(post("/agendamentos/{id}/remover-veiculo", passageiro)
                        .header("HX-Request", "true").param("data", "2026-12-02"))
                .andExpect(status().isConflict());
    }

    @Test
    void edicaoDePendentePorHtmxPreservaRedirectDaPaginaDeCarros() throws Exception {
        var id = UUID.randomUUID();
        mvc.perform(post("/agendamentos/{id}/editar", id).header("HX-Request", "true")
                        .param("data", "2026-12-01").param("idTipoVeiculo", UUID.randomUUID().toString())
                        .param("idDestino", UUID.randomUUID().toString()).param("horarioChegada", "08:00")
                        .param("paginaCarros", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamentos/carros?data=2026-12-01"));
        verify(api).atualizar(eq(id), any());
    }

    @Test
    void falhaAoBuscarPendenciasNaoRetornaFragmentoVazio() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        when(carregador.carregarParaUsuario())
                .thenReturn(new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of()));
        when(api.buscarDia(data)).thenThrow(
                HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Não encontrada", null, null, null));
        mvc.perform(get("/agendamentos/carros/pendencias").param("data", data.toString()))
                .andExpect(status().isBadGateway());
        mvc.perform(get("/agendamentos/atualizacao-oob").param("data", data.toString()))
                .andExpect(status().isBadGateway());
        mvc.perform(get("/agendamentos/carros/atualizacao-oob").param("data", data.toString())
                        .param("idVeiculo", UUID.randomUUID().toString()))
                .andExpect(status().isBadGateway());
    }

    @Test
    void respostaOobRefletePassageiroAtribuidoSemManterPendencia() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var idCarro = UUID.randomUUID();
        var idTipo = UUID.randomUUID();
        var passageiro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                null, idTipo, UUID.randomUUID(), LocalTime.NOON, null, false, 0, idCarro, List.of());
        var carro = new VeiculoAbertoResponseDto(idCarro, data, idTipo, "Carro", 4,
                "Carro 01", LocalTime.of(8, 0), 1, List.of(passageiro));
        var tipo = new TipoVeiculoResponseDto(idTipo, "Carro", 4);
        var opcoes = new OpcoesAgendamento(List.of(), List.of(tipo), List.of(), List.of());
        var detalhe = new PassageiroDetalheView("Ana", "", "111", "", "", "Cidade", "Destino", 0, "", false);
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(Map.of(passageiro.id(), detalhe));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of(tipo));
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var html = mvc.perform(get("/agendamentos/carros/atualizacao-oob").param("data", data.toString())
                        .param("idVeiculo", idCarro.toString()).param("pendencias", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var inicioCartao = html.indexOf("id=\"carro-" + idCarro + "\"");
        assertTrue(inicioCartao > 0);
        assertFalse(html.substring(0, inicioCartao).contains(">Ana</strong>"));
        assertTrue(html.substring(inicioCartao).contains(">Ana</strong>"));
        mvc.perform(get("/agendamentos/carros/atualizacao-oob").param("data", data.toString())
                        .param("idVeiculo", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void modalRenderizaEncaixeFixoEIncluiIdNoFormulario() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 4, null, null, 0, List.of());
        var encaixe = new ListaResponseDto(UUID.randomUUID(), "Encaixe", "", 0, 0, false,
                List.of(), List.of(), List.of(), List.of(), "ENCAIXE");
        var opcoes = new OpcoesAgendamento(List.of(encaixe), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", opcoes.listas());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/agendamentos/carros/veiculos/{id}/modal-agendamento", carro.id())
                        .param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern("(?s).*<select[^>]*id=\"listaAgendamento\"[^>]*disabled=\"disabled\".*")))
                .andExpect(content().string(containsString("name=\"idLista\" value=\"" + encaixe.id() + "\"")))
                .andExpect(content().string(containsString("hx-get=\"/localidade/destinos/formulario-agendamento\"")))
                .andExpect(content().string(containsString("hx-include=\"#idCidadeAgendamento\"")))
                .andExpect(content().string(containsString("Dados do passageiro e da viagem")))
                .andExpect(content().string(containsString("Verificar veículos")))
                .andExpect(content().string(matchesPattern("(?s).*<button(?=[^>]*id=\"abrirCadastroPessoa\")(?=[^>]*tabindex=\"-1\")[^>]*>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<button(?=[^>]*id=\"abrirCadastroDestino\")(?=[^>]*tabindex=\"-1\")[^>]*>.*")))
                .andExpect(content().string(containsString("Encaixe")));
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void aberturaDeVeiculoGrandeRenderizaPaginaComVeiculosNoturnos() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var noturno = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Ônibus", 40, "Noturno", LocalTime.of(4, 0), 0, List.of());
        var aberto = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Van", 12, "Van", LocalTime.of(8, 0), 0, List.of());
        var passageiro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), LocalTime.NOON, null, false, 0, null,
                List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(noturno, aberto), List.of(passageiro)));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montarPorAgendamento(anyList(), any())).thenReturn(Map.of(
                passageiro.id(), new PassageiroDetalheView("Ana", "", "111", "", "", "Cidade", "Destino", 0, "", false)));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/").param("data", data.toString()).flashAttr("veiculoParaInsercao", aberto.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-label=\"Navegação principal\"")))
                .andExpect(content().string(containsString("hx-select=\"#conteudo-principal\"")))
                .andExpect(content().string(containsString("hx-history-elt")))
                .andExpect(content().string(containsString("/webjars/bootstrap/5.3.3/css/bootstrap.min.css")))
                .andExpect(content().string(containsString("/css/agendamento.css")))
                .andExpect(content().string(containsString("href=\"/\" class=\"nav-link text-white active\"")))
                .andExpect(content().string(matchesPattern("(?s).*href=\"/\" class=\"nav-link text-white active\"[^>]*aria-current=\"page\".*")))
                .andExpect(content().string(containsString("href=\"/agendamentos/carros?data=" + data)))
                .andExpect(content().string(not(containsString("id=\"nav-group-agendamentos\""))))
                .andExpect(content().string(containsString("href=\"/minha-conta\"")))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(not(containsString("id=\"nav-group-frota\""))))
                .andExpect(content().string(not(containsString("id=\"nav-group-gestao\""))))
                .andExpect(content().string(containsString("Agendamentos e viagens")))
                .andExpect(content().string(containsString("aria-label=\"Filtrar por cidade\"")))
                .andExpect(content().string(containsString("aria-labelledby=\"atribuirPassageiroTitulo-" + aberto.id() + "\"")))
                .andExpect(content().string(containsString("type=\"checkbox\" name=\"idAgendamentos\"")))
                .andExpect(content().string(containsString("data-vagas-disponiveis=\"40\"")))
                .andExpect(content().string(containsString("Marque um ou mais passageiros pendentes")))
                .andExpect(content().string(not(containsString("id=\"motorista-resumo-\""))))
                .andExpect(content().string(containsString("Veículos a partir das 05:30")))
                .andExpect(content().string(containsString("data-modal-id=\"atribuirPassageiroModal-" + aberto.id() + "\"")))
                .andExpect(content().string(containsString("id=\"passageirosVeiculoModal-" + aberto.id() + "\"")));
        mvc.perform(get("/agendamentos/atualizacao-oob").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern("(?s).*id=\"agenda-veiculos\"[^>]*hx-swap-oob=\"outerHTML\".*")))
                .andExpect(content().string(matchesPattern("(?s).*id=\"agenda-insercao\"[^>]*hx-swap-oob=\"outerHTML\".*")))
                .andExpect(content().string(matchesPattern("(?s).*id=\"agenda-passageiros\"[^>]*hx-swap-oob=\"outerHTML\".*")))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void paginaDeCarrosDestacaAcoesEOrientaPendencias() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 4, "Carro 01", LocalTime.of(8, 0), 0, List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montarPorAgendamento(anyList(), any())).thenReturn(Map.of());
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var pagina = mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/agendamento.css")))
                .andExpect(content().string(matchesPattern("(?s).*href=\"/\" class=\"nav-link text-white active\"[^>]*aria-current=\"page\".*")))
                .andExpect(content().string(not(containsString("id=\"nav-group-agendamentos\""))))
                .andExpect(content().string(not(containsString("area-subnavegacao"))))
                .andExpect(content().string(containsString("Carros e passageiros")))
                .andExpect(content().string(containsString("<span>Abrir atendimento</span>")))
                .andExpect(content().string(containsString("Nenhum passageiro pendente para este carro.")))
                .andExpect(content().string(containsString("aria-labelledby=\"atribuirPassageiroCarroTitulo-" + carro.id() + "\"")))
                .andReturn().getResponse().getContentAsString();
        var fragmento = mvc.perform(get("/agendamentos/carros/pendencias").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"pendencias-carros\"")))
                .andExpect(content().string(containsString("hx-post=\"/agendamentos/atribuir-direto\"")))
                .andExpect(content().string(not(containsString("<html"))))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/agendamentos/carros/atualizacao-oob").param("data", data.toString())
                        .param("idVeiculo", carro.id().toString()).param("pendencias", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern("(?s).*id=\"pendencias-carros\"[^>]*hx-swap-oob=\"outerHTML\".*")))
                .andExpect(content().string(matchesPattern("(?s).*id=\"carro-" + carro.id() + "\"[^>]*hx-swap-oob=\"outerHTML\".*")));
        mvc.perform(get("/agendamentos/carros/atualizacao-oob").param("data", data.toString())
                        .param("idVeiculo", carro.id().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"pendencias-carros\""))))
                .andExpect(content().string(containsString("id=\"carro-" + carro.id() + "\"")));

        for (var html : List.of(pagina, fragmento)) {
            var inicio = html.indexOf("<section class=\"agenda-painel-dia");
            var fim = html.indexOf("</section>", inicio);
            assertTrue(inicio >= 0 && fim > inicio);
            var resumo = html.substring(inicio, fim + "</section>".length());
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new InputSource(new StringReader(resumo)));
        }
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void paginaMostraMenuDeOpcoesParaOnibusEInsercao() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var tipoOnibusId = UUID.randomUUID();
        var onibus = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, tipoOnibusId,
                "Ônibus", 40, "BUS-01", java.time.LocalTime.of(8, 0), 0, List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        var pessoa = new PessoaResponseDto(UUID.randomUUID(), "Ana Souza", "", UUID.randomUUID(),
                "Padrão", "Alta", UUID.randomUUID(), 2, false, 0, false, null,
                "", null, "11987654321");
        var listaId = UUID.randomUUID();
        var passageiroId = UUID.randomUUID();
        var passageiro = new AgendamentoResponseDto(passageiroId, data, pessoa.id(), listaId, null,
                tipoOnibusId, UUID.randomUUID(), LocalTime.of(9, 0), null, true, 0, null,
                List.of(tipoOnibusId), "Usuário", "Solicitante: Hospital\nMotivo: Alta");
        var agenda = new AgendaDiaResponseDto(data, List.of(onibus), List.of(passageiro),
                List.of(), List.of(passageiroId));
        when(pessoas.buscar(pessoa.id())).thenReturn(pessoa);
        when(api.buscarDia(data)).thenReturn(agenda);
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(carregador.nomesListas(any(), any())).thenReturn(Map.of(listaId, "Alta"));
        when(carregador.nomesTipos(any(), any())).thenReturn(Map.of(tipoOnibusId, "Ônibus"));
        when(detalhes.montarPorAgendamento(anyList(), any())).thenReturn(Map.of(
                passageiroId, new PassageiroDetalheView("Ana Souza", "", "11987654321",
                        "Rua das Flores, 123", "", "Cidade", "Hospital", 2, "Padrão", true)));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/").param("data", data.toString())
                        .flashAttr("idPessoaSelecionada", pessoa.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern("(?s).*<input[^>]*id=\"pessoaBusca\"[^>]*value=\"Ana Souza\"[^>]*>.*")))
                .andExpect(content().string(containsString("data-pessoa-campo=\"nome\">Ana Souza")))
                .andExpect(content().string(containsString("data-pessoa-campo=\"cpf\">Não informado")))
                .andExpect(content().string(containsString("data-pessoa-campo=\"telefone\">11987654321")))
                .andExpect(content().string(containsString("data-pessoa-campo=\"especificacao\">Padrão")))
                .andExpect(content().string(containsString("data-pessoa-campo=\"residencia\">Não")))
                .andExpect(content().string(containsString("hx-get=\"/pessoas/historico-viagens\"")))
                .andExpect(content().string(containsString("hx-include=\"#idPessoaAgendamento\"")))
                .andExpect(content().string(containsString("href=\"/?data=" + data + "&amp;novoPassageiro=true")))
                .andExpect(content().string(containsString("href=\"/agendamentos/pdf/carros?data=" + data + "\"")))
                .andExpect(content().string(containsString("PDF geral dos veículos")))
                .andExpect(content().string(containsString("href=\"/agendamentos/pdf/buscas-residencia?data=" + data + "\"")))
                .andExpect(content().string(containsString("PDF de busca na residência")))
                .andExpect(content().string(not(containsString("aria-label=\"Opções do veículo\""))))
                .andExpect(content().string(containsString("data-bs-target=\"#excluirVeiculoModal-" + onibus.id() + "\"")))
                .andExpect(content().string(containsString("hx-get=\"/motoristas/selecionar/" + onibus.id() + "/resumo?data=" + data + "&amp;carros=false\"")))
                .andExpect(content().string(containsString("hx-trigger=\"show.bs.modal from:closest .modal once, motorista-atualizado from:body\"")))
                .andExpect(content().string(containsString("id=\"motorista-resumo-" + onibus.id() + "\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#passageirosVeiculoModal-" + onibus.id() + "\"")))
                .andExpect(content().string(containsString("id=\"passageirosVeiculoModal-" + onibus.id() + "\"")))
                .andExpect(content().string(containsString("hx-get=\"/motoristas/selecionar/" + onibus.id() + "/visao-geral?data=" + data + "\"")))
                .andExpect(content().string(containsString("hx-get=\"/motoristas/selecionar/" + onibus.id() + "/chegada?data=" + data + "&amp;carros=false\"")))
                .andExpect(content().string(containsString("hx-trigger=\"show.bs.modal from:closest .modal once\"")))
                .andExpect(content().string(containsString("data-modal-retorno=\"passageirosVeiculoModal-" + onibus.id() + "\"")))
                .andExpect(content().string(containsString("class=\"py-3 text-center\">Nº</th>")))
                .andExpect(content().string(containsString("rowspan=\"2\">1</td>")))
                .andExpect(content().string(containsString(
                        "class=\"linha-passageiro-detalhes busca-na-residencia\"")))
                .andExpect(content().string(containsString("<td colspan=\"7\">")))
                .andExpect(content().string(containsString("Endereço para busca")))
                .andExpect(content().string(containsString("Rua das Flores, 123")))
                .andExpect(content().string(containsString("Solicitante: Hospital")))
                .andExpect(content().string(containsString("Motivo: Alta")))
                .andExpect(content().string(containsString("Selecionar motorista e veículo")))
                .andExpect(content().string(containsString("Nenhum passageiro atribuído a este veículo.")))
                .andExpect(content().string(containsString("data-bs-target=\"#atribuirPassageiroModal-" + onibus.id() + "\"")));
    }

    @Test
    void atualizaSomenteMotoristaDoVeiculoDoDia() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var veiculo = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Ônibus", 40, "BUS-01", LocalTime.of(8, 0), 0, List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(veiculo), List.of()));
        when(motoristas.atribuicoes(data)).thenReturn(List.of(
                new MotoristaApi.Atribuicao(veiculo.id(), UUID.randomUUID(), "Ana & Bia"),
                new MotoristaApi.Atribuicao(UUID.randomUUID(), UUID.randomUUID(), "Outro motorista")));

        mvc.perform(get("/agendamentos/veiculos/{id}/motorista-resumo", veiculo.id())
                        .param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"motorista-resumo-" + veiculo.id() + "\"")))
                .andExpect(content().string(containsString("Motorista: Ana &amp; Bia")))
                .andExpect(content().string(not(containsString("Outro motorista"))));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        mvc.perform(get("/agendamentos/veiculos/{id}/motorista-resumo", veiculo.id())
                        .param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sem motorista")));
        mvc.perform(get("/agendamentos/veiculos/{id}/motorista-resumo", UUID.randomUUID())
                        .param("data", data.toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void modalDeCadaVeiculoMostraSomenteSeusPassageiros() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var lista = UUID.randomUUID();
        var primeiroId = UUID.randomUUID();
        var segundoId = UUID.randomUUID();
        var ana = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), lista,
                UUID.randomUUID(), tipo, UUID.randomUUID(), LocalTime.NOON, null, true, 0, primeiroId, List.of());
        var bia = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), lista,
                UUID.randomUUID(), tipo, UUID.randomUUID(), LocalTime.NOON, null, false, 1, segundoId, List.of());
        var caio = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), lista,
                UUID.randomUUID(), tipo, UUID.randomUUID(), LocalTime.NOON, null, true, 0, primeiroId, List.of());
        var primeiro = new VeiculoAbertoResponseDto(primeiroId, data, tipo, "Ônibus", 40,
                "BUS-01", LocalTime.of(8, 0), 2, List.of(ana, caio));
        var segundo = new VeiculoAbertoResponseDto(segundoId, data, tipo, "Ônibus", 40,
                "BUS-02", LocalTime.of(9, 0), 2, List.of(bia));
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        var detalheAna = new PassageiroDetalheView("Ana", "12345678900", "111", "Rua das Flores, 10", "", "Cidade A", "Destino A", 0, "", false);
        var detalheBia = new PassageiroDetalheView("Bia", "", "222", "", "", "Cidade B", "Destino B", 1, "", false);
        var detalheCaio = new PassageiroDetalheView("Caio", "", "333", "", "", "Cidade A", "Destino A", 0, "", false);
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(primeiro, segundo), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montarPorAgendamento(any(), any())).thenReturn(
                Map.of(ana.id(), detalheAna, bia.id(), detalheBia, caio.id(), detalheCaio));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var html = mvc.perform(get("/").param("data", data.toString())
                        .flashAttr("retornarAoVeiculo", primeiroId)
                        .flashAttr("erro", "Não foi possível salvar."))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("data-modal-id=\"passageirosVeiculoModal-" + primeiroId + "\""));
        var inicioPrimeiro = html.indexOf("id=\"passageirosVeiculoModal-" + primeiroId + "\"");
        var inicioSegundo = html.indexOf("id=\"passageirosVeiculoModal-" + segundoId + "\"");
        assertTrue(inicioPrimeiro >= 0 && inicioSegundo > inicioPrimeiro);
        var modalPrimeiro = html.substring(inicioPrimeiro, inicioSegundo);
        var modalSegundo = html.substring(inicioSegundo, html.indexOf("<!-- MODAIS DE INSERÇÃO DIRETA -->", inicioSegundo));
        assertTrue(modalPrimeiro.contains("Não foi possível salvar."));
        assertFalse(modalSegundo.contains("Não foi possível salvar."));
        assertTrue(modalPrimeiro.contains(">Ana</strong>"));
        assertFalse(modalPrimeiro.contains(">Bia</strong>"));
        assertTrue(modalSegundo.contains(">Bia</strong>"));
        assertFalse(modalSegundo.contains(">Ana</strong>"));
        assertTrue(modalPrimeiro.contains("data-cpf=\"12345678900\""));
        assertTrue(modalPrimeiro.contains("table-warning"));
        assertTrue(modalPrimeiro.contains("Buscar na residência:"));
        assertTrue(modalPrimeiro.contains("Rua das Flores, 10"));
        assertTrue(modalPrimeiro.contains("Endereço não informado"));
        assertFalse(modalSegundo.contains("table-warning"));
        assertFalse(modalSegundo.contains("Buscar na residência:"));
        assertFalse(modalPrimeiro.contains("Selecionar motorista"));
        assertTrue(modalPrimeiro.contains("data-filtro=\"pessoa\""));
        assertTrue(modalPrimeiro.contains("data-filtro=\"cidade\""));
        assertTrue(modalPrimeiro.contains("data-filtro=\"destino\""));
        assertTrue(modalPrimeiro.contains("href=\"/agendamentos/pdf/veiculos/" + primeiroId + "?data=" + data + "\""));
        assertTrue(modalPrimeiro.contains("data-bs-target=\"#editarAgendamentoModal-" + ana.id() + "\""));
        assertTrue(modalPrimeiro.contains("data-modal-retorno=\"passageirosVeiculoModal-" + primeiroId + "\""));
        var editorOnibus = modalPrimeiro.indexOf("id=\"editarDadosViagem-" + primeiroId + "\"");
        assertTrue(editorOnibus > 0);
        assertTrue(modalPrimeiro.substring(0, editorOnibus).contains("Resumo da viagem"));
        assertFalse(modalPrimeiro.substring(0, editorOnibus).contains("Horários da viagem"));
        assertTrue(modalPrimeiro.substring(editorOnibus).contains("Horários da viagem"));
        assertTrue(html.contains("id=\"editarAgendamentoModal-" + ana.id() + "\""));
        assertTrue(html.indexOf("id=\"editarAgendamentoModal-" + ana.id() + "\"")
                > html.indexOf("</table>", html.indexOf("id=\"tabelaPassageiros\"")));
        assertTrue(modalSegundo.contains("data-bs-target=\"#editarAgendamentoModal-" + bia.id() + "\""));
        assertTrue(html.contains("id=\"editarAgendamentoModal-" + bia.id() + "\""));
    }

    @Test
    void edicaoRetornaAoModalDoVeiculoSomenteQuandoSolicitado() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var agendamento = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var tipo = UUID.randomUUID();
        var destino = UUID.randomUUID();

        mvc.perform(post("/agendamentos/{id}/editar", agendamento)
                        .param("data", data.toString())
                        .param("idTipoVeiculo", tipo.toString())
                        .param("idDestino", destino.toString())
                        .param("horarioChegada", "12:00")
                        .param("idVeiculo", veiculo.toString())
                        .param("retornarAoVeiculo", veiculo.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("retornarAoVeiculo", veiculo))
                .andExpect(redirectedUrl("/?data=" + data));

        mvc.perform(post("/agendamentos/{id}/editar", agendamento)
                        .param("data", data.toString())
                        .param("idTipoVeiculo", tipo.toString())
                        .param("idDestino", destino.toString())
                        .param("horarioChegada", "12:00")
                        .param("idVeiculo", veiculo.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeCount(1));

        doThrow(new HttpClientErrorException(HttpStatus.BAD_REQUEST))
                .when(api).atualizar(any(), any());
        mvc.perform(post("/agendamentos/{id}/editar", agendamento)
                        .param("data", data.toString())
                        .param("idTipoVeiculo", tipo.toString())
                        .param("idDestino", destino.toString())
                        .param("horarioChegada", "12:00")
                        .param("idVeiculo", veiculo.toString())
                        .param("retornarAoVeiculo", veiculo.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"))
                .andExpect(flash().attribute("retornarAoVeiculo", veiculo));
    }

    @Test
    void passageirosPendentesDeCarroMantemDetalhesSemTrocaRapida() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = new TipoVeiculoResponseDto(UUID.randomUUID(), "Carro", 4);
        var passageiro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), tipo.id(), UUID.randomUUID(), LocalTime.NOON, null, false, 0, null, List.of());
        var agenda = new AgendaDiaResponseDto(data, List.of(), List.of(passageiro));
        var opcoes = new OpcoesAgendamento(List.of(), List.of(tipo), List.of(), List.of());
        var detalhe = new PassageiroDetalheView("Ana", "", "111", "", "", "Cidade", "Destino", 0, "", false);
        when(api.buscarDia(data)).thenReturn(agenda);
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(Map.of(passageiro.id(), detalhe));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of(tipo));
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"acoes-abrir-carro dropup\"")))
                .andExpect(content().string(containsString("id=\"menuAberturaCarro\" data-bs-toggle=\"dropdown\"")))
                .andExpect(content().string(containsString("action=\"/agendamentos/carros/veiculos\"")))
                .andExpect(content().string(containsString("hx-get=\"/agendamentos/carros/atendimento?data=" + data)))
                .andExpect(content().string(not(containsString("name=\"capacidadePassageiros\""))))
                .andExpect(content().string(not(containsString("Motivo da abertura"))))
                .andExpect(content().string(containsString("data-bs-target=\"#editarAgendamentoModal-" + passageiro.id() + "\"")))
                .andExpect(content().string(containsString("id=\"editarAgendamentoModal-" + passageiro.id() + "\"")))
                .andExpect(content().string(matchesPattern("(?s).*<form(?=[^>]*hx-boost=\"true\")(?=[^>]*hx-select=\"#conteudo-principal\")(?=[^>]*hx-disinherit=\"hx-select\")[^>]*>.*")))
                .andExpect(content().string(containsString("hx-get=\"/pessoas/abrirFormulario/" + passageiro.idPessoa() + "?contextoAgendamento=true\"")))
                .andExpect(content().string(not(containsString("Troca Rápida"))))
                .andExpect(content().string(not(containsString("js-troca-rapida-tipo"))));
    }

    @Test
    void paginaDeCarrosOfereceCapacidadeRealEDestacaOcupacaoAdicional() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 6, null, null, 5, List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"capacidadePassageiros\""))))
                .andExpect(content().string(not(containsString("id=\"abrirEmergenciaModal\""))))
                .andExpect(content().string(not(containsString("id=\"abrirAltaModal\""))))
                .andExpect(content().string(containsString("Acima de 4 passageiros")))
                .andExpect(content().string(not(containsString("id=\"avisoOcupacaoCarro\""))));
    }

    @Test
    void graficoDeCarrosUsaEscalaDeQuatroOuSeisSemAlterarVagasReais() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        for (int ocupados : List.of(0, 3, 4, 5, 6)) {
            var carro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                    "Carro", 6, null, null, ocupados, List.of());
            when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
            int escala = ocupados <= 4 ? 4 : 6;
            int percentual = ocupados * 100 / escala;
            String vagas = ocupados == 6 ? "Lotado" : (6 - ocupados) + (ocupados == 5 ? " livre" : " livres");

            mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(">" + ocupados + " / " + escala + "</strong>")))
                    .andExpect(content().string(containsString("aria-valuemax=\"" + escala + "\"")))
                    .andExpect(content().string(containsString("width: " + percentual + "%")))
                    .andExpect(content().string(containsString(">" + vagas + "</small>")));
        }
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void horariosEFiltroDeSaidaSaoRenderizadosNosVeiculosEAtualizacoesParciais() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carroPendente = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 4, null, LocalTime.of(6, 15), 0, List.of());
        var carroSaiu = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 6, null, null, 0, List.of(), LocalDateTime.of(2026, 12, 1, 7, 0));
        var carroChegou = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Carro", 4, null, LocalTime.of(7, 0), 4, List.of(),
                LocalDateTime.of(2026, 12, 1, 7, 30), FinalidadeAberturaVeiculo.AJUSTE, null,
                LocalTime.of(7, 0), null, LocalTime.of(13, 15));
        var onibus = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Ônibus", 40, null, LocalTime.of(8, 30), 0, List.of());
        var onibusChegou = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(),
                "Ônibus", 40, null, LocalTime.of(8, 0), 40, List.of(), null,
                FinalidadeAberturaVeiculo.AJUSTE, null, LocalTime.of(8, 0), null, LocalTime.of(14, 0));
        var agenda = new AgendaDiaResponseDto(data, List.of(carroPendente, carroSaiu, carroChegou, onibus, onibusChegou), List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(agenda);
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(Map.of());
        when(detalhes.montarPorAgendamento(any(), any())).thenReturn(Map.of());
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/webjars/bootstrap/5.3.3/js/bootstrap.bundle.min.js")))
                .andExpect(content().string(containsString("/js/agendamento-filtros.js?v=4")))
                .andExpect(content().string(containsString("/js/agendamento-selecao-viagem.js?v=2")))
                .andExpect(content().string(containsString("/js/agendamento-edicao.js?v=")))
                .andExpect(content().string(containsString("id=\"filtroSaidaCarros\"")))
                .andExpect(content().string(containsString("hx-get=\"/motoristas/selecionar/" + carroPendente.id() + "/resumo?data=" + data + "&amp;carros=true\"")))
                .andExpect(content().string(containsString("data-saida-confirmada=\"false\"")))
                .andExpect(content().string(containsString("data-saida-confirmada=\"true\"")))
                .andExpect(content().string(containsString("viagem-prevista")))
                .andExpect(content().string(containsString("viagem-saiu")))
                .andExpect(content().string(containsString("viagem-chegada")))
                .andExpect(content().string(containsString("4 / 4")))
                .andExpect(content().string(containsString("Sem vagas")))
                .andExpect(content().string(containsString("4 vagas disponíveis")))
                .andExpect(content().string(containsString(">13:15</strong>")))
                .andExpect(content().string(not(containsString("Código: " + carroPendente.id()))))
                .andExpect(content().string(containsString("Saída prevista")))
                .andExpect(content().string(containsString(">06:15</strong>")))
                .andExpect(content().string(containsString(">A definir</strong>")));
        mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carroSaiu.id())
                        .param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-saida-confirmada=\"true\"")))
                .andExpect(content().string(containsString(">A definir</strong>")));
        mvc.perform(get("/").param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/js/agendamento-filtros.js?v=4")))
                .andExpect(content().string(containsString("/js/agendamento-selecao-viagem.js?v=2")))
                .andExpect(content().string(containsString("/js/agendamento-edicao.js?v=")))
                .andExpect(content().string(containsString("Saída prevista")))
                .andExpect(content().string(containsString(">08:30</strong>")))
                .andExpect(content().string(containsString("viagem-chegada")))
                .andExpect(content().string(containsString("40 / 40")))
                .andExpect(content().string(containsString("Sem vagas")))
                .andExpect(content().string(containsString(">14:00</strong>")));
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void cartaoExibePassageirosEAcoesFicamNoModal() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carroId = UUID.randomUUID();
        var tipo = UUID.randomUUID();
        var passageiro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), tipo, UUID.randomUUID(), LocalTime.of(9, 0), null, true, 2, carroId, List.of());
        var carro = new VeiculoAbertoResponseDto(carroId, data, tipo, "Carro", 4, null,
                LocalTime.of(6, 15), 3, List.of(passageiro));
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(Map.of(passageiro.id(),
                new PassageiroDetalheView("Ana", "", "111", "Rua A", "", "Cidade A", "Hospital A", 2,
                        "Especificação Teste", false)));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var html = mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carroId).param("data", data.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var cartao = html.substring(0, html.indexOf("</article>"));
        assertTrue(cartao.contains(">Ana</strong>"));
        assertTrue(cartao.contains("Telefone: 111"));
        assertTrue(cartao.contains(" • Especificação Teste"));
        assertTrue(cartao.contains("Cidade A · Hospital A"));
        assertTrue(cartao.contains("Chegada: 09:00 · Acompanhantes: 2"));
        assertTrue(cartao.contains("Buscar na residência:"));
        assertTrue(cartao.contains("bg-warning-subtle rounded px-2"));
        assertTrue(cartao.contains("Rua A"));
        assertFalse(cartao.contains("bi-three-dots-vertical"));
        assertFalse(cartao.contains("Gerar PDF"));
        var inicioModal = html.indexOf("id=\"gerenciarCarroModal-" + carroId + "\"");
        var inicioEditor = html.indexOf("id=\"editarDadosViagem-" + carroId + "\"");
        assertTrue(inicioModal >= 0 && inicioEditor > inicioModal);
        var modal = html.substring(inicioModal, inicioEditor);
        var editor = html.substring(inicioEditor);
        assertTrue(modal.contains("Gerar PDF"));
        assertTrue(modal.contains("Excluir carro"));
        assertTrue(modal.contains("Resumo da viagem"));
        assertTrue(modal.contains("data-bs-target=\"#editarDadosViagem-" + carroId + "\""));
        assertTrue(modal.contains(">Ana</strong>"));
        assertTrue(modal.contains("Telefone: 111"));
        assertTrue(modal.contains(" • Especificação Teste"));
        assertFalse(modal.contains("Alterar previsão"));
        assertTrue(editor.contains("Horário previsto de saída"));
        assertTrue(editor.contains(">06:15</strong>"));
        assertTrue(editor.contains("data-bs-target=\"#editarPrevisao-" + carroId + "\""));
        assertTrue(editor.contains("js-chegada-viagem"));
        assertTrue(editor.contains("bg-primary-subtle"));
        assertTrue(editor.contains("bg-success-subtle"));
        assertTrue(editor.contains("bg-info-subtle"));
    }

    @Test
    void cartaoDeSeisLugaresMostraTelefoneEEspecificacaoDoPassageiro() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var carroId = UUID.randomUUID();
        var tipo = UUID.randomUUID();
        var passageiro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), tipo, UUID.randomUUID(), LocalTime.of(9, 0), null, false, 0, carroId, List.of());
        var carro = new VeiculoAbertoResponseDto(carroId, data, tipo, "Carro", 6, null,
                LocalTime.of(6, 15), 1, List.of(passageiro));
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(Map.of(passageiro.id(),
                new PassageiroDetalheView("Bia", "", "11987654321", "", "", "Cidade", "Hospital", 0,
                        "Acompanhante", false)));
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var html = mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carroId).param("data", data.toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(html.contains("Telefone: 11987654321"));
        assertTrue(html.contains(" • Acompanhante"));
        assertFalse(html.contains("Observação da pessoa:"));
        assertFalse(html.contains("Observação do agendamento:"));
    }

    @Test
    @WithMockUser(roles = {"AGENDAMENTO", "MOTORISTA"})
    void passageirosMostramObservacoesNosCarrosEVeiculosGrandes() throws Exception {
        var data = LocalDate.of(2034, 2, 1);
        var tipoCarro = UUID.randomUUID();
        var tipoOnibus = UUID.randomUUID();
        var carroId = UUID.randomUUID();
        var onibusId = UUID.randomUUID();
        var passageiroCarro = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                null, tipoCarro, UUID.randomUUID(), LocalTime.NOON, null, false, 0, carroId, List.of(),
                "Operador", "Observação da viagem");
        var passageiroOnibus = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                null, tipoOnibus, UUID.randomUUID(), LocalTime.NOON, null, false, 0, onibusId, List.of(),
                "Operador", "Observação do ônibus");
        var pendente = new AgendamentoResponseDto(UUID.randomUUID(), data, UUID.randomUUID(), UUID.randomUUID(),
                null, tipoCarro, UUID.randomUUID(), LocalTime.NOON, null, false, 0, null, List.of(),
                "Operador", "Observação pendente");
        var carro = new VeiculoAbertoResponseDto(carroId, data, tipoCarro, "Carro", 6, null,
                LocalTime.NOON, 1, List.of(passageiroCarro));
        var onibus = new VeiculoAbertoResponseDto(onibusId, data, tipoOnibus, "Ônibus", 40, null,
                LocalTime.NOON, 1, List.of(passageiroOnibus));
        var opcoes = new OpcoesAgendamento(List.of(), List.of(new TipoVeiculoResponseDto(tipoCarro, "Carro", 4)),
                List.of(), List.of());
        var detalhesPorPassageiro = Map.of(
                passageiroCarro.id(), new PassageiroDetalheView("Ana", "", "", "", "Observação pessoal <teste>",
                        "Cidade", "Destino", 0, "Prioritária", false),
                passageiroOnibus.id(), new PassageiroDetalheView("Bia", "", "", "", "Observação pessoal ônibus",
                        "Cidade", "Destino", 0, "Padrão", false),
                pendente.id(), new PassageiroDetalheView("Caio", "", "", "", "Observação pessoal pendente",
                        "Cidade", "Destino", 0, "Especial", false));
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carro, onibus), List.of(pendente)));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricos(any(), any())).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(detalhes.montar(any(), any())).thenReturn(detalhesPorPassageiro);
        when(detalhes.montarPorAgendamento(anyList(), any())).thenReturn(detalhesPorPassageiro);
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());

        var htmlCarro = mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carroId)
                        .param("data", data.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(htmlCarro.matches("(?s).*<strong[^>]*>Ana</strong>\\s*<span[^>]*> • Prioritária</span>.*"));
        assertTrue(htmlCarro.contains("Observação da pessoa:"));
        assertTrue(htmlCarro.contains("Observação pessoal &lt;teste&gt;"));
        assertTrue(htmlCarro.contains("Observação do agendamento:"));
        assertTrue(htmlCarro.contains("Observação da viagem"));
        assertTrue(htmlCarro.indexOf("Observação pessoal &lt;teste&gt;")
                != htmlCarro.lastIndexOf("Observação pessoal &lt;teste&gt;"));
        var carroQuatro = new VeiculoAbertoResponseDto(carroId, data, tipoCarro, "Carro", 4, null,
                LocalTime.NOON, 1, List.of(passageiroCarro));
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(carroQuatro, onibus), List.of(pendente)));
        mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carroId).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(" • Prioritária")));

        for (String url : List.of("/", "/agendamentos/atualizacao-oob")) {
            mvc.perform(get(url).param("data", data.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Observação pessoal ônibus")))
                    .andExpect(content().string(containsString("Observação do ônibus")));
        }
        for (String url : List.of("/agendamentos/carros", "/agendamentos/carros/pendencias")) {
            mvc.perform(get(url).param("data", data.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(" • Especial")))
                    .andExpect(content().string(containsString("Observação pessoal pendente")))
                    .andExpect(content().string(containsString("Observação pendente")));
        }
    }

    @Test
    void cadaCarroVazioAbreModalVinculadoAoProprioVeiculo() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var primeiro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, tipo,
                "Carro", 4, null, null, 0, List.of());
        var segundo = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, tipo,
                "Carro", 4, null, null, 0, List.of());
        var opcoes = new OpcoesAgendamento(List.of(), List.of(), List.of(), List.of());
        when(api.buscarDia(data)).thenReturn(new AgendaDiaResponseDto(data, List.of(primeiro, segundo), List.of()));
        when(carregador.carregarParaUsuario()).thenReturn(opcoes);
        when(carregador.incluirDestinosHistoricosCancelados(any(), any())).thenReturn(opcoes);
        when(motoristas.atribuicoes(data)).thenReturn(List.of());
        doAnswer(invocacao -> {
            Model model = invocacao.getArgument(0);
            model.addAttribute("listas", List.of());
            model.addAttribute("tiposVeiculo", List.of());
            return null;
        }).when(carregador).adicionarAoModel(any(), any());
        for (var carro : List.of(primeiro, segundo)) {
            mvc.perform(get("/agendamentos/carros").param("data", data.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("data-bs-target=\"#atribuirPassageiroCarroModal-" + carro.id() + "\"")))
                    .andExpect(content().string(matchesPattern("(?s).*id=\"atribuirPassageiroCarroModal-"
                            + carro.id() + "\"(?:(?!</form>).)*name=\"idVeiculo\" value=\"" + carro.id() + "\".*")))
                    .andExpect(content().string(not(containsString("Código: " + carro.id()))))
                    .andExpect(content().string(not(containsString("Código do veículo: " + carro.id()))));
            mvc.perform(get("/agendamentos/carros/veiculos/{id}/cartao", carro.id()).param("data", data.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"carro-" + carro.id() + "\"")))
                    .andExpect(content().string(not(containsString("id=\"carro-"
                            + (carro == primeiro ? segundo.id() : primeiro.id()) + "\""))));
        }
    }

    @Test
    void aberturaDeCarroEnviaCapacidadeRealParaApi() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var tipo = UUID.randomUUID();
        var carro = new VeiculoAbertoResponseDto(UUID.randomUUID(), data, tipo,
                "Carro", 6, null, null, 0, List.of());
        when(tiposVeiculo.buscar(tipo)).thenReturn(new TipoVeiculoResponseDto(tipo, "Carro", 4));
        when(api.abrirVeiculo(any(), any())).thenReturn(carro);
        mvc.perform(post("/agendamentos/carros/veiculos").param("data", data.toString())
                        .param("idTipoVeiculo", tipo.toString()).param("capacidadePassageiros", "6"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("veiculoParaInsercao", carro.id()));
        verify(api).abrirVeiculo(data,
                new AbrirVeiculoRequestDto(tipo, null, null, FinalidadeAberturaVeiculo.AJUSTE, null, 6));
    }

    @Test
    void insercaoManualAtribuiSemSolicitarAviso() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var id = UUID.randomUUID();
        var passageiro = UUID.randomUUID();
        mvc.perform(post("/agendamentos/atribuir-direto").param("data", data.toString())
                        .param("idVeiculo", id.toString()).param("idAgendamento", passageiro.toString())
                        .param("paginaCarros", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamentos/carros?data=" + data + "#carro-" + id))
                .andExpect(flash().attribute("sucesso", "Passageiro inserido no veículo com sucesso."));
        verify(api).atribuir(passageiro, id);
    }

    @Test
    void insercaoManualAtribuiVariosPassageirosEmUmaOperacao() throws Exception {
        var data = LocalDate.of(2026, 12, 1);
        var idVeiculo = UUID.randomUUID();
        var primeiro = UUID.randomUUID();
        var segundo = UUID.randomUUID();
        mvc.perform(post("/agendamentos/atribuir-direto").param("data", data.toString())
                        .param("idVeiculo", idVeiculo.toString())
                        .param("idAgendamentos", primeiro.toString(), segundo.toString())
                        .param("paginaCarros", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamentos/carros?data=" + data + "#carro-" + idVeiculo))
                .andExpect(flash().attribute("sucesso", "2 passageiros inseridos no veículo com sucesso."));
        verify(api).atribuirVarios(List.of(primeiro, segundo), idVeiculo);
    }

    @Test
    void paginaDeErroRetornaParaRaiz() throws Exception {
        mvc.perform(get("/error").accept("text/html")
                        .requestAttr("jakarta.servlet.error.status_code", 404))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("href=\"/\" class=\"btn btn-primary\"")));
    }
}
