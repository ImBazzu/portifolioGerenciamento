package br.com.imbazzu.secretariaTransporte.auditoria.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia.AuditoriaEventoJpa;
import br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia.AuditoriaEventoRepository;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.entidadeJpa.AgendamentoJpa;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.repositorio.AgendamentoQueryRepository;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaJpa;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.out.entidadeJpa.PessoaJpa;
import br.com.imbazzu.secretariaTransporte.pessoa.adpter.out.repositorio.PessoaRepository;
import br.com.imbazzu.secretariaTransporte.seguranca.usuario.adapter.out.persistencia.UsuarioJpaEntity;
import br.com.imbazzu.secretariaTransporte.seguranca.usuario.adapter.out.persistencia.UsuarioJpaRepository;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.entidadeJpa.TipoVeiculoJpa;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.repositorio.TipoVeiculoQueryRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;

class AuditoriaServiceTest {

    private final AuditoriaEventoRepository eventos = mock(AuditoriaEventoRepository.class);
    private final UsuarioJpaRepository usuarios = mock(UsuarioJpaRepository.class);
    private final PessoaRepository pessoas = mock(PessoaRepository.class);
    private final AgendamentoQueryRepository agendamentos = mock(AgendamentoQueryRepository.class);
    private final VeiculoAgendaRepository veiculos = mock(VeiculoAgendaRepository.class);
    private final MotoristaRepository motoristas = mock(MotoristaRepository.class);
    private final TipoVeiculoQueryRepository tiposVeiculo = mock(TipoVeiculoQueryRepository.class);
    private final AuditoriaService service = new AuditoriaService(eventos, usuarios, pessoas, agendamentos, veiculos, motoristas, tiposVeiculo);

    @Test
    void registraContextoDaViagemEMotoristaNoMomentoDaAcao() {
        var usuarioId = UUID.randomUUID();
        var usuario = mock(UsuarioJpaEntity.class);
        when(usuario.getNome()).thenReturn("Operador");
        when(usuarios.findById(usuarioId)).thenReturn(Optional.of(usuario));
        var viagemId = UUID.randomUUID();
        var motoristaId = UUID.randomUUID();
        var viagem = new VeiculoAgendaJpa();
        viagem.setData(LocalDate.of(2026, 12, 4));
        viagem.setNomeTipoVeiculo("Van");
        var motorista = new MotoristaJpa();
        motorista.setNome("João");
        when(veiculos.findById(viagemId)).thenReturn(Optional.of(viagem));
        when(motoristas.findById(motoristaId)).thenReturn(Optional.of(motorista));

        service.registrar(usuarioId, "VIAGEM", viagemId,
                "Motorista selecionado para a viagem", "motorista", motoristaId);

        var captor = ArgumentCaptor.forClass(AuditoriaEventoJpa.class);
        verify(eventos).save(captor.capture());
        assertEquals(usuarioId, captor.getValue().getUsuarioId());
        assertEquals("Operador", captor.getValue().getUsuarioNome());
        assertEquals("motorista", captor.getValue().getCamposAlterados());
        assertEquals("Motorista selecionado para a viagem", captor.getValue().getAcao());
        assertEquals(LocalDate.of(2026, 12, 4), captor.getValue().getDataReferencia());
        assertEquals("Van", captor.getValue().getTipoVeiculoNome());
        assertEquals("João", captor.getValue().getMotoristaNome());
    }

    @Test
    void registraCpfDataETipoDoAgendamentoNoMomentoDaAcao() {
        var usuarioId = UUID.randomUUID();
        var pessoaId = UUID.randomUUID();
        var agendamentoId = UUID.randomUUID();
        var tipoId = UUID.randomUUID();
        var usuario = mock(UsuarioJpaEntity.class);
        when(usuarios.findById(usuarioId)).thenReturn(Optional.of(usuario));
        var pessoa = new PessoaJpa();
        pessoa.setCpf("52998224725");
        when(pessoas.findById(pessoaId)).thenReturn(Optional.of(pessoa));
        var agendamento = new AgendamentoJpa();
        agendamento.setIdPessoa(pessoaId);
        agendamento.setIdTipoVeiculo(tipoId);
        agendamento.setData(LocalDate.of(2026, 12, 5));
        when(agendamentos.findById(agendamentoId)).thenReturn(Optional.of(agendamento));
        var tipo = new TipoVeiculoJpa();
        tipo.setNome("Van");
        when(tiposVeiculo.findById(tipoId)).thenReturn(Optional.of(tipo));

        service.registrar(usuarioId, "PESSOA", pessoaId, "Pessoa excluída", "registro");
        service.registrar(usuarioId, "AGENDAMENTO", agendamentoId, "Agendamento excluído", "registro");
        tipo.setNome("Ônibus");

        var captor = ArgumentCaptor.forClass(AuditoriaEventoJpa.class);
        verify(eventos, org.mockito.Mockito.times(2)).save(captor.capture());
        assertEquals("52998224725", captor.getAllValues().get(0).getPessoaCpf());
        assertEquals("52998224725", captor.getAllValues().get(1).getPessoaCpf());
        assertEquals(LocalDate.of(2026, 12, 5), captor.getAllValues().get(1).getDataReferencia());
        assertEquals("Van", captor.getAllValues().get(1).getTipoVeiculoNome());
    }

    @Test
    void pesquisaRetornaAutorEAplicaFiltrosDeDataEAcesso() {
        var evento = new AuditoriaEventoJpa();
        evento.setId(UUID.randomUUID());
        evento.setEntidadeTipo("PESSOA");
        evento.setEntidadeId(UUID.randomUUID());
        evento.setAcao("Pessoa cadastrada");
        evento.setCamposAlterados("nome");
        evento.setOcorridoEm(LocalDateTime.of(2026, 12, 1, 10, 15));
        evento.setUsuarioNome("Operador");
        evento.setPessoaCpf("52998224725");
        when(eventos.pesquisar(
                eq("PESSOA"), eq("Operador"), any(LocalDateTime.class), any(LocalDateTime.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(evento), PageRequest.of(0, 10), 1));

        var resultado = service.pesquisar(
                "PESSOA", "Operador", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), 0, 10);

        assertEquals(1, resultado.totalElements());
        assertEquals("Operador", resultado.content().getFirst().usuarioNome());
        assertEquals("nome", resultado.content().getFirst().camposAlterados());
        assertEquals("52998224725", resultado.content().getFirst().pessoaCpf());
        verify(eventos).pesquisar(
                eq("PESSOA"), eq("Operador"),
                eq(LocalDate.of(2026, 12, 1).atStartOfDay()),
                eq(LocalDate.of(2026, 12, 2).atStartOfDay()),
                any(PageRequest.class));
    }
}
