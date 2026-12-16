package br.com.imbazzu.frontSpring.relatorio.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class InvestigacaoPaginaTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private InvestigacaoApi api;

    @Test
    void investigaPessoaArquivadaComFiltrosEPaginacao() throws Exception {
        var id = UUID.randomUUID();
        var pessoa = new InvestigacaoApi.Pessoa(id, "Ana", "123", "11987654321", "Padrão", LocalDate.of(2030, 1, 1));
        var filtro = new InvestigacaoApi.Filtros(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 31), "São Paulo", "Hospital");
        var agendamento = new InvestigacaoApi.Agendamento(UUID.randomUUID(), LocalDate.of(2030, 1, 15),
                LocalTime.of(9, 0), "São Paulo", "Hospital", "Consulta", "Van", null, null, null, 2, true, null);
        when(api.pessoas("Ana", 0)).thenReturn(new InvestigacaoApi.Pagina<>(List.of(pessoa), 21, 2, 0));
        when(api.pessoa(id, filtro, "PENDENTE", 0)).thenReturn(new InvestigacaoApi.PessoaDetalhe(pessoa,
                new InvestigacaoApi.Pagina<>(List.of(agendamento), 41, 3, 0)));
        mvc.perform(get("/relatorios/investigacao/pessoas").param("nome", "Ana").param("pessoa", id.toString())
                        .param("inicio", "2030-01-01").param("fim", "2030-01-31")
                        .param("cidade", "São Paulo").param("destino", "Hospital").param("situacao", "PENDENTE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Histórico: Ana")))
                .andExpect(content().string(containsString("Arquivada")))
                .andExpect(content().string(containsString("41 agendamento(s) no filtro")))
                .andExpect(content().string(containsString("Sem veículo atribuído")))
                .andExpect(content().string(containsString("Autor desconhecido")))
                .andExpect(content().string(containsString("id=\"graficoInvestigacaoPessoa\"")))
                .andExpect(content().string(containsString("cidade=S%C3%A3o%20Paulo")))
                .andExpect(content().string(containsString("situacao=PENDENTE&amp;pagina=2")));
        verify(api).pessoa(id, filtro, "PENDENTE", 0);
    }

    @Test
    void mostraMotoristasVeiculosEPassageirosComFiltrosPreservados() throws Exception {
        var id = UUID.randomUUID();
        var filtro = new InvestigacaoApi.Filtros(LocalDate.of(2030, 1, 1), null, "Cidade", "");
        var motorista = new InvestigacaoApi.Motorista(id, "Ana", "Noturno", 21, 2, 1);
        var passageiro = new InvestigacaoApi.Passageiro("Beatriz", "Cidade", "Hospital", LocalTime.of(9, 0), 1,
                "Padrão", "Cadastro <especial>", "Viagem particular");
        var semObservacoes = new InvestigacaoApi.Passageiro("Carlos", "Cidade", "Hospital", LocalTime.of(10, 0), 0,
                "Outra", null, " ");
        var veiculo = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 3), "Ana", "Noturno",
                "Van", null, LocalTime.of(7, 0), true, List.of(passageiro, semObservacoes));
        var resultado = new InvestigacaoApi.Motoristas(new InvestigacaoApi.Resumo(1, 21, 2, 1),
                new InvestigacaoApi.Pagina<>(List.of(motorista), 1, 1, 0),
                new InvestigacaoApi.Pagina<>(List.of(veiculo), 21, 2, 0), null,
                List.of(new InvestigacaoApi.ViagensPorCidade("Cidade", "SP", 1)));
        when(api.motoristas("Ana", null, "Noturno", filtro, 0, 0, 0)).thenReturn(resultado);
        mvc.perform(get("/relatorios/investigacao/motoristas").param("nome", "Ana").param("categoria", "Noturno")
                        .param("inicio", "2030-01-01").param("cidade", "Cidade"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>21</strong> veículos atribuídos")))
                .andExpect(content().string(containsString("<span>Beatriz</span><span> • Padrão</span>")))
                .andExpect(content().string(containsString("Observação da pessoa:")))
                .andExpect(content().string(containsString("Cadastro &lt;especial&gt;")))
                .andExpect(content().string(containsString("Observação do agendamento:")))
                .andExpect(content().string(containsString("Viagem particular")))
                .andExpect(content().string(not(containsString("Cadastro <especial>"))))
                .andExpect(content().string(containsString("07:00")))
                .andExpect(content().string(containsString("id=\"graficoInvestigacaoMotoristas\"")))
                .andExpect(content().string(containsString("Viagens por cidade — visão geral")))
                .andExpect(content().string(containsString("Cidade - SP")))
                .andExpect(content().string(containsString("(calculada)")))
                .andExpect(content().string(containsString("motorista=" + id)))
                .andExpect(content().string(containsString("categoria=Noturno")))
                .andExpect(content().string(containsString("Visualizar histórico em PDF")))
                .andExpect(content().string(containsString("formaction=\"/relatorios/investigacao/motoristas/pdf\" formtarget=\"_blank\"")))
                .andExpect(content().string(containsString("pagina=1")));
    }

    @Test
    void mostraContagemPorCidadeDoMotoristaSelecionado() throws Exception {
        var id = UUID.randomUUID();
        var filtro = new InvestigacaoApi.Filtros(null, null, "", "");
        var cidades = new InvestigacaoApi.Pagina<>(List.of(
                new InvestigacaoApi.Cidade("Carro", "Aracaju-SE", 2),
                new InvestigacaoApi.Cidade("Ônibus", "Aracaju-SE / Itabaiana-SE", 1)), 2, 1, 0);
        var viagensPorCidade = List.of(new InvestigacaoApi.ViagensPorCidade("Aracaju", "SE", 2),
                new InvestigacaoApi.ViagensPorCidade("Itabaiana", "SE", 1));
        var resultado = new InvestigacaoApi.Motoristas(new InvestigacaoApi.Resumo(1, 1, 3, 2),
                new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0),
                new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0), cidades, viagensPorCidade);
        when(api.motoristas("", id, "", filtro, 0, 0, 0)).thenReturn(resultado);
        mvc.perform(get("/relatorios/investigacao/motoristas").param("motorista", id.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>2</strong> cidades distintas")))
                .andExpect(content().string(containsString("Viagens atribuídas por cidade")))
                .andExpect(content().string(containsString("Aracaju - SE")))
                .andExpect(content().string(containsString("data-grafico-valor=\"2\"")))
                .andExpect(content().string(containsString("<th>Veículo</th><th>Cidade</th><th>Veículos</th>")))
                .andExpect(content().string(containsString("Aracaju-SE / Itabaiana-SE")))
                .andExpect(content().string(containsString("name=\"motorista\" value=\"" + id + "\"")))
                .andExpect(content().string(containsString("formaction=\"/relatorios/investigacao/motoristas/pdf\" formtarget=\"_blank\"")))
                .andExpect(content().string(containsString("Ônibus")));
    }

    @Test
    void pdfGeralUsaFiltrosEIncluiVeiculosDeTodasAsPaginas() throws Exception {
        var filtro = new InvestigacaoApi.Filtros(LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 31), "Cidade", "Hospital");
        var motorista = new InvestigacaoApi.Motorista(UUID.randomUUID(), "Ana", "Noturno", 2, 0, 0);
        var primeiro = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 3),
                "Ana", "Noturno", "Van", "ABC-1234", null, false, List.of());
        var segundo = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 2),
                "Bia", "Noturno", "Carro", "DEF-5678", null, false, List.of());
        var resumo = new InvestigacaoApi.Resumo(2, 2, 0, 0);
        var motoristas = new InvestigacaoApi.Pagina<>(List.of(motorista), 2, 1, 0);
        var rotasPrimeira = new InvestigacaoApi.Pagina<>(List.of(new InvestigacaoApi.Cidade("Van", "Cidade-SP", 2)), 2, 2, 0);
        var rotasSegunda = new InvestigacaoApi.Pagina<>(List.of(new InvestigacaoApi.Cidade("Carro", "Outra-SP", 1)), 2, 2, 1);
        when(api.motoristas("", null, "Noturno", filtro, 0, 0, 0, true)).thenReturn(
                new InvestigacaoApi.Motoristas(resumo, motoristas, new InvestigacaoApi.Pagina<>(List.of(primeiro), 2, 2, 0), rotasPrimeira, List.of()));
        when(api.motoristas("", null, "Noturno", filtro, 1, 0, 0, true)).thenReturn(
                new InvestigacaoApi.Motoristas(resumo, motoristas, new InvestigacaoApi.Pagina<>(List.of(segundo), 2, 2, 1), rotasPrimeira, List.of()));
        when(api.motoristas("", null, "Noturno", filtro, 0, 0, 1, true)).thenReturn(
                new InvestigacaoApi.Motoristas(resumo, motoristas, new InvestigacaoApi.Pagina<>(List.of(primeiro), 2, 2, 0), rotasSegunda, List.of()));

        var resposta = mvc.perform(get("/relatorios/investigacao/motoristas/pdf")
                        .param("categoria", "Noturno").param("inicio", "2030-01-01").param("fim", "2030-01-31")
                        .param("cidade", "Cidade").param("destino", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"historico-motoristas.pdf\""))
                .andReturn();
        var reader = new PdfReader(resposta.getResponse().getContentAsByteArray());
        var extrator = new PdfTextExtractor(reader);
        var texto = new StringBuilder();
        for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
            texto.append(extrator.getTextFromPage(pagina));
        }
        reader.close();
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("Todos os motoristas"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("ABC-1234"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("DEF-5678"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("Noturno"));
        var primeiraPagina = extrairPagina(resposta.getResponse().getContentAsByteArray(), 1);
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("ROTAS POR VEÍCULO"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("Cidade-SP"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("Outra-SP"));
        verify(api).motoristas("", null, "Noturno", filtro, 1, 0, 0, true);
        verify(api).motoristas("", null, "Noturno", filtro, 0, 0, 1, true);
    }

    @Test
    void pdfGeralSemRotasExibeMensagem() throws Exception {
        var filtro = new InvestigacaoApi.Filtros(null, null, "", "");
        var resultado = new InvestigacaoApi.Motoristas(new InvestigacaoApi.Resumo(0, 0, 0, 0),
                new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0),
                new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0),
                new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0), List.of());
        when(api.motoristas("", null, "", filtro, 0, 0, 0, true)).thenReturn(resultado);
        var resposta = mvc.perform(get("/relatorios/investigacao/motoristas/pdf"))
                .andExpect(status().isOk()).andReturn();
        var primeiraPagina = extrairPagina(resposta.getResponse().getContentAsByteArray(), 1);
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("ROTAS POR VEÍCULO"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("Nenhuma rota encontrada"));
    }

    @Test
    void pdfDoMotoristaIncluiTodasAsPaginasDeVeiculosEPercursos() throws Exception {
        var id = UUID.randomUUID();
        var filtro = new InvestigacaoApi.Filtros(LocalDate.of(2030, 1, 1), null, "Cidade", "Hospital");
        var motorista = new InvestigacaoApi.Motorista(id, "Ana", "Noturno", 21, 2, 1);
        var passageiro = new InvestigacaoApi.Passageiro("Beatriz", "Cidade", "Hospital", LocalTime.of(9, 0), 0,
                "Padrão", "Observação cadastral", "Observação da viagem");
        var veiculoPrimeiraPagina = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 3),
                "Ana", "Noturno", "Van", "ABC-1234", LocalTime.of(7, 0), false, List.of(passageiro));
        var veiculoPaginaSeguinte = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 2),
                "Ana", "Noturno", "Carro", "DEF-5678", LocalTime.of(8, 0), false, List.of());
        var rotaPrimeiraPagina = new InvestigacaoApi.Cidade("Van", "Cidade-SP", 2);
        var rotaPaginaSeguinte = new InvestigacaoApi.Cidade("Carro", "Itabaiana-SE", 1);
        when(api.motoristas("Ana", id, "Noturno", filtro, 0, 0, 0, true))
                .thenReturn(relatorioMotorista(motorista, veiculoPrimeiraPagina, rotaPrimeiraPagina, 2, 2));
        when(api.motoristas("Ana", id, "Noturno", filtro, 1, 0, 0, true))
                .thenReturn(relatorioMotorista(motorista, veiculoPaginaSeguinte, null, 2, 2));
        when(api.motoristas("Ana", id, "Noturno", filtro, 0, 0, 1, true))
                .thenReturn(relatorioMotorista(motorista, null, rotaPaginaSeguinte, 2, 2));

        var resposta = mvc.perform(get("/relatorios/investigacao/motoristas/pdf")
                        .param("motorista", id.toString()).param("nome", "Ana").param("categoria", "Noturno")
                        .param("inicio", "2030-01-01").param("cidade", "Cidade").param("destino", "Hospital"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "inline; filename=\"historico-motorista-" + id + ".pdf\""))
                .andReturn();

        var reader = new PdfReader(resposta.getResponse().getContentAsByteArray());
        var extrator = new PdfTextExtractor(reader);
        var texto = new StringBuilder();
        for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
            texto.append(extrator.getTextFromPage(pagina));
        }
        reader.close();
        var primeiraPagina = extrairPagina(resposta.getResponse().getContentAsByteArray(), 1);
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("ROTAS POR VEÍCULO"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("Cidade-SP"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.indexOf("ROTAS POR VEÍCULO")
                < primeiraPagina.indexOf("VEÍCULOS E PASSAGEIROS"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("VEÍCULOS E PASSAGEIROS"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("Beatriz • Padrão"));
        var textoNormalizado = texto.toString().replaceAll("\\s+", " ");
        org.junit.jupiter.api.Assertions.assertTrue(textoNormalizado.contains("Observação da pessoa: Observação cadastral"), textoNormalizado);
        org.junit.jupiter.api.Assertions.assertTrue(textoNormalizado.contains("Observação do agendamento: Observação da viagem"), textoNormalizado);
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("DEF-5678"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("ROTAS POR VEÍCULO"));
        org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("Itabaiana-SE"));
        verify(api).motoristas("Ana", id, "Noturno", filtro, 1, 0, 0, true);
        verify(api).motoristas("Ana", id, "Noturno", filtro, 0, 0, 1, true);
    }

    @Test
    void pdfComMuitasRotasComecaNaPrimeiraPaginaEContinuaAntesDosDetalhes() throws Exception {
        var rotas = java.util.stream.IntStream.range(0, 80)
                .mapToObj(i -> new InvestigacaoApi.Cidade("Van", "Cidade-" + i, 1))
                .toList();
        var veiculo = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 3),
                "Ana", "Noturno", "Van", "ABC-1234", null, false, List.of());
        var pdf = InvestigacaoMotoristaPdf.gerar("Ana", "", "",
                new InvestigacaoApi.Filtros(null, null, "", ""), List.of(veiculo), rotas);
        var reader = new PdfReader(pdf);
        try {
            var extrator = new PdfTextExtractor(reader);
            org.junit.jupiter.api.Assertions.assertTrue(reader.getNumberOfPages() > 1);
            var primeira = extrator.getTextFromPage(1);
            org.junit.jupiter.api.Assertions.assertTrue(primeira.contains("ROTAS POR VEÍCULO"));
            org.junit.jupiter.api.Assertions.assertTrue(primeira.contains("Cidade-0"));
            var todoTexto = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                todoTexto.append(extrator.getTextFromPage(pagina));
            }
            org.junit.jupiter.api.Assertions.assertTrue(todoTexto.toString().contains("Cidade-79"));
            org.junit.jupiter.api.Assertions.assertTrue(todoTexto.indexOf("Cidade-79")
                    < todoTexto.indexOf("VEÍCULOS E PASSAGEIROS"));
        } finally {
            reader.close();
        }
    }

    @Test
    void pdfPreservaObservacaoDeAgendamentoLongaEntrePaginas() throws Exception {
        var observacao = "Observação extensa da viagem. ".repeat(600) + " FIM-DA-OBSERVACAO";
        var passageiro = new InvestigacaoApi.Passageiro("Beatriz", "Cidade", "Hospital", LocalTime.NOON, 0,
                "Padrão", null, observacao);
        var veiculo = new InvestigacaoApi.Veiculo(UUID.randomUUID(), LocalDate.of(2030, 1, 3),
                "Ana", "Noturno", "Van", null, null, false, List.of(passageiro));
        var pdf = InvestigacaoMotoristaPdf.gerar("Ana", "", "",
                new InvestigacaoApi.Filtros(null, null, "", ""), List.of(veiculo), null);
        var reader = new PdfReader(pdf);
        try {
            var extrator = new PdfTextExtractor(reader);
            var texto = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                texto.append(extrator.getTextFromPage(pagina));
            }
            org.junit.jupiter.api.Assertions.assertTrue(reader.getNumberOfPages() > 1);
            org.junit.jupiter.api.Assertions.assertTrue(texto.toString().contains("FIM-DA-OBSERVACAO"));
            org.junit.jupiter.api.Assertions.assertFalse(texto.toString().contains("Observação da pessoa:"));
        } finally {
            reader.close();
        }
    }

    @Test
    void pdfSemRotasMostraAvisoNaPrimeiraPagina() throws Exception {
        var pdf = InvestigacaoMotoristaPdf.gerar("Ana", "", "",
                new InvestigacaoApi.Filtros(null, null, "", ""), List.of(), List.of());
        var primeiraPagina = extrairPagina(pdf, 1);
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("ROTAS POR VEÍCULO"));
        org.junit.jupiter.api.Assertions.assertTrue(primeiraPagina.contains("Nenhuma rota encontrada"));
    }

    private static InvestigacaoApi.Motoristas relatorioMotorista(InvestigacaoApi.Motorista motorista,
            InvestigacaoApi.Veiculo veiculo, InvestigacaoApi.Cidade rota, int paginasVeiculos, int paginasRotas) {
        var veiculos = veiculo == null ? List.<InvestigacaoApi.Veiculo>of() : List.of(veiculo);
        var rotas = rota == null ? List.<InvestigacaoApi.Cidade>of() : List.of(rota);
        return new InvestigacaoApi.Motoristas(new InvestigacaoApi.Resumo(1, 21, 2, 1),
                new InvestigacaoApi.Pagina<>(List.of(motorista), 1, 1, 0),
                new InvestigacaoApi.Pagina<>(veiculos, 21, paginasVeiculos, 0),
                new InvestigacaoApi.Pagina<>(rotas, 21, paginasRotas, 0), List.of());
    }

    private static String extrairPagina(byte[] pdf, int pagina) throws Exception {
        var reader = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(pagina);
        } finally {
            reader.close();
        }
    }

    @Test
    void dataInvertidaMostraErroSemConsultarApi() throws Exception {
        mvc.perform(get("/relatorios/investigacao/motoristas")
                        .param("inicio", "2030-02-01").param("fim", "2030-01-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A data inicial não pode ser posterior à data final.")));
        verifyNoInteractions(api);
    }

    @Test
    void pdfComDataInvertidaNaoConsultaApi() throws Exception {
        mvc.perform(get("/relatorios/investigacao/motoristas/pdf")
                        .param("inicio", "2030-02-01").param("fim", "2030-01-01"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(api);
    }
}
