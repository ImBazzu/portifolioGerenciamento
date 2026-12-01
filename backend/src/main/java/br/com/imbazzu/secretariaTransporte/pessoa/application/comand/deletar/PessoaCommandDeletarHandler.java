package br.com.imbazzu.secretariaTransporte.pessoa.application.comand.deletar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.pessoa.core.excecoes.PessoaNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.pessoa.core.porta.out.PessoaCommandPorta;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PessoaCommandDeletarHandler {
    
    private final PessoaCommandPorta porta;

    @Transactional
    public void handler(PessoaCommandDeletar command){
        var pessoa = porta.buscarPorId(command.id()).orElseThrow(
            ()->new PessoaNaoEncontradoException(command.id())
        );
        pessoa.garantirNaoValidada();
        if (porta.possuiAgendamentos(command.id())) {
            throw new OperacaoNaoPermitidaException(
                    "Não é possível excluir uma pessoa com viagens ou agendamentos vinculados.");
        }
        porta.deletar(command.id());
    }
}
