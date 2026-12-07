package br.com.imbazzu.secretariaTransporte.frota;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MultaRepository extends JpaRepository<MultaJpa, UUID> {
    List<MultaJpa> findAllByDataArquivadoIsNullOrderByDataInfracaoDescHoraInfracaoDescIdDesc();
    List<MultaJpa> findAllByDataArquivadoIsNotNullOrderByDataInfracaoDescHoraInfracaoDescIdDesc();
    boolean existsByVeiculoId(UUID veiculoId);
}
