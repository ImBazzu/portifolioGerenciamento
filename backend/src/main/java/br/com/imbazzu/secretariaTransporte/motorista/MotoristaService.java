package br.com.imbazzu.secretariaTransporte.motorista;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import br.com.imbazzu.secretariaTransporte.cadastrais.core.model.valueobjects.Telefone;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.DadosInvalidosException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeDuplicadaException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;

@Service
public class MotoristaService {
    public record Categoria(UUID id, String nome) {}
    public record Motorista(UUID id, String nome, String telefone, UUID categoriaId, String categoriaNome) {}
    public record Atribuicao(UUID veiculoId, UUID motoristaId, String nome, LocalTime horarioChegada) {}
    private final MotoristaRepository motoristas;
    private final CategoriaMotoristaRepository categorias;
    private final VeiculoAgendaRepository veiculos;
    private final AuditoriaService auditoria;

    public MotoristaService(MotoristaRepository motoristas, CategoriaMotoristaRepository categorias,
                            VeiculoAgendaRepository veiculos, AuditoriaService auditoria) {
        this.motoristas = motoristas;
        this.categorias = categorias;
        this.veiculos = veiculos;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<Categoria> categorias() {
        return categorias(false);
    }

    @Transactional(readOnly = true)
    public List<Categoria> categorias(boolean arquivadas) {
        return (arquivadas ? categorias.findByDataArquivadoIsNotNullOrderByNomeAsc()
                : categorias.findByDataArquivadoIsNullOrderByNomeAsc()).stream()
                .map(c -> new Categoria(c.getId(), c.getNome())).toList();
    }

    @Transactional
    public Categoria salvarCategoria(UUID id, String nome) {
        nome = validarNome(nome, 100);
        UUID atual = id == null ? UUID.randomUUID() : id;
        if (categorias.existsByNomeIgnoreCaseAndIdNot(nome, atual)) {
            throw new EntidadeDuplicadaException("Já existe uma categoria com este nome.");
        }
        var categoria = id == null ? new CategoriaMotoristaJpa() : categorias.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Categoria não encontrada."));
        if (categoria.getDataArquivado() != null) throw new RegraDeNegocioException("Reative a categoria antes de alterá-la.");
        categoria.setId(atual);
        categoria.setNome(nome);
        try {
            categorias.saveAndFlush(categoria);
        } catch (DataIntegrityViolationException e) {
            if (causadaPor(e, "uk_categoria_motorista_nome")) {
                throw new EntidadeDuplicadaException("Já existe uma categoria com este nome.");
            }
            throw e;
        }
        return new Categoria(atual, nome);
    }

    @Transactional(readOnly = true)
    public Page<Motorista> buscar(String nome, UUID categoria, int pagina) {
        return buscar(nome, categoria, false, pagina);
    }

    @Transactional(readOnly = true)
    public Page<Motorista> buscar(String nome, UUID categoria, boolean arquivados, int pagina) {
        if (pagina < 0) throw new RegraDeNegocioException("Página inválida.");
        return motoristas.buscar(nome == null ? "" : nome.trim(), categoria, arquivados, PageRequest.of(pagina, 20))
                .map(MotoristaService::resposta);
    }

    @Transactional
    public Motorista salvar(UUID id, String nome, String telefone, UUID categoriaId) {
        nome = validarNome(nome, 150);
        if (telefone == null) throw new RegraDeNegocioException("Telefone é obrigatório.");
        String telefoneNormalizado;
        try {
            telefoneNormalizado = new Telefone(telefone).valor();
        } catch (DadosInvalidosException e) {
            throw new RegraDeNegocioException(e.getMessage());
        }
        if (categoriaId == null) throw new RegraDeNegocioException("Categoria é obrigatória.");
        var categoria = categorias.bloquear(categoriaId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Categoria não encontrada."));
        UUID atual = id == null ? UUID.randomUUID() : id;
        if (motoristas.existsByTelefoneAndIdNot(telefoneNormalizado, atual)) {
            throw new EntidadeDuplicadaException("Já existe um motorista com este telefone.");
        }
        var motorista = id == null ? new MotoristaJpa() : motoristas.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        if (motorista.getDataArquivado() != null) throw new RegraDeNegocioException("Reative o motorista antes de alterá-lo.");
        if (categoria.getDataArquivado() != null
                && (id == null || !motorista.getCategoria().getId().equals(categoriaId))) {
            throw new RegraDeNegocioException("A categoria está arquivada.");
        }
        motorista.setId(atual);
        motorista.setNome(nome);
        motorista.setTelefone(telefoneNormalizado);
        motorista.setCategoria(categoria);
        try {
            motoristas.saveAndFlush(motorista);
        } catch (DataIntegrityViolationException e) {
            if (causadaPor(e, "uk_motorista_telefone")) {
                throw new EntidadeDuplicadaException("Já existe um motorista com este telefone.");
            }
            throw e;
        }
        return resposta(motorista);
    }

    @Transactional(readOnly = true)
    public List<Atribuicao> atribuicoes(LocalDate data) {
        var atribuicoes = veiculos.findByDataOrderById(data);
        var atribuidos = atribuicoes.stream().filter(v -> v.getIdMotorista() != null).toList();
        var nomes = motoristas.findAllById(atribuidos.stream().map(v -> v.getIdMotorista()).distinct().toList())
                .stream().collect(Collectors.toMap(MotoristaJpa::getId, Function.identity()));
        return atribuidos.stream()
                .map(v -> {
                    var m = nomes.get(v.getIdMotorista());
                    if (m == null) {
                        throw new EntidadeNaoEncontradoException("Motorista atribuído não encontrado.");
                    }
                    return new Atribuicao(v.getId(), m.getId(), m.getNome(), v.getHorarioChegada());
                }).toList();
    }

    @Transactional(readOnly = true)
    public Atribuicao atribuicao(UUID veiculoId, LocalDate data) {
        if (data == null) throw new RegraDeNegocioException("Informe a data da viagem.");
        var veiculo = veiculos.findById(veiculoId)
                .filter(item -> data.equals(item.getData()))
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado nesta data."));
        if (veiculo.getIdMotorista() == null) {
            return new Atribuicao(veiculoId, null, null, veiculo.getHorarioChegada());
        }
        var motorista = motoristas.findById(veiculo.getIdMotorista())
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista atribuído não encontrado."));
        return new Atribuicao(veiculoId, motorista.getId(), motorista.getNome(), veiculo.getHorarioChegada());
    }

    @Transactional
    public void atribuir(UUID veiculoId, UUID motoristaId, UUID usuarioId) {
        atribuir(veiculoId, motoristaId, null, usuarioId);
    }

    @Transactional
    public void atribuir(UUID veiculoId, UUID motoristaId, LocalTime horarioChegada, UUID usuarioId) {
        var veiculo = veiculos.findById(veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (motoristaId != null) {
            var motorista = motoristas.bloquear(motoristaId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
            if (motorista.getDataArquivado() != null) {
                throw new RegraDeNegocioException("O motorista está arquivado.");
            }
        }

        UUID motoristaAnterior = veiculo.getIdMotorista();
        LocalTime chegadaAnterior = veiculo.getHorarioChegada();
        if (java.util.Objects.equals(motoristaAnterior, motoristaId)
                && java.util.Objects.equals(chegadaAnterior, horarioChegada)) {
            return;
        }
        if (veiculos.atribuirMotorista(veiculoId, motoristaId, horarioChegada) == 0) {
            throw new EntidadeNaoEncontradoException("Veículo não encontrado.");
        }
        if (java.util.Objects.equals(motoristaAnterior, motoristaId)) {
            auditoria.registrar(usuarioId, "VIAGEM", veiculoId,
                    "Horário de chegada da viagem atualizado", "horarioChegada", motoristaId);
            return;
        }
        String acao = motoristaId == null
                ? "Motorista removido da viagem"
                : motoristaAnterior == null ? "Motorista selecionado para a viagem" : "Motorista da viagem alterado";
        auditoria.registrar(usuarioId, "VIAGEM", veiculoId, acao, "motorista, horarioChegada",
                motoristaId != null ? motoristaId : motoristaAnterior);
    }

    @Transactional
    public void arquivarMotorista(UUID id, boolean arquivar) {
        var motorista = motoristas.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        motorista.setDataArquivado(arquivar ? LocalDateTime.now() : null);
    }

    @Transactional
    public void excluirMotorista(UUID id) {
        var motorista = motoristas.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        if (veiculos.existsByIdMotorista(id) || motoristas.possuiHistoricoFrota(id)) {
            throw new RegraDeNegocioException("Motorista vinculado a veículos não pode ser excluído; arquive-o.");
        }
        try {
            motoristas.delete(motorista);
            motoristas.flush();
        } catch (DataIntegrityViolationException e) {
            if (causadaPor(e, "fk_veiculo_motorista")) {
                throw new RegraDeNegocioException("Motorista vinculado a veículos não pode ser excluído; arquive-o.");
            }
            if (causadaPor(e, "fk_motorista_veiculo_motorista")) {
                throw new RegraDeNegocioException("Motorista vinculado a veículos não pode ser excluído; arquive-o.");
            }
            throw e;
        }
    }

    @Transactional
    public void arquivarCategoria(UUID id, boolean arquivar) {
        var categoria = categorias.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Categoria não encontrada."));
        categoria.setDataArquivado(arquivar ? LocalDateTime.now() : null);
    }

    @Transactional
    public void excluirCategoria(UUID id) {
        var categoria = categorias.bloquear(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Categoria não encontrada."));
        if (motoristas.existsByCategoriaId(id)) {
            throw new RegraDeNegocioException("Categoria vinculada a motoristas não pode ser excluída; arquive-a.");
        }
        try {
            categorias.delete(categoria);
            categorias.flush();
        } catch (DataIntegrityViolationException e) {
            if (causadaPor(e, "fk_motorista_categoria")) {
                throw new RegraDeNegocioException("Categoria vinculada a motoristas não pode ser excluída; arquive-a.");
            }
            throw e;
        }
    }

    private static Motorista resposta(MotoristaJpa m) {
        return new Motorista(m.getId(), m.getNome(), m.getTelefone(), m.getCategoria().getId(), m.getCategoria().getNome());
    }

    private static String validarNome(String nome, int maximo) {
        if (nome == null || nome.isBlank() || nome.trim().length() > maximo) {
            throw new RegraDeNegocioException("Informe um nome com até " + maximo + " caracteres.");
        }
        return nome.trim();
    }

    private static boolean causadaPor(Throwable e, String constraint) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(constraint)) return true;
        }
        return false;
    }
}
