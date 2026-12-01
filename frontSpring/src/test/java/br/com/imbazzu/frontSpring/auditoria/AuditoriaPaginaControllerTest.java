package br.com.imbazzu.frontSpring.auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ConcurrentModel;

class AuditoriaPaginaControllerTest {

    @Test
    void exibeHistoricoComFiltrosAplicados() {
        var api = mock(AuditoriaApi.class);
        var resultado = new AuditoriaApi.Pagina(List.of(), 0, 0, 0);
        var inicio = LocalDate.of(2026, 12, 1);
        var fim = LocalDate.of(2026, 12, 3);
        when(api.pesquisar("VIAGEM", "Ana", inicio, fim, 0)).thenReturn(resultado);
        var controller = new AuditoriaPaginaController(api);
        var model = new ConcurrentModel();

        var view = controller.inicio("VIAGEM", "Ana", inicio, fim, 0, model);

        assertEquals("auditoria/inicio", view);
        assertEquals(resultado, model.getAttribute("resultado"));
        assertEquals("VIAGEM", model.getAttribute("entidadeTipo"));
        verify(api).pesquisar("VIAGEM", "Ana", inicio, fim, 0);
    }
}
