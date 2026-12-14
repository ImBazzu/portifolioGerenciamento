package br.com.imbazzu.secretariaTransporte.frota;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ObservacaoVeiculoRepository extends JpaRepository<ObservacaoVeiculoJpa, UUID> {
    @Query("""
            SELECT o FROM ObservacaoVeiculoJpa o
            WHERE o.veiculoId = :veiculoId
              AND LOCATE(LOWER(:busca), LOWER(o.observacao)) > 0
              AND (:inicio IS NULL OR o.data >= :inicio)
              AND (:fim IS NULL OR o.data <= :fim)
            ORDER BY o.data DESC, o.id DESC
            """)
    Page<ObservacaoVeiculoJpa> buscar(@Param("veiculoId") UUID veiculoId, @Param("busca") String busca,
            @Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim, Pageable pageable);
    Optional<ObservacaoVeiculoJpa> findByIdAndVeiculoId(UUID id, UUID veiculoId);
    boolean existsByVeiculoId(UUID veiculoId);
}
