package br.com.imbazzu.secretariaTransporte.pessoa.adpter.in.controller;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.imbazzu.secretariaTransporte.compartilhados.domain.pagination.ResultadoPaginado;
import br.com.imbazzu.secretariaTransporte.cadastrais.core.model.valueobjects.Cpf;
import br.com.imbazzu.secretariaTransporte.cadastrais.core.model.valueobjects.Endereco;
import br.com.imbazzu.secretariaTransporte.cadastrais.core.model.valueobjects.Observacao;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.in.controller.dto.PessoaRequestDto;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.in.controller.dto.PessoaResponseDto;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.in.controller.dto.PessoaDetalhesResponseDto;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.in.controller.dto.PessoaComHistoricoResponseDto;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.arquivar.PessoaCommandArquivar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.arquivar.PessoaCommandArquivarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.deletar.PessoaCommandDeletar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.deletar.PessoaCommandDeletarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.desarquivar.PessoaCommandDesarquivar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.desarquivar.PessoaCommandDesarquivarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.editar.PessoaCommandEditar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.editar.PessoaCommandEditarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.salvar.PessoaCommandSalvar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.salvar.PessoaCommandSalvarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.comand.validar.PessoaCommandValidarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.buscar.PessoaQueryBuscar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.buscar.PessoaQueryBuscarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.buscarArquivado.PessoaQueryBuscarArquivado;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.buscarArquivado.PessoaQueryBuscarArquivadoHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.listar.PessoaQueryListar;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.listar.PessoaQueryListarHandler;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.listarArquivado.PessoaQueryListarArquivado;
import br.com.imbazzu.secretariaTransporte.pessoa.application.query.listarArquivado.PessoaQueryListarArquivadoHandler;
import br.com.imbazzu.secretariaTransporte.agendamento.application.query.historico.AgendamentoQueryListarHistoricoPessoa;
import br.com.imbazzu.secretariaTransporte.agendamento.application.query.historico.AgendamentoQueryListarHistoricoPessoaHandler;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.HistoricoViagemResponseDto;
import br.com.imbazzu.secretariaTransporte.pessoa.core.domain.Pessoa;
import br.com.imbazzu.secretariaTransporte.pessoa.core.excecoes.PessoaNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.prioridade.PrioridadeRepository;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("pessoa")
@RequiredArgsConstructor
public class PessoaController {

    private final PessoaCommandArquivarHandler arquivarHandler;
    private final PessoaCommandDesarquivarHandler desarquivarHandler;
    private final PessoaCommandDeletarHandler deletarHandler;
    private final PessoaCommandEditarHandler editarHandler;
    private final PessoaCommandSalvarHandler salvarHandler;
    private final PessoaCommandValidarHandler validarHandler;

    private final PessoaQueryBuscarHandler buscarHandler;
    private final PessoaQueryBuscarArquivadoHandler buscarArquivadoHandler;
    private final PessoaQueryListarHandler listarHandler;
    private final PessoaQueryListarArquivadoHandler listarArquivadoHandler;
    private final PrioridadeRepository prioridades;
    private final AgendamentoQueryListarHistoricoPessoaHandler historicoHandler;
    private final AuditoriaService auditoria;

