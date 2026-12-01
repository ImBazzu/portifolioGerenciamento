package br.com.imbazzu.frontSpring.pessoa.core.porta.in;

import java.util.UUID;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaRequestDto;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;

public interface PessoaApplicationPorta {
    ResultadoPaginado<PessoaResponseDto> listar(String nome, boolean arquivadas, int pagina);
    ResultadoPaginado<PessoaResponseDto> listarPorEspecificacao(String nome, UUID especificacaoId, boolean arquivadas, int pagina);
    ResultadoPaginado<PessoaResponseDto> listarComFiltros(String nome, UUID especificacaoId, Boolean validada, boolean arquivadas, int pagina);

    PessoaResponseDto buscar(UUID id);

    PessoaResponseDto buscarArquivado(UUID id);

    UUID salvar(PessoaRequestDto pessoa);

    void editar(UUID id, PessoaRequestDto pessoa);

    void deletar(UUID id);

    void arquivar(UUID id);

    void desarquivar(UUID id);

    void validar(UUID id);
    void retirarValidacao(UUID id);
}
