package br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;

public interface VeiculoAgendaRepository extends JpaRepository<VeiculoAgendaJpa, UUID> {

    List<VeiculoAgendaJpa> findByDataOrderById(LocalDate data);

    
    boolean existsByIdTipoVeiculo(UUID idTipoVeiculo);
    boolean existsByIdMotorista(UUID idMotorista);
    boolean existsByIdVeiculoFrota(UUID idVeiculoFrota);

    @Query("""
            SELECT COUNT(v) > 0 FROM VeiculoAgendaJpa v
            WHERE v.idMotorista = :motorista AND v.idVeiculoFrota = :veiculo
              AND v.data >= :inicio AND (:fim IS NULL OR v.data <= :fim)
            """)
    boolean existeViagemNoVinculo(@Param("motorista") UUID motorista, @Param("veiculo") UUID veiculo,
            @Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim);

    @Query("""
            SELECT v FROM VeiculoAgendaJpa v
            WHERE v.idMotorista = :motorista AND v.idTipoVeiculo = :tipo
              AND v.idVeiculoFrota IS NOT NULL AND v.id <> :atual
              AND (v.data < :data OR (v.data = :data AND :horario IS NOT NULL
                   AND v.horarioSaida IS NOT NULL AND v.horarioSaida < :horario))
            ORDER BY v.data DESC, v.horarioSaida DESC, v.id DESC
            """)
    List<VeiculoAgendaJpa> historicoVeiculos(@Param("motorista") UUID motorista,
            @Param("tipo") UUID tipo, @Param("data") LocalDate data,
            @Param("horario") java.time.LocalTime horario, @Param("atual") UUID atual);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VeiculoAgendaJpa v
            SET v.idMotorista = :motorista, v.horarioChegada = :horarioChegada
            WHERE v.id = :veiculo
            """)
    int atribuirMotorista(@Param("veiculo") UUID veiculo, @Param("motorista") UUID motorista,
            @Param("horarioChegada") java.time.LocalTime horarioChegada);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VeiculoAgendaJpa v
            SET v.saidaConfirmadaEm = :confirmadaEm,
                v.saidaConfirmadaPorId = :autorId
            WHERE v.id = :veiculo AND v.saidaConfirmadaEm IS NULL
            """)
    int confirmarSaida(
            @Param("veiculo") UUID veiculo,
            @Param("confirmadaEm") java.time.LocalDateTime confirmadaEm,
            @Param("autorId") UUID autorId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE VeiculoAgendaJpa v
            SET v.saidaConfirmadaEm = NULL, v.saidaConfirmadaPorId = NULL
            WHERE v.id = :veiculo AND v.saidaConfirmadaEm IS NOT NULL
            """)
    int desfazerConfirmacaoSaida(@Param("veiculo") UUID veiculo);
}
