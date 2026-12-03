package br.com.imbazzu.secretariaTransporte.lista.application.command.deletar;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.lista.core.domain.Lista;
import br.com.imbazzu.secretariaTransporte.lista.core.excecoes.TipoListaNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.lista.core.porta.out.TipoListaPorta;

class TipoListaCommandDeletarHandlerTest {
    private final TipoListaPorta porta = mock(TipoListaPorta.class);
    private final TipoListaCommandDeletarHandler handler = new TipoListaCommandDeletarHandler(porta);
    private final UUID id = UUID.randomUUID();

    @Test
    void naoExcluiListaComVinculos() {
        when(porta.buscarPorId(id)).thenReturn(Optional.of(mock(Lista.class)));
        when(porta.possuiVinculos(id)).thenReturn(true);

        assertThrows(OperacaoNaoPermitidaException.class, () -> handler.handler(new TipoListaCommandDeletar(id)));
        verify(porta, never()).deletar(id);
    }

    @Test
    void excluiListaSemVinculos() {
        when(porta.buscarPorId(id)).thenReturn(Optional.of(mock(Lista.class)));

        handler.handler(new TipoListaCommandDeletar(id));

        verify(porta).deletar(id);
    }

    @Test
    void naoExcluiListaInexistente() {
        assertThrows(TipoListaNaoEncontradoException.class, () -> handler.handler(new TipoListaCommandDeletar(id)));
        verify(porta, never()).deletar(id);
    }
}
