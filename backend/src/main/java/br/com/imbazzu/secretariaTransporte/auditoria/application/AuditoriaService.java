package br.com.imbazzu.secretariaTransporte.auditoria.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia.AuditoriaEventoJpa;
import br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia.AuditoriaEventoRepository;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.repositorio.AgendamentoQueryRepository;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.out.repositorio.PessoaRepository;
import br.com.imbazzu.secretariaTransporte.pessoa.core.excecoes.PessoaNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.seguranca.usuario.adapter.out.persistencia.UsuarioJpaRepository;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.repositorio.TipoVeiculoQueryRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaEventoRepository eventos;
    private final UsuarioJpaRepository usuarios;
    private final PessoaRepository pessoas;
    private final AgendamentoQueryRepository agendamentos;
    private final VeiculoAgendaRepository veiculos;
    private final MotoristaRepository motoristas;
    private final TipoVeiculoQueryRepository tiposVeiculo;

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            UUID usuarioId,
            String entidadeTipo,
            UUID entidadeId,
            String acao,
            String camposAlterados) {
        registrar(usuarioId, entidadeTipo, entidadeId, acao, camposAlterados, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            UUID usuarioId,
            String entidadeTipo,
            UUID entidadeId,
            String acao,
            String camposAlterados,
            UUID motoristaId) {
        if (usuarioId == null) {
            throw new IllegalArgumentException("Usuário autor é obrigatório para registrar auditoria");
        }
        var evento = new AuditoriaEventoJpa();
        evento.setId(UUID.randomUUID());
        evento.setEntidadeTipo(entidadeTipo);
        evento.setEntidadeId(entidadeId);
        evento.setAcao(acao);
        evento.setCamposAlterados(camposAlterados);
        evento.setOcorridoEm(LocalDateTime.now());
        var usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuário autor não encontrado"));
        evento.setUsuarioId(usuarioId);
        evento.setUsuarioNome(usuario.getNome());
        switch (entidadeTipo) {
            case "PESSOA" -> evento.setPessoaCpf(pessoas.findById(entidadeId)
                    .orElseThrow(() -> new PessoaNaoEncontradoException(entidadeId)).getCpf());
            case "AGENDAMENTO" -> {
                var agendamento = agendamentos.findById(entidadeId)
                        .orElseThrow(() -> new EntidadeNaoEncontradoException("Agendamento não encontrado: " + entidadeId));
                evento.setDataReferencia(agendamento.getData());
                evento.setPessoaCpf(pessoas.findById(agendamento.getIdPessoa())
                        .orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada para auditoria")).getCpf());
                evento.setTipoVeiculoNome(tiposVeiculo.findById(agendamento.getIdTipoVeiculo())
                        .orElseThrow(() -> new IllegalArgumentException("Tipo de veículo não encontrado para auditoria")).getNome());
            }
            case "VIAGEM" -> {
                var veiculo = veiculos.findById(entidadeId)
                        .orElseThrow(() -> new IllegalArgumentException("Viagem não encontrada para auditoria"));
                evento.setDataReferencia(veiculo.getData());
                evento.setTipoVeiculoNome(veiculo.getNomeTipoVeiculo());
            }
            default -> throw new IllegalArgumentException("Tipo de entidade inválido para auditoria");
        }
        if (motoristaId != null) {
            evento.setMotoristaNome(motoristas.findById(motoristaId)
                    .orElseThrow(() -> new IllegalArgumentException("Motorista não encontrado para auditoria")).getNome());
        }
        eventos.save(evento);
    }

    @Transactional(readOnly = true)
    public AuditoriaPaginaResponse pesquisar(
            String entidadeTipo,
            String usuario,
            LocalDate inicio,
            LocalDate fim,
            int pagina,
            int tamanho) {
        if (pagina < 0 || tamanho < 1 || tamanho > 100) {
            throw new IllegalArgumentException("Parâmetros de paginação inválidos");
        }
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("A data final não pode anteceder a data inicial");
        }
        var inicioData = inicio == null ? null : inicio.atStartOfDay();
        var fimData = fim == null ? null : fim.plusDays(1).atStartOfDay();
        var resultado = eventos.pesquisar(
                entidadeTipo,
                usuario == null || usuario.isBlank() ? null : usuario.trim(),
                inicioData,
                fimData,
                PageRequest.of(pagina, tamanho, Sort.by(Sort.Direction.DESC, "ocorridoEm")));
        var conteudo = resultado.map(evento -> new AuditoriaEventoResponse(
                evento.getId(),
                evento.getEntidadeTipo(),
                evento.getEntidadeId(),
                evento.getAcao(),
                evento.getCamposAlterados(),
                evento.getOcorridoEm(),
                evento.getUsuarioNome(),
                evento.getPessoaCpf(),
                evento.getDataReferencia(),
                evento.getTipoVeiculoNome(),
                evento.getMotoristaNome())).getContent();
        return new AuditoriaPaginaResponse(
                conteudo, resultado.getNumber(), resultado.getTotalPages(), resultado.getTotalElements());
    }
}
