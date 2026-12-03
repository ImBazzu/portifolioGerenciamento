package br.com.imbazzu.secretariaTransporte.lista.application.command.deletar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.lista.core.excecoes.TipoListaNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.lista.core.porta.out.TipoListaPorta;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class TipoListaCommandDeletarHandler {
    
    private final TipoListaPorta porta;

    @Transactional
    public void handler(TipoListaCommandDeletar command){
        porta.buscarPorId(command.id()).orElseThrow(
            ()->new TipoListaNaoEncontradoException(command.id())
        );
        if (porta.possuiVinculos(command.id())) {
            throw new OperacaoNaoPermitidaException(
                    "Não é possível excluir uma lista vinculada a agendamentos ou à abertura de veículos. Mantenha-a arquivada para preservar o histórico.");
        }
        porta.deletar(command.id());
    }
}
