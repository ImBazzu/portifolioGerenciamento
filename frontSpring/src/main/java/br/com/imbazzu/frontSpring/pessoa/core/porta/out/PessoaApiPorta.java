package br.com.imbazzu.frontSpring.pessoa.core.porta.out;

import java.util.UUID;

import br.com.imbazzu.frontSpring.controller.dto.ResultadoPaginado;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaRequestDto;
import br.com.imbazzu.frontSpring.pessoa.core.dto.PessoaResponseDto;

public interface PessoaApiPorta {
    ResultadoPaginado<PessoaResponseDto> listar(String nome, boolean arquivadas, int pagina, int tamanho);
    ResultadoPaginado<PessoaResponseDto> listarPorEspecificacao(String nome, UUID especificacaoId, boolean arquivadas, int pagina, int tamanho);
    ResultadoPaginado<PessoaResponseDto> listarComFiltros(String nome, UUID especificacaoId, Boolean validada, boolean arquivadas, int pagina, int tamanho);

    PessoaResponseDto buscar(UUID id);

    UUID salvar(PessoaRequestDto pessoa);

    void editar(UUID id, PessoaRequestDto pessoa);

    void deletar(UUID id);

    void arquivar(UUID id);

    void desarquivar(UUID id);

    void validar(UUID id);
    void retirarValidacao(UUID id);

    PessoaResponseDto buscarArquivado(UUID id);
}
