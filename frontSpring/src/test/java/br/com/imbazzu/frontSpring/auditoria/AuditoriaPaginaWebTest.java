package br.com.imbazzu.frontSpring.auditoria;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class AuditoriaPaginaWebTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private AuditoriaApi api;

    @Test
    void segueLinkDeProximaPaginaSemFiltros() throws Exception {
        when(api.pesquisar(null, "", null, null, 0)).thenReturn(new AuditoriaApi.Pagina<>(List.of(), 0, 2, 21));
        when(api.pesquisar(null, "", null, null, 1)).thenReturn(new AuditoriaApi.Pagina<>(List.of(), 1, 2, 21));

        var resposta = mvc.perform(get("/auditoria")).andExpect(status().isOk()).andReturn();
        var link = linkProxima(resposta.getResponse().getContentAsString());
        mvc.perform(get(URI.create(link))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 2 de 2")));
        verify(api).pesquisar(null, "", null, null, 1);
    }

    @Test
    void segueLinkPreservandoDatasEFiltrosEExibeIdentificacao() throws Exception {
        var inicio = LocalDate.of(2026, 12, 1);
        var fim = LocalDate.of(2026, 12, 31);
        var evento = new AuditoriaApi.Evento(UUID.randomUUID(), "VIAGEM", UUID.randomUUID(),
                "Motorista selecionado", "motorista", LocalDateTime.of(2026, 12, 1, 10, 0), "Gestor",
                "52998224725", inicio, "Van", "João");
        when(api.pesquisar("VIAGEM", "Ana", inicio, fim, 0))
                .thenReturn(new AuditoriaApi.Pagina<>(List.of(evento), 0, 2, 21));
        when(api.pesquisar("VIAGEM", "Ana", inicio, fim, 1))
                .thenReturn(new AuditoriaApi.Pagina<>(List.of(), 1, 2, 21));

        var resposta = mvc.perform(get("/auditoria").param("entidadeTipo", "VIAGEM").param("usuario", "Ana")
                        .param("inicio", "2026-12-01").param("fim", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CPF: 52998224725")))
                .andExpect(content().string(containsString("Data: 01/12/2026")))
                .andExpect(content().string(containsString("Veículo: Van")))
                .andExpect(content().string(containsString("Motorista: João")))
                .andReturn();
        mvc.perform(get(URI.create(linkProxima(resposta.getResponse().getContentAsString()))))
                .andExpect(status().isOk());
        verify(api).pesquisar("VIAGEM", "Ana", inicio, fim, 1);
    }

    @Test
    void exibeTipoDeVeiculoNoAgendamento() throws Exception {
        var evento = new AuditoriaApi.Evento(UUID.randomUUID(), "AGENDAMENTO", UUID.randomUUID(),
                "Agendamento criado", "registro", LocalDateTime.of(2026, 12, 1, 10, 0), "Gestor",
                "52998224725", LocalDate.of(2026, 12, 5), "Van", null);
        when(api.pesquisar("AGENDAMENTO", "", null, null, 0))
                .thenReturn(new AuditoriaApi.Pagina<>(List.of(evento), 0, 1, 1));

        mvc.perform(get("/auditoria").param("entidadeTipo", "AGENDAMENTO"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CPF: 52998224725")))
                .andExpect(content().string(containsString("Data: 05/12/2026")))
                .andExpect(content().string(containsString("Veículo: Van")));
    }

    private static String linkProxima(String html) {
        var matcher = Pattern.compile("href=\"([^\"]+)\"[^>]*>Próxima</a>").matcher(html);
        assertTrue(matcher.find(), "Link da próxima página não encontrado");
        return matcher.group(1).replace("&amp;", "&");
    }
}
