package br.com.imbazzu.frontSpring.usuario;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.HttpClientErrorException;
import br.com.imbazzu.frontSpring.autenticacao.core.exception.RefreshTokenInvalidoException;
import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.SessionAuthPorta;
import br.com.imbazzu.frontSpring.prioridade.PrioridadeApi;
import br.com.imbazzu.frontSpring.localidade.core.dto.DestinoRequestDto;
import br.com.imbazzu.frontSpring.localidade.core.porta.in.LocalidadeApplicationPorta;
import br.com.imbazzu.frontSpring.relatorio.controller.InvestigacaoApi;

@SpringBootTest
@AutoConfigureMockMvc
class SegurancaWebTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private UsuarioApi usuarios;
    @MockitoBean private SessionAuthPorta sessao;
    @MockitoBean private PrioridadeApi prioridades;
    @MockitoBean private InvestigacaoApi investigacao;
    @MockitoBean private LocalidadeApplicationPorta localidades;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(sessao.access()).thenReturn("token");
        when(prioridades.listar()).thenReturn(List.of());
    }

    @Test
    void recursosDeInstalacaoSaoPublicosMesmoSemSessao() throws Exception {
        when(sessao.access()).thenReturn(null);
        for (String caminho : List.of("/manifest.webmanifest", "/service-worker.js",
                "/icons/icon-192.png", "/icons/icon-512.png", "/js/pwa.js",
                "/webjars/bootstrap/5.3.3/js/bootstrap.bundle.min.js",
                "/webjars/bootstrap/5.3.3/css/bootstrap.min.css")) {
            mvc.perform(get(caminho)).andExpect(status().isOk());
        }
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("/manifest.webmanifest")))
                .andExpect(content().string(containsString("/js/pwa.js")))
                .andExpect(content().string(containsString("/webjars/bootstrap/5.3.3/js/bootstrap.bundle.min.js")))
                .andExpect(content().string(containsString("/icons/icon-192.png")));
        mvc.perform(get("/agendamentos")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void agendamentoPodeAbrirECadastrarDestinoSemGerenciarLocalidades() throws Exception {
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "AGENDAMENTO"));
        mvc.perform(get("/localidade/{id}/destinos/abrirFormulario", id)
                        .param("contextoAgendamento", "true").header("HX-Request", "true"))
                .andExpect(status().isOk());
        mvc.perform(get("/localidade/destinos/formulario-agendamento")
                        .param("idCidade", id.toString()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + id + "\"")))
                .andExpect(content().string(containsString("contextoAgendamento=true")));
        mvc.perform(get("/localidade/destinos/formulario-agendamento").header("HX-Request", "true"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/localidade/limpar-modal").header("HX-Request", "true"))
                .andExpect(status().isOk());
        mvc.perform(post("/localidade/destinos").with(csrf()).header("HX-Request", "true")
                        .param("idCidade", id.toString()).param("nome", "")
                        .param("contextoAgendamento", "true"))
                .andExpect(status().isOk());
        var destino = UUID.randomUUID();
        when(localidades.salvarDestino(new DestinoRequestDto(id, "Hospital"))).thenReturn(destino);
        mvc.perform(post("/localidade/destinos").with(csrf()).header("HX-Request", "true")
                        .param("idCidade", id.toString()).param("nome", "Hospital")
                        .param("contextoAgendamento", "true"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("HX-Trigger-After-Settle", containsString(destino.toString())));
        mvc.perform(get("/localidade")).andExpect(status().isForbidden());
        mvc.perform(patch("/localidade/destinos/arquivar/{id}", id).with(csrf()))
                .andExpect(status().isForbidden());
        when(sessao.access()).thenReturn(null);
        mvc.perform(get("/localidade/destinos/formulario-agendamento")
                        .param("idCidade", id.toString()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("HX-Redirect", "/login"));
    }

    @Test
    void cadastrarVeiculoNaViagemExigeGestao() throws Exception {
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Motorista", "MOTORISTA"));
        mvc.perform(post("/motoristas/selecionar/{id}/cadastrar-veiculo", id).with(csrf()))
                .andExpect(status().isForbidden());
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        mvc.perform(post("/motoristas/selecionar/{id}/cadastrar-veiculo", id).with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paginaUsuariosPreservandoBuscaEPerfilDeGestao() throws Exception {
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "ADMIN"));
        when(usuarios.listar("Ana & João", true, 3)).thenReturn(new UsuarioApi.Pagina(List.of(), 100, 3));
        mvc.perform(get("/usuarios").param("nome", "Ana & João").param("arquivados", "true").param("pagina", "3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 4 de 100")))
                .andExpect(content().string(containsString("nome=Ana%20%26%20Jo%C3%A3o&amp;arquivados=true&amp;pagina=99")))
                .andExpect(content().string(not(containsString("pagina=50"))));

        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        when(usuarios.listarParaVisibilidadeListas()).thenReturn(java.util.stream.IntStream.range(0, 25)
                .mapToObj(i -> new UsuarioApi.Usuario(UUID.randomUUID(), "Pessoa " + i, "AGENDAMENTO")).toList());
        mvc.perform(get("/usuarios").param("nome", "Pessoa").param("pagina", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 2 de 2")))
                .andExpect(content().string(containsString("Pessoa 24")))
                .andExpect(content().string(not(containsString("Pessoa 19</td>"))))
                .andExpect(content().string(containsString("nome=Pessoa&amp;arquivados=false&amp;pagina=0")));
    }

    @Test
    void aplicaPerfilAtualNoMenuENasRotas() throws Exception {
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "AGENDAMENTO"));
        var conta = mvc.perform(get("/minha-conta")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("data-bs-target=\"#editarContaModal\"")))
                .andExpect(content().string(not(containsString("href=\"/usuarios\""))))
                .andExpect(content().string(not(containsString("href=\"/motoristas\""))))
                .andReturn().getResponse().getContentAsString();
        assertTrue(conta.indexOf("id=\"editarContaModal\"") < conta.indexOf("id=\"nomeConta\""));
        mvc.perform(get("/motoristas")).andExpect(status().isForbidden());
        mvc.perform(get("/prioridades")).andExpect(status().isForbidden());
        mvc.perform(get("/relatorios/investigacao/pessoas")).andExpect(status().isForbidden());
        mvc.perform(get("/relatorios/investigacao/motoristas")).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios/listas-agendamento/{id}", id).header("HX-Request", "true"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/usuarios/listas-agendamento/{id}", id).with(csrf())
                        .header("HX-Request", "true").param("restrita", "false"))
                .andExpect(status().isForbidden());

        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "GESTAO"));
        when(investigacao.pessoas("", 0)).thenReturn(new InvestigacaoApi.Pagina<>(List.of(), 0, 0, 0));
        when(usuarios.listarParaVisibilidadeListas())
                .thenReturn(List.of(new UsuarioApi.Usuario(id, "Ana", "GESTAO")));
        mvc.perform(get("/prioridades")).andExpect(status().isOk());
        mvc.perform(get("/relatorios/investigacao/pessoas")).andExpect(status().isOk());
        mvc.perform(get("/usuarios")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuários do agendamento")))
                .andExpect(content().string(containsString("data-bs-target=\"#detalhesUsuario-" + id + "\"")))
                .andExpect(content().string(not(containsString("data-bs-target=\"#editarPerfil-" + id + "\""))))
                .andExpect(content().string(not(containsString("/usuarios/" + id + "/situacao/arquivar"))))
                .andExpect(content().string(containsString("Listas visíveis")));

        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "ADMIN"));
        when(usuarios.listar("", 0)).thenReturn(new UsuarioApi.Pagina(
                List.of(new UsuarioApi.Usuario(id, "Ana", "ADMIN")), 1, 0));
        var pagina = mvc.perform(get("/usuarios").flashAttr("novoNome", "Beatriz")
                        .flashAttr("novoPerfil", "GESTAO")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuários e permissões")))
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("data-bs-target=\"#novoUsuarioModal\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#detalhesUsuario-" + id + "\"")))
                .andExpect(content().string(containsString("data-bs-target=\"#editarPerfil-" + id + "\"")))
                .andReturn().getResponse().getContentAsString();
        String tabela = pagina.substring(pagina.indexOf("<table class=\"table table-hover"), pagina.indexOf("</table>"));
        assertTrue(tabela.contains("data-bs-target=\"#detalhesUsuario-" + id + "\""));
        assertFalse(tabela.contains("data-bs-target=\"#editarPerfil-"));
        assertFalse(tabela.contains("/situacao/"));
        assertFalse(tabela.contains("Listas visíveis"));
        String detalhes = pagina.substring(pagina.indexOf("id=\"detalhesUsuario-" + id + "\""),
                pagina.indexOf("id=\"editarPerfil-" + id + "\""));
        assertTrue(detalhes.contains("data-bs-target=\"#editarPerfil-" + id + "\""));
        assertTrue(detalhes.contains("/usuarios/" + id + "/situacao/arquivar"));
        assertTrue(detalhes.contains("/usuarios/" + id + "/situacao/excluir"));
        assertTrue(detalhes.contains("hx-get=\"/usuarios/listas-agendamento/" + id + "\""));
        String listas = detalhes.substring(detalhes.indexOf("<a "), detalhes.indexOf("</a>"));
        assertTrue(listas.contains("data-bs-dismiss=\"modal\""));
        assertTrue(listas.contains("Listas visíveis"));
        assertTrue(pagina.indexOf("id=\"novoUsuarioModal\"") < pagina.indexOf("id=\"novoNome\""));
        assertTrue(pagina.indexOf("id=\"editarPerfil-" + id + "\"") < pagina.indexOf("id=\"perfil-" + id + "\""));
        assertTrue(pagina.contains("value=\"Beatriz\""));
        assertTrue(pagina.contains("value=\"GESTAO\" selected=\"selected\""));
        mvc.perform(post("/minha-conta").with(csrf()).param("nome", "Ana nova")
                .param("senhaAtual", "senha123").param("novaSenha", "outrasenha123"))
                .andExpect(redirectedUrl("/minha-conta"));
        verify(usuarios).atualizarProprio("Ana nova", "senha123", "outrasenha123");
    }

    @Test
    void sessaoInvalidaRedirecionaParaLogin() throws Exception {
        when(usuarios.proprio()).thenThrow(new RefreshTokenInvalidoException());
        mvc.perform(get("/minha-conta")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        verify(sessao).clear();
    }

    @Test
    void gestaoConfiguraListasDeUmUsuario() throws Exception {
        var operador = new UsuarioApi.Usuario(UUID.randomUUID(), "Operador", "AGENDAMENTO");
        var lista = UUID.randomUUID();
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        when(usuarios.listarParaVisibilidadeListas()).thenReturn(List.of(operador));
        when(usuarios.listasAgendamento(operador.id())).thenReturn(new UsuarioApi.VisibilidadeListas(
                true, List.of(lista), List.of(new UsuarioApi.ListaAgendamento(lista, "Emergência"))));

        mvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"/usuarios/listas-agendamento/" + operador.id() + "\"")));
        mvc.perform(get("/usuarios/listas-agendamento/{id}", operador.id()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("role=\"dialog\"")))
                .andExpect(content().string(containsString("Configurando:")))
                .andExpect(content().string(containsString("Operador")))
                .andExpect(content().string(containsString("Emergência")))
                .andExpect(content().string(containsString("hx-post=\"/usuarios/listas-agendamento/" + operador.id() + "\"")))
                .andExpect(content().string(containsString("checked=\"checked\"")));
        mvc.perform(get("/usuarios").param("usuarioListas", operador.id().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Configurando:")))
                .andExpect(content().string(not(containsString("hx-post=\"/usuarios/listas-agendamento/" + operador.id() + "\""))))
                .andExpect(content().string(not(containsString("hx-get=\"/usuarios/listas-agendamento/fechar\""))));
        mvc.perform(get("/usuarios/listas-agendamento/fechar").header("HX-Request", "true"))
                .andExpect(status().isOk()).andExpect(content().string(""));
        mvc.perform(post("/usuarios/listas-agendamento/{id}", operador.id()).with(csrf())
                        .param("restrita", "true").param("idsListas", lista.toString()))
                .andExpect(redirectedUrl("/usuarios"));
        verify(usuarios).atualizarListasAgendamento(operador.id(), true, List.of(lista));
    }

    @Test
    void salvarListasHtmxFechaModalEAtualizaAlertaSemRecarregarPagina() throws Exception {
        var operador = UUID.randomUUID();
        var lista = UUID.randomUUID();
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        mvc.perform(post("/usuarios/listas-agendamento/{id}", operador).with(csrf())
                        .header("HX-Request", "true").param("restrita", "true")
                        .param("idsListas", lista.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-swap-oob=\"innerHTML:#usuarios-alertas\"")))
                .andExpect(content().string(containsString("Listas de agendamento atualizadas.")))
                .andExpect(content().string(not(containsString("custom-modal-backdrop"))));
        verify(usuarios).atualizarListasAgendamento(operador, true, List.of(lista));
    }

    @Test
    void salvarListasHtmxAceitaSelecaoVazia() throws Exception {
        var operador = UUID.randomUUID();
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        mvc.perform(post("/usuarios/listas-agendamento/{id}", operador).with(csrf())
                        .header("HX-Request", "true").param("restrita", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Listas de agendamento atualizadas.")));
        verify(usuarios).atualizarListasAgendamento(operador, true, List.of());
    }

    @Test
    void erroAoSalvarListasHtmxPreservaSelecaoNoModal() throws Exception {
        var operador = new UsuarioApi.Usuario(UUID.randomUUID(), "Operador", "AGENDAMENTO");
        var lista = UUID.randomUUID();
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        when(usuarios.listarParaVisibilidadeListas()).thenReturn(List.of(operador));
        when(usuarios.listasAgendamento(operador.id())).thenReturn(new UsuarioApi.VisibilidadeListas(
                false, List.of(), List.of(new UsuarioApi.ListaAgendamento(lista, "Emergência"))));
        doThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflito",
                org.springframework.http.HttpHeaders.EMPTY,
                "{\"message\":\"Não foi possível salvar\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8))
                .when(usuarios).atualizarListasAgendamento(operador.id(), true, List.of(lista));
        mvc.perform(post("/usuarios/listas-agendamento/{id}", operador.id()).with(csrf())
                        .header("HX-Request", "true").param("restrita", "true").param("idsListas", lista.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Não foi possível salvar")))
                .andExpect(content().string(containsString("value=\"true\" selected=\"selected\"")))
                .andExpect(content().string(containsString("checked=\"checked\"")))
                .andExpect(content().string(not(containsString("hx-swap-oob"))));
    }

    @Test
    void erroAoCarregarListasApareceNoModal() throws Exception {
        var operador = new UsuarioApi.Usuario(UUID.randomUUID(), "Operador", "AGENDAMENTO");
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Gestor", "GESTAO"));
        when(usuarios.listarParaVisibilidadeListas()).thenReturn(List.of(operador));
        when(usuarios.listasAgendamento(operador.id()))
                .thenThrow(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        mvc.perform(get("/usuarios/listas-agendamento/{id}", operador.id()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("role=\"dialog\"")))
                .andExpect(content().string(containsString("alert-danger")))
                .andExpect(content().string(not(containsString("Salvar configuração"))));
    }

    @Test
    void bloqueiaValidacaoParaPerfisInferioresEApenasAdminGerenciaArquivados() throws Exception {
        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "MOTORISTA"));
        mvc.perform(patch("/pessoas/{id}/validar", id).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(patch("/pessoas/{id}/retirar-validacao", id).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/usuarios/{id}/situacao/excluir", id).with(csrf())).andExpect(status().isForbidden());

        when(usuarios.proprio()).thenReturn(new UsuarioApi.Usuario(id, "Ana", "ADMIN"));
        var outro = UUID.randomUUID();
        when(usuarios.listar("", true, 0)).thenReturn(new UsuarioApi.Pagina(
                List.of(new UsuarioApi.Usuario(outro, "Arquivado", "AGENDAMENTO")), 1, 0));
        mvc.perform(get("/usuarios").param("arquivados", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuários arquivados")))
                .andExpect(content().string(containsString("data-bs-target=\"#detalhesUsuario-" + outro + "\"")))
                .andExpect(content().string(not(containsString("id=\"editarPerfil-" + outro + "\""))))
                .andExpect(content().string(not(containsString("hx-get=\"/usuarios/listas-agendamento/" + outro + "\""))))
                .andExpect(content().string(containsString("/usuarios/" + outro + "/situacao/reativar")));
        mvc.perform(post("/usuarios/{id}/situacao/reativar", outro).with(csrf()).param("arquivados", "true"))
                .andExpect(redirectedUrl("/usuarios?arquivados=true"));
        verify(usuarios).alterarSituacao(outro, "reativar");
    }
}