    @PostMapping
    @Transactional
    public ResponseEntity<Void> criar(@RequestBody @Valid PessoaRequestDto request, @AuthenticationPrincipal UUID autorId) {
        var id = salvarHandler.handler(new PessoaCommandSalvar(request.nome(), request.observacao(), request.especificacaoId(),
                request.endereco(), request.cpf(), request.telefone(), request.buscarNaResidencia(), autorId));
        auditoria.registrar(autorId, "PESSOA", id, "Pessoa cadastrada",
                "nome, observação, especificação, endereço, CPF, telefone, busca na residência");
                
        return ResponseEntity.created(URI.create("/api/pessoa/%s".formatted(id))).build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<PessoaResponseDto> buscar(@PathVariable UUID id) {
        return ResponseEntity.ok(toResponse(buscarHandler.handler(new PessoaQueryBuscar(id))));
    }

    @GetMapping("/{id}/arquivado")
    public ResponseEntity<PessoaResponseDto> buscarArquivado(@PathVariable UUID id) {

        return ResponseEntity.ok(toResponse(buscarArquivadoHandler.handler(new PessoaQueryBuscarArquivado(id))));
    }

    @GetMapping("/listar")
    public ResponseEntity<ResultadoPaginado<PessoaResponseDto>> listarAtivos(
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        var resultado = listarHandler.handler(new PessoaQueryListar(nome, especificacaoId, validada, pagina, tamanho));
        return ResponseEntity.ok(resultado.map(this::toResponse));
    }

    @GetMapping("/listar/arquivado")
    public ResponseEntity<ResultadoPaginado<PessoaResponseDto>> listarArquivados(
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) UUID especificacaoId,
            @RequestParam(required = false) Boolean validada,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        var resultado = listarArquivadoHandler.handler(new PessoaQueryListarArquivado(nome, especificacaoId, validada, pagina, tamanho));
        return ResponseEntity.ok(resultado.map(this::toResponse));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> editar(
            @PathVariable UUID id,
            @RequestBody @Valid PessoaRequestDto request,
            @AuthenticationPrincipal UUID usuarioId) {
        var atual = buscarHandler.handler(new PessoaQueryBuscar(id));
        var camposAlterados = camposPessoaAlterados(atual, request);
        editarHandler.handler(new PessoaCommandEditar(id, request.nome(), request.observacao(), request.especificacaoId(),
                request.endereco(), request.cpf(), request.telefone(), request.buscarNaResidencia()));
        if (!camposAlterados.isEmpty()) {
            auditoria.registrar(usuarioId, "PESSOA", id, "Cadastro da pessoa atualizado",
                    String.join(", ", camposAlterados));
        }
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/arquivar")
    @Transactional
    public ResponseEntity<Void> arquivar(@PathVariable UUID id, @AuthenticationPrincipal UUID usuarioId) {
        var jaArquivada = buscarPessoaParaAuditoria(id).getDataArquivado() != null;
        arquivarHandler.handler(new PessoaCommandArquivar(id));
        if (!jaArquivada) {
            auditoria.registrar(usuarioId, "PESSOA", id, "Pessoa arquivada", "situação");
        }
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/desarquivar")
    @Transactional
    public ResponseEntity<Void> desarquivar(@PathVariable UUID id, @AuthenticationPrincipal UUID usuarioId) {
        var estavaArquivada = buscarPessoaParaAuditoria(id).getDataArquivado() != null;
        desarquivarHandler.handler(new PessoaCommandDesarquivar(id));
        if (estavaArquivada) {
            auditoria.registrar(usuarioId, "PESSOA", id, "Pessoa desarquivada", "situação");
        }
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/validar")
    @Transactional
    public ResponseEntity<Void> validar(@PathVariable UUID id, @AuthenticationPrincipal UUID usuarioId) {
        var jaValidada = buscarPessoaParaAuditoria(id).isValidada();
        validarHandler.handler(id);
        if (!jaValidada) {
            auditoria.registrar(usuarioId, "PESSOA", id, "Pessoa validada", "validação");
        }
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/retirar-validacao")
    @Transactional
    public ResponseEntity<Void> retirarValidacao(@PathVariable UUID id, @AuthenticationPrincipal UUID usuarioId) {
        var estavaValidada = buscarPessoaParaAuditoria(id).isValidada();
        validarHandler.retirar(id);
        if (estavaValidada) {
            auditoria.registrar(usuarioId, "PESSOA", id, "Validação da pessoa retirada", "validação");
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deletar(@PathVariable UUID id, @AuthenticationPrincipal UUID usuarioId) {
        auditoria.registrar(usuarioId, "PESSOA", id, "Pessoa excluída", "registro");
        deletarHandler.handler(new PessoaCommandDeletar(id));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/detalhes-completo")
    public ResponseEntity<PessoaComHistoricoResponseDto> buscarDetalhesCompleto(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "") String destinoBusca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "10") int tamanho) {
        var pessoa = buscarHandler.handler(new PessoaQueryBuscar(id));
        var historicoViagens = historicoHandler.handler(
                new AgendamentoQueryListarHistoricoPessoa(id, destinoBusca, pagina, tamanho));
        
        return ResponseEntity.ok(new PessoaComHistoricoResponseDto(
                toResponseDetalhes(pessoa),
                historicoViagens
        ));
    }

    @GetMapping("/{id}/historico-viagens")
    public ResponseEntity<ResultadoPaginado<HistoricoViagemResponseDto>> buscarHistoricoViagens(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "") String destinoBusca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "10") int tamanho) {
        var resultado = historicoHandler.handler(
                new AgendamentoQueryListarHistoricoPessoa(id, destinoBusca, pagina, tamanho));
        return ResponseEntity.ok(resultado);
    }

    private PessoaResponseDto toResponse(Pessoa pessoa) {
        var prioridade = prioridades.findById(pessoa.getEspecificacao().getPrioridade())
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Prioridade não encontrada"));
        return new PessoaResponseDto(
                pessoa.getId(),
                pessoa.getNome().valor(),
                pessoa.getObservacao() == null ? null : pessoa.getObservacao().valor(),
                pessoa.getEspecificacao().getId(),
                pessoa.getEspecificacao().getNome(),
                prioridade.getNome(),
                prioridade.getId(),
                prioridade.getQuantidadeAcompanhantes(),
                pessoa.isBuscarNaResidencia(),
                pessoa.getQuantidadeAcompanhantes(),
                pessoa.isValidada(),
                pessoa.getDataArquivado(),
                pessoa.getEndereco() == null ? null : pessoa.getEndereco().valor(),
                pessoa.getCpf() == null ? null : pessoa.getCpf().valor(),
                pessoa.getTelefone().valor(),
                pessoa.getAutorNome());
    }

    private PessoaDetalhesResponseDto toResponseDetalhes(Pessoa pessoa) {
        var prioridade = prioridades.findById(pessoa.getEspecificacao().getPrioridade())
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Prioridade não encontrada"));
        return new PessoaDetalhesResponseDto(
                pessoa.getId(),
                pessoa.getNome().valor(),
                pessoa.getObservacao() == null ? null : pessoa.getObservacao().valor(),
                pessoa.getEspecificacao().getId(),
                pessoa.getEspecificacao().getNome(),
                prioridade.getNome(),
                prioridade.getId(),
                prioridade.getQuantidadeAcompanhantes(),
                pessoa.isBuscarNaResidencia(),
                pessoa.getQuantidadeAcompanhantes(),
                pessoa.isValidada(),
                pessoa.getDataArquivado() == null ? null : pessoa.getDataArquivado().toString(),
                pessoa.getEndereco() == null ? null : pessoa.getEndereco().valor(),
                pessoa.getCpf() == null ? null : pessoa.getCpf().valor(),
                pessoa.getTelefone().valor(),
                pessoa.getAutorNome());
    }

    private static List<String> camposPessoaAlterados(Pessoa atual, PessoaRequestDto request) {
        var campos = new ArrayList<String>();
        adicionarSeDiferente(campos, "nome", atual.getNome().valor(), request.nome());
        adicionarSeDiferente(campos, "observação", valor(atual.getObservacao()), valorOpcional(request.observacao()));
        adicionarSeDiferente(campos, "especificação", atual.getEspecificacao().getId(), request.especificacaoId());
        adicionarSeDiferente(campos, "endereço", valor(atual.getEndereco()), valorOpcional(request.endereco()));
        adicionarSeDiferente(campos, "CPF", valor(atual.getCpf()), valorOpcional(request.cpf()));
        adicionarSeDiferente(campos, "telefone", atual.getTelefone().valor(), request.telefone());
        if (atual.isBuscarNaResidencia() != request.buscarNaResidencia()) {
            campos.add("busca na residência");
        }
        return campos;
    }

    private static String valor(Observacao value) {
        return value == null ? null : value.valor();
    }

    private static String valor(Endereco value) {
        return value == null ? null : value.valor();
    }

    private static String valor(Cpf value) {
        return value == null ? null : value.valor();
    }

    private static String valorOpcional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static void adicionarSeDiferente(List<String> campos, String campo, Object atual, Object novo) {
        if (!Objects.equals(atual, novo)) {
            campos.add(campo);
        }
    }

    private Pessoa buscarPessoaParaAuditoria(UUID id) {
        try {
            return buscarHandler.handler(new PessoaQueryBuscar(id));
        } catch (PessoaNaoEncontradoException e) {
            return buscarArquivadoHandler.handler(new PessoaQueryBuscarArquivado(id));
        }
    }
}
