package br.com.imbazzu.secretariaTransporte.frota;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MotoristaVeiculoRepository extends JpaRepository<MotoristaVeiculoJpa, UUID> {
    boolean existsByVeiculo_Id(UUID veiculoId);

    @Query("""
            SELECT mv FROM MotoristaVeiculoJpa mv
            JOIN FETCH mv.motorista m
            JOIN FETCH mv.veiculo v
            WHERE m.id = :motoristaId
            ORDER BY mv.inicioVigencia
            """)
    List<MotoristaVeiculoJpa> buscarHistoricoMotorista(@Param("motoristaId") UUID motoristaId);

    @Query("""
            SELECT mv FROM MotoristaVeiculoJpa mv
            JOIN FETCH mv.motorista m
            JOIN FETCH mv.veiculo v
            WHERE v.id = :veiculoId
            ORDER BY m.nome, mv.inicioVigencia
            """)
    List<MotoristaVeiculoJpa> buscarHistoricoVeiculo(@Param("veiculoId") UUID veiculoId);

    @Query("""
            SELECT DISTINCT m.id, m.nome
            FROM VeiculoAgendaJpa v
            JOIN MotoristaJpa m ON m.id = v.idMotorista
            WHERE v.idVeiculoFrota = :veiculoId AND v.data = :data
            ORDER BY m.nome
            """)
    List<Object[]> buscarMotoristasQueViajaram(
            @Param("veiculoId") UUID veiculoId,
            @Param("data") LocalDate data);
}
