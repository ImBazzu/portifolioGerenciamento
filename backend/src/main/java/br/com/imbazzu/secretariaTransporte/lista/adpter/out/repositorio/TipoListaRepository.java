package br.com.imbazzu.secretariaTransporte.lista.adpter.out.repositorio;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.imbazzu.secretariaTransporte.lista.adpter.out.entidadeJpa.TipoListaJpa;

/**
 * Repositório do lado Command (escrita e carga do agregado).
 * As consultas de leitura ficam em {@link TipoListaQueryRepository}.
 */
public interface TipoListaRepository extends JpaRepository<TipoListaJpa, UUID> {

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM AgendamentoJpa a WHERE a.idLista = :id")
    boolean possuiAgendamentos(@Param("id") UUID id);

    @Query("SELECT CASE WHEN COUNT(v) > 0 THEN true ELSE false END FROM VeiculoAgendaJpa v WHERE v.idListaAbertura = :id")
    boolean possuiVeiculosAbertos(@Param("id") UUID id);
}
