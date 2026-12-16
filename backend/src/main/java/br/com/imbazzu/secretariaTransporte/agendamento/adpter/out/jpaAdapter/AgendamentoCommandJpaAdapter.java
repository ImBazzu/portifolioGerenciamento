package br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.jpaAdapter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.entidadeJpa.AgendamentoJpa;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.entidadeJpa.DiaAgendamentoJpa;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.repositorio.AgendamentoRepository;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.repositorio.DiaAgendamentoRepository;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoCommandPorta;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.EntityManager;
import br.com.imbazzu.secretariaTransporte.seguranca.usuario.adapter.out.persistencia.UsuarioJpaEntity;

@Repository
@RequiredArgsConstructor
public class AgendamentoCommandJpaAdapter implements AgendamentoCommandPorta {

    private final AgendamentoRepository agendamentoRepository;
    private final DiaAgendamentoRepository diaRepository;
    private final VeiculoAgendaRepository veiculoRepository;
    private final EntityManager entityManager;

    @Override
    @Transactional
    public void abrirDia(LocalDate data) {
        var dia = new DiaAgendamentoJpa();
        dia.setData(data);
        dia.setAbertoEm(LocalDateTime.now());
        diaRepository.saveAndFlush(dia);
    }

    @Override
    @Transactional
    public UUID salvar(Agendamento agendamento) {
        diaRepository.criarSeAusente(agendamento.getData());
        var entidade = agendamentoRepository.findById(agendamento.getId()).orElseGet(() -> {
            var novo = new AgendamentoJpa();
            if (agendamento.getAutorId() != null) {
                novo.setAutor(entityManager.getReference(UsuarioJpaEntity.class, agendamento.getAutorId()));
            }
            return novo;
        });
        entidade.setId(agendamento.getId());
        entidade.setData(agendamento.getData());
        entidade.setIdPessoa(agendamento.getIdPessoa());
        entidade.setIdLista(agendamento.getIdLista());
        entidade.setIdRegraCadastro(agendamento.getIdRegraCadastro());
        entidade.setIdTipoVeiculo(agendamento.getIdTipoVeiculo());
        entidade.setIdDestino(agendamento.getIdDestino());
        entidade.setTempoViagem(agendamento.getTempoViagem());
        entidade.setTolerancia(agendamento.getToleranciaSeparacao());
        entidade.setHorarioChegada(agendamento.getHorarioChegada());
        entidade.setBuscarNaResidencia(agendamento.isBuscarNaResidencia());
        entidade.setAcompanhantes(agendamento.getAcompanhantes());
        entidade.setObservacao(agendamento.getObservacao());
        entidade.setIdVeiculoAberto(agendamento.getIdVeiculoAberto());
        return agendamentoRepository.saveAndFlush(entidade).getId();
    }

    @Override
    @Transactional
    public void deletar(UUID id) {
        agendamentoRepository.deleteById(id);
    }

    @Override
    @Transactional
    public boolean cancelar(UUID id, LocalDateTime canceladoEm, String motivo, UUID autorId) {
        return agendamentoRepository.cancelar(id, canceladoEm, motivo, autorId) == 1;
    }

    @Override
    @Transactional
    public boolean confirmarSaidaVeiculo(UUID id, LocalDateTime confirmadaEm, UUID autorId) {
        return veiculoRepository.confirmarSaida(id, confirmadaEm, autorId) == 1;
    }

    @Override
    @Transactional
    public boolean desfazerConfirmacaoSaidaVeiculo(UUID id) {
        return veiculoRepository.desfazerConfirmacaoSaida(id) == 1;
    }

    @Override
    @Transactional
    public VeiculoAberto salvar(VeiculoAberto veiculo) {
        diaRepository.criarSeAusente(veiculo.data());
        var entidade = veiculoRepository.findById(veiculo.id()).orElseGet(VeiculoAgendaJpa::new);
        entidade.setId(veiculo.id());
        entidade.setData(veiculo.data());
        entidade.setIdTipoVeiculo(veiculo.idTipoVeiculo());
        entidade.setNomeTipoVeiculo(veiculo.nomeTipoVeiculo());
        entidade.setCapacidade(veiculo.capacidade());
        entidade.setIdentificacao(veiculo.identificacao());
        entidade.setHorarioSaida(veiculo.horarioSaida());
        entidade.setHorarioSaidaCalculado(veiculo.horarioSaidaCalculado());
        entidade.setFinalidadeAbertura(veiculo.finalidadeAbertura());
        entidade.setIdListaAbertura(veiculo.idListaAbertura());
        veiculoRepository.saveAndFlush(entidade);
        return veiculo;
    }

    @Override
    @Transactional
    public void deletarVeiculo(UUID id) {
        veiculoRepository.deleteById(id);
    }
}
