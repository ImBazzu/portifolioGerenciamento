package br.com.imbazzu.secretariaTransporte.pessoa.application.comand.deletar;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.imbazzu.secretariaTransporte.cadastrais.core.model.valueobjects.Telefone;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.compartilhados.valueObjects.Nome;
import br.com.imbazzu.secretariaTransporte.especificacao.core.domain.Especificacao;
import br.com.imbazzu.secretariaTransporte.pessoa.core.domain.Pessoa;
import br.com.imbazzu.secretariaTransporte.pessoa.core.porta.out.PessoaCommandPorta;

class PessoaCommandDeletarHandlerTest {
    private final PessoaCommandPorta porta = mock(PessoaCommandPorta.class);
    private final PessoaCommandDeletarHandler handler = new PessoaCommandDeletarHandler(porta);
    private final Pessoa pessoa = Pessoa.criar(new Nome("Ana Souza"), null,
            Especificacao.criar("Padrão", UUID.randomUUID(), null),
            false, 0, null, null, new Telefone("11987654321"));

    @Test
    void excluiPessoaSemAgendamentos() {
        when(porta.buscarPorId(pessoa.getId())).thenReturn(Optional.of(pessoa));
        handler.handler(new PessoaCommandDeletar(pessoa.getId()));
        verify(porta).deletar(pessoa.getId());
    }

    @Test
    void impedeExclusaoQuandoExisteAgendamento() {
        when(porta.buscarPorId(pessoa.getId())).thenReturn(Optional.of(pessoa));
        when(porta.possuiAgendamentos(pessoa.getId())).thenReturn(true);
        assertThrows(OperacaoNaoPermitidaException.class,
                () -> handler.handler(new PessoaCommandDeletar(pessoa.getId())));
        verify(porta, never()).deletar(any());
    }

    @Test
    void mantemProtecaoDePessoaValidada() {
        pessoa.validar();
        when(porta.buscarPorId(pessoa.getId())).thenReturn(Optional.of(pessoa));
        assertThrows(RegraDeNegocioException.class,
                () -> handler.handler(new PessoaCommandDeletar(pessoa.getId())));
        verify(porta, never()).deletar(any());
    }
}
