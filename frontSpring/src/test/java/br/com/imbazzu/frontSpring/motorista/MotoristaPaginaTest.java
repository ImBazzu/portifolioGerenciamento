package br.com.imbazzu.frontSpring.motorista;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.security.test.context.support.WithMockUser;
import br.com.imbazzu.frontSpring.frota.FrotaApi;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class MotoristaPaginaTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private MotoristaApi api;
    @MockitoBean private FrotaApi frota;

    @BeforeEach
    void prepararOpcoesFrota() {
        when(api.opcoesFrota(any(), any(), any())).thenReturn(
                new MotoristaApi.OpcoesFrota(null, UUID.randomUUID(), List.of(), java.util.Map.of()));
    }

    @Test
    void visaoGeralMostraDadosEEstadosNaoInformados() throws Exception {
        var viagem = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.atribuicao(viagem, data)).thenReturn(
                new MotoristaApi.Atribuicao(viagem, UUID.randomUUID(), "Ana", LocalTime.of(6, 15)));
        when(api.opcoesFrota(viagem, data, List.of())).thenReturn(
                new MotoristaApi.OpcoesFrota(veiculo, UUID.randomUUID(),
                        List.of(new MotoristaApi.VeiculoFrota(veiculo, "ABC1234", "Van")), java.util.Map.of()));
        mvc.perform(get("/motoristas/selecionar/{id}/visao-geral", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("06:15")))
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("ABC1234 · Van")));
        when(api.atribuicao(viagem, data)).thenReturn(new MotoristaApi.Atribuicao(viagem, null, null, null));
        when(api.opcoesFrota(viagem, data, List.of())).thenReturn(
                new MotoristaApi.OpcoesFrota(null, UUID.randomUUID(), List.of(), java.util.Map.of()));
        mvc.perform(get("/motoristas/selecionar/{id}/visao-geral", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não informada")))
                .andExpect(content().string(containsString("Não selecionado")))
                .andExpect(content().string(containsString("Não identificado")));
        when(api.opcoesFrota(viagem, data, List.of())).thenReturn(
                new MotoristaApi.OpcoesFrota(veiculo, UUID.randomUUID(), List.of(), java.util.Map.of()));
        mvc.perform(get("/motoristas/selecionar/{id}/visao-geral", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dados indisponíveis")));
    }

    @Test
    void chegadaDeVeiculoMaiorRetornaParaAgendaSemHtmx() throws Exception {
        var viagem = UUID.randomUUID();
        mvc.perform(post("/motoristas/selecionar/{id}/chegada", viagem)
                        .param("data", "2030-01-01").param("carros", "false").param("horarioChegada", "08:15"))
                .andExpect(redirectedUrl("/?data=2030-01-01"));
        verify(api).atualizarChegada(viagem, LocalDate.of(2030, 1, 1), LocalTime.of(8, 15));
    }

    @Test
    void chegadaHtmxAtualizaResumoDaMesmaViagemPorOob() throws Exception {
        var viagem = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.atribuicao(viagem, data)).thenReturn(
                new MotoristaApi.Atribuicao(viagem, null, null, LocalTime.of(8, 20)));

        mvc.perform(post("/motoristas/selecionar/{id}/chegada", viagem)
                        .header("HX-Request", "true").param("data", data.toString())
                        .param("horarioChegada", "08:20"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chegada: 08:20")))
                .andExpect(content().string(containsString("id=\"visao-viagem-" + viagem + "\"")))
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML\"")));
        verify(api).atualizarChegada(viagem, data, LocalTime.of(8, 20));
    }

    @Test
    @WithMockUser(roles = {"MOTORISTA", "GESTAO"})
    void cadastraVeiculoNoContextoDaViagemSemCriarVinculo() throws Exception {
        var viagem = UUID.randomUUID();
        var tipo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.categorias()).thenReturn(List.of());
        when(api.buscar("", null, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(motorista, "Ana", "11987654321", UUID.randomUUID(), "Diurno")), 1, 0));
        when(api.atribuicao(viagem, data)).thenReturn(new MotoristaApi.Atribuicao(null, null, null, null));
        when(api.opcoesFrota(any(), any(), any())).thenReturn(
                new MotoristaApi.OpcoesFrota(null, tipo,
                        List.of(new MotoristaApi.VeiculoFrota(veiculo, "ABC1234", null)), java.util.Map.of()));
        when(frota.criarVeiculo("ABC1234", "12345678901", "Van", true, tipo))
                .thenReturn(new FrotaApi.Veiculo(veiculo, "ABC1234", "12345678901", "Van", true,
                        tipo, "Van", null, List.of()));

        mvc.perform(post("/motoristas/selecionar/{id}/cadastrar-veiculo", viagem)
                        .header("HX-Request", "true").param("data", data.toString())
                        .param("carros", "true").param("modalMotorista", "true")
                        .param("placa", "ABC1234").param("renavam", "12345678901")
                        .param("identificacao", "Van").param("daFrota", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Veículo cadastrado sem vínculo permanente")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*value=\"" + veiculo + "\"\\s+selected=\"selected\".*")));
        verify(frota).criarVeiculo("ABC1234", "12345678901", "Van", true, tipo);
        org.mockito.Mockito.verify(frota, org.mockito.Mockito.never()).vincular(any(), any(), any());
    }

    @Test
    void selecionaPorNomeECategoriaSemPerderFiltroNaPaginacao() throws Exception {
        var categoria = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Noturno")));
        when(api.atribuicao(any(), any())).thenReturn(new MotoristaApi.Atribuicao(null, null, null, null));
        when(api.buscar("Ana", categoria, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(motorista, "Ana", "11987654321", categoria, "Noturno")), 2, 0));
        mvc.perform(get("/motoristas/selecionar/{id}", veiculo).param("data", "2030-01-01")
                .param("carros", "true").param("nome", "Ana").param("categoria", categoria.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Noturno")))
                .andExpect(content().string(containsString("nome=Ana&amp;categoria=" + categoria + "&amp;pagina=1")))
                .andExpect(content().string(containsString(motorista.toString())));
        mvc.perform(post("/motoristas/selecionar/{id}", veiculo).param("data", "2030-01-01")
                .param("carros", "true").param("motoristaId", motorista.toString()))
                .andExpect(redirectedUrl("/agendamentos/carros?data=2030-01-01"));
        verify(api).atribuir(veiculo, motorista);
    }

    @Test
    void selecaoEmModalFuncionaNosDoisContextosComBuscaEPaginacao() throws Exception {
        var categoria = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Noturno")));
        when(api.atribuicao(any(), any())).thenReturn(new MotoristaApi.Atribuicao(null, null, null, null));
        when(api.buscar("Ana", categoria, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(motorista, "Ana", "11987654321", categoria, "Noturno")), 2, 0));
        when(api.buscar("An", categoria, 1)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(motorista, "Ana", "11987654321", categoria, "Noturno")), 2, 1));
        for (boolean carros : List.of(false, true)) {
            mvc.perform(get("/motoristas/selecionar/{id}", veiculo)
                            .header("HX-Request", "true").param("data", "2030-01-01")
                            .param("carros", Boolean.toString(carros))
                            .param("nome", "Ana").param("categoria", categoria.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"selecionarMotoristaModal\"")))
                    .andExpect(content().string(containsString("input changed delay:350ms from:#nomeBusca")))
                    .andExpect(content().string(not(containsString(">Buscar</button>"))))
                    .andExpect(content().string(containsString("carros=" + carros + "&amp;nome=Ana&amp;categoria=" + categoria + "&amp;pagina=1")))
                    .andExpect(content().string(containsString("hx-post=\"/motoristas/selecionar/" + veiculo + "\"")));
            mvc.perform(get("/motoristas/selecionar/{id}", veiculo)
                            .header("HX-Request", "true").param("data", "2030-01-01")
                            .param("carros", Boolean.toString(carros)).param("modalConteudo", "true")
                            .param("nome", "An").param("categoria", categoria.toString()).param("pagina", "1"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"motorista-selecao\"")))
                    .andExpect(content().string(not(containsString("id=\"selecionarMotoristaModal\""))))
                    .andExpect(content().string(containsString("value=\"An\"")));
            mvc.perform(post("/motoristas/selecionar/{id}", veiculo)
                            .header("HX-Request", "true").param("data", "2030-01-01")
                            .param("carros", Boolean.toString(carros)).param("motoristaId", motorista.toString()))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("HX-Trigger", containsString(veiculo.toString())));
        }

        mvc.perform(get("/motoristas/selecionar/{id}", veiculo).header("HX-Request", "true")
                        .param("data", "2030-01-01").param("paginaSelecao", "true")
                        .param("modalConteudo", "true").param("nome", "Ana").param("categoria", categoria.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"paginaSelecao\" value=\"true\"")))
                .andExpect(content().string(not(containsString("id=\"selecionarMotoristaModal\""))));
    }

    @Test
    void exibeEAtualizaHorarioDeChegadaDaViagem() throws Exception {
        var categoria = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Noturno")));
        when(api.buscar("", null, 0)).thenReturn(new MotoristaApi.Pagina(List.of(
                new MotoristaApi.Motorista(motorista, "Ana", "11987654321", categoria, "Noturno")), 1, 0));
        when(api.atribuicao(veiculo, LocalDate.of(2030, 1, 1))).thenReturn(
                new MotoristaApi.Atribuicao(veiculo, motorista, "Ana", LocalTime.of(6, 15)));

        mvc.perform(get("/motoristas/selecionar/{id}", veiculo).param("data", "2030-01-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"06:15\"")))
                .andExpect(content().string(containsString("Chegada registrada")))
                .andExpect(content().string(containsString("Salvar chegada")));
        mvc.perform(post("/motoristas/selecionar/{id}", veiculo).param("data", "2030-01-01")
                .param("motoristaId", motorista.toString()).param("horarioChegada", "06:45"))
                .andExpect(redirectedUrl("/?data=2030-01-01"));
        verify(api).atribuir(veiculo, motorista, LocalTime.of(6, 45));
        mvc.perform(post("/motoristas/selecionar/{id}", veiculo).param("data", "2030-01-01")
                .param("horarioChegada", "07:15"))
                .andExpect(redirectedUrl("/?data=2030-01-01"));
        verify(api).atribuir(veiculo, null, LocalTime.of(7, 15));
    }

    @Test
    void atribuiVeiculoSemMotoristaERegistraChegada() throws Exception {
        var viagem = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.categorias()).thenReturn(List.of());
        when(api.buscar("", null, 0)).thenReturn(new MotoristaApi.Pagina(List.of(), 0, 0));
        when(api.atribuicao(viagem, data)).thenReturn(new MotoristaApi.Atribuicao(viagem, null, null, null));
        when(api.opcoesFrota(any(), any(), any())).thenReturn(new MotoristaApi.OpcoesFrota(veiculo, UUID.randomUUID(),
                List.of(new MotoristaApi.VeiculoFrota(veiculo, "ABC1234", null)), java.util.Map.of()));
        mvc.perform(get("/motoristas/selecionar/{id}", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"veiculoAtualViagem\"")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*value=\"" + veiculo + "\"\\s+selected=\"selected\".*")));
        mvc.perform(post("/motoristas/selecionar/{id}/viagem", viagem)
                        .param("data", data.toString()).param("veiculoFrotaId", veiculo.toString())
                        .param("horarioChegada", "07:15"))
                .andExpect(redirectedUrl("/?data=2030-01-01"));
        verify(api).atribuirViagem(viagem, null, veiculo, LocalTime.of(7, 15));
    }

    @Test
    void resumoEBuscaDaViagemExibemSelecaoEVeiculoSugerido() throws Exception {
        var viagem = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.atribuicao(viagem, data)).thenReturn(
                new MotoristaApi.Atribuicao(viagem, motorista, "Ana", LocalTime.of(7, 15)));
        when(api.buscar("Ana", null, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(motorista, "Ana", "123", UUID.randomUUID(), "Diurno")), 1, 0));
        when(api.opcoesFrota(any(), any(), any())).thenReturn(new MotoristaApi.OpcoesFrota(veiculo, UUID.randomUUID(),
                List.of(new MotoristaApi.VeiculoFrota(veiculo, "ABC1234", null)), java.util.Map.of(motorista, veiculo)));
        mvc.perform(get("/motoristas/selecionar/{id}/resumo", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Motorista: Ana")))
                .andExpect(content().string(containsString("Veículo: ABC1234")))
                .andExpect(content().string(containsString("aria-label=\"Consultar motoristas\"")))
                .andExpect(content().string(containsString("aria-label=\"Consultar veículos\"")))
                .andExpect(content().string(containsString("hx-get=\"/motoristas/selecionar/" + viagem + "/catalogo?data=" + data + "\"")))
                .andExpect(content().string(containsString("hx-trigger=\"abrir-catalogo\"")))
                .andExpect(content().string(not(containsString("Alterar chegada"))));
        mvc.perform(get("/motoristas/selecionar/{id}/chegada", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chegada: 07:15")))
                .andExpect(content().string(containsString("data-viagem-id=\"" + viagem + "\"")))
                .andExpect(content().string(containsString("data-horario-chegada=\"07:15\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#editarChegada-" + viagem + "\"")));
        mvc.perform(post("/motoristas/selecionar/{id}/chegada", viagem).param("data", data.toString())
                        .param("horarioChegada", "08:20").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"visao-viagem-" + viagem + "\"")))
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML\"")))
                .andExpect(content().string(containsString("Chegada: 07:15")));
        verify(api).atualizarChegada(viagem, data, LocalTime.of(8, 20));
        mvc.perform(post("/motoristas/selecionar/{id}/motorista-veiculo", viagem).param("data", data.toString())
                        .param("motoristaId", motorista.toString()).param("veiculoFrotaId", veiculo.toString())
                        .header("HX-Request", "true"))
                .andExpect(status().isNoContent());
        verify(api).atualizarMotoristaVeiculo(viagem, motorista, veiculo);
        mvc.perform(get("/motoristas/selecionar/{id}/catalogo", viagem)
                        .param("data", data.toString()).param("nome", "Ana"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-veiculo=\"" + veiculo + "\"")))
                .andExpect(content().string(not(containsString("Horário de chegada"))));
        mvc.perform(get("/motoristas/selecionar/{id}/buscar", viagem)
                        .param("data", data.toString()).param("nome", "Ana"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-id=\"" + motorista + "\"")))
                .andExpect(content().string(containsString("data-veiculo=\"" + veiculo + "\"")))
                .andExpect(content().string(containsString("Ana · Diurno")));
        mvc.perform(get("/motoristas/selecionar/{id}/buscar", viagem)
                        .param("data", data.toString()).param("nome", " "))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("js-opcao-motorista-viagem"))));
    }

    @Test
    @WithMockUser(roles = {"MOTORISTA", "GESTAO"})
    void catalogosPermitemRemoverCadaSelecaoSemCadastroDeVeiculo() throws Exception {
        var viagem = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        var veiculo = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.atribuicao(viagem, data)).thenReturn(new MotoristaApi.Atribuicao(viagem, motorista, "Ana"));
        when(api.opcoesFrota(any(), any(), any())).thenReturn(new MotoristaApi.OpcoesFrota(veiculo, UUID.randomUUID(),
                List.of(new MotoristaApi.VeiculoFrota(veiculo, "ABC1234", null)), java.util.Map.of()));

        mvc.perform(get("/motoristas/selecionar/{id}/resumo", viagem).param("data", data.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("js-remover-motorista-viagem")))
                .andExpect(content().string(containsString("js-remover-veiculo-viagem")))
                .andExpect(content().string(containsString("Confirme a alteração ao salvar a viagem.")))
                .andExpect(content().string(not(containsString("Cadastrar veículo para esta viagem"))));
        mvc.perform(post("/motoristas/selecionar/{id}/motorista-veiculo", viagem)
                        .param("data", data.toString()).param("veiculoFrotaId", veiculo.toString()))
                .andExpect(status().is3xxRedirection());
        verify(api).atualizarMotoristaVeiculo(viagem, null, veiculo);
        mvc.perform(post("/motoristas/selecionar/{id}/motorista-veiculo", viagem)
                        .param("data", data.toString()).param("motoristaId", motorista.toString()))
                .andExpect(status().is3xxRedirection());
        verify(api).atualizarMotoristaVeiculo(viagem, motorista, null);
    }

    @Test
    void selecaoUnificadaPreservaRetornoDaAgendaDeVeiculosMaiores() throws Exception {
        var viagem = UUID.randomUUID();
        var data = LocalDate.of(2030, 1, 1);
        when(api.atribuicao(viagem, data)).thenReturn(new MotoristaApi.Atribuicao(viagem, null, null, null));

        mvc.perform(get("/motoristas/selecionar/{id}/resumo", viagem)
                        .param("data", data.toString()).param("carros", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"carros\" value=\"false\"")));

        mvc.perform(post("/motoristas/selecionar/{id}/motorista-veiculo", viagem)
                        .param("data", data.toString()).param("carros", "false")
                        .header("HX-Request", "true"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/motoristas/selecionar/{id}/motorista-veiculo", viagem)
                        .param("data", data.toString()).param("carros", "false"))
                .andExpect(redirectedUrl("/?data=2030-01-01"));
    }

    @Test
    void renderizaCadastroECategorias() throws Exception {
        var categoria = UUID.randomUUID();
        var motorista = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Diurno")));
        when(api.buscar("", null, 0)).thenReturn(new MotoristaApi.Pagina(List.of(
                new MotoristaApi.Motorista(motorista, "Carlos", "11987654321", categoria, "Diurno")), 1, 0));
        var html = mvc.perform(get("/motoristas").flashAttr("novoNome", "Ana")
                        .flashAttr("novoTelefone", "123").flashAttr("novaCategoria", categoria)
                        .flashAttr("categoriaNova", "Noturno"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Carlos")))
                .andExpect(content().string(containsString("data-bs-target=\"#categoriasModal\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#novoMotoristaModal\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#detalhesMotorista-" + motorista + "\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#editarMotorista-" + motorista + "\"")))
                .andExpect(content().string(containsString("input changed delay:350ms from:#filtroNome, change from:#filtroCategoria")))
                .andExpect(content().string(containsString("hx-select=\"#resultadoMotoristas\"")))
                .andExpect(content().string(not(containsString(">Buscar</button>"))))
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.indexOf("id=\"categoriasModal\"") < html.indexOf("id=\"categoriaNova\""));
        assertTrue(html.indexOf("id=\"novoMotoristaModal\"") < html.indexOf("id=\"novoNome\""));
        assertTrue(html.indexOf("id=\"editarMotorista-" + motorista + "\"") < html.indexOf("id=\"nome-" + motorista + "\""));
        String tabela = html.substring(html.indexOf("<table class=\"table table-hover"), html.indexOf("</table>"));
        assertFalse(tabela.contains("<details"));
        assertTrue(tabela.contains("data-bs-target=\"#detalhesMotorista-" + motorista + "\""));
        assertFalse(tabela.contains("data-bs-target=\"#editarMotorista-"));
        assertFalse(tabela.contains("/situacao/"));
        String detalhes = html.substring(html.indexOf("id=\"detalhesMotorista-" + motorista + "\""),
                html.indexOf("id=\"editarMotorista-" + motorista + "\""));
        assertTrue(detalhes.contains("data-bs-target=\"#editarMotorista-" + motorista + "\""));
        assertTrue(detalhes.contains("/motoristas/" + motorista + "/situacao/arquivar"));
        assertTrue(detalhes.contains("/motoristas/" + motorista + "/situacao/excluir"));
        assertTrue(html.contains("value=\"Noturno\""));
        assertTrue(html.contains("value=\"Ana\""));
        assertTrue(html.contains("value=\"123\""));
        assertTrue(html.contains("value=\"" + categoria + "\" selected=\"selected\""));
    }

    @Test
    void buscaAutomaticaMantemFiltrosEExibeResultadoAtualizado() throws Exception {
        var categoria = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Noturno")));
        when(api.buscar("Ana", categoria, true, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(UUID.randomUUID(), "Ana", "123", categoria, "Noturno")), 1, 0));
        mvc.perform(get("/motoristas").header("HX-Request", "true")
                        .param("nome", "Ana").param("categoria", categoria.toString()).param("arquivados", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"resultadoMotoristas\"")))
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("Motoristas arquivados")));
        verify(api).buscar("Ana", categoria, true, 0);
    }

    @Test
    void paginacaoMantemFiltrosEExibeJanelaLimitada() throws Exception {
        var categoria = UUID.randomUUID();
        when(api.buscar("Ana & João", categoria, true, 3))
                .thenReturn(new MotoristaApi.Pagina(List.of(), 100, 3));
        mvc.perform(get("/motoristas").param("nome", "Ana & João")
                        .param("categoria", categoria.toString()).param("arquivados", "true").param("pagina", "3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 4 de 100")))
                .andExpect(content().string(containsString("nome=Ana%20%26%20Jo%C3%A3o&amp;categoria=" + categoria + "&amp;arquivados=true&amp;pagina=99")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(not(containsString("pagina=50"))));
    }

    @Test
    void mantemDadosDoNovoMotoristaQuandoApiRejeitaTelefone() throws Exception {
        var categoria = UUID.randomUUID();
        doThrow(HttpClientErrorException.create(HttpStatus.UNPROCESSABLE_ENTITY, "erro",
                org.springframework.http.HttpHeaders.EMPTY, "{\"mensagem\":\"Telefone inválido\"}".getBytes(), null))
                .when(api).salvar(null, "Ana", "123", categoria);
        mvc.perform(post("/motoristas").param("nome", "Ana").param("telefone", "123")
                .param("categoriaId", categoria.toString()))
                .andExpect(redirectedUrl("/motoristas"))
                .andExpect(flash().attribute("erro", "Telefone inválido"))
                .andExpect(flash().attribute("novoNome", "Ana"))
                .andExpect(flash().attribute("novoTelefone", "123"))
                .andExpect(flash().attribute("novaCategoria", categoria));
    }

    @Test
    void semCategoriaOrientaCadastroEImpedeCriarMotorista() throws Exception {
        when(api.categorias()).thenReturn(List.of());
        when(api.buscar("", null, 0)).thenReturn(new MotoristaApi.Pagina(List.of(), 0, 0));
        mvc.perform(get("/motoristas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cadastre uma categoria antes de cadastrar motoristas.")))
                .andExpect(content().string(containsString("data-bs-target=\"#novoMotoristaModal\" disabled=\"disabled\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#categoriasModal\"")));
    }

    @Test
    void exibeArquivadosEEncaminhaOperacoes() throws Exception {
        var id = UUID.randomUUID();
        var categoria = UUID.randomUUID();
        when(api.categorias()).thenReturn(List.of());
        when(api.categoriasArquivadas()).thenReturn(List.of(new MotoristaApi.Categoria(categoria, "Noturno")));
        when(api.buscar("", null, true, 0)).thenReturn(new MotoristaApi.Pagina(
                List.of(new MotoristaApi.Motorista(id, "Ana", "11987654321", categoria, "Noturno")), 1, 0));
        mvc.perform(get("/motoristas").param("arquivados", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Motoristas arquivados")))
                .andExpect(content().string(containsString("data-bs-target=\"#detalhesMotorista-" + id + "\"")))
                .andExpect(content().string(not(containsString("id=\"editarMotorista-" + id + "\""))))
                .andExpect(content().string(containsString("Reativar")))
                .andExpect(content().string(containsString("/motoristas/" + id + "/situacao/excluir")));
        mvc.perform(post("/motoristas/{id}/situacao/reativar", id).param("arquivados", "true"))
                .andExpect(redirectedUrl("/motoristas?arquivados=true"));
        verify(api).alterarSituacao(id, false, "reativar");
        mvc.perform(post("/motoristas/categorias/{id}/situacao/excluir", categoria))
                .andExpect(redirectedUrl("/motoristas"));
        verify(api).alterarSituacao(categoria, true, "excluir");
    }
}
