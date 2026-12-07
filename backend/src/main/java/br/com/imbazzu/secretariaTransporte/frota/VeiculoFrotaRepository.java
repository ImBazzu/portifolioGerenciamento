package br.com.imbazzu.secretariaTransporte.frota;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VeiculoFrotaRepository extends JpaRepository<VeiculoFrotaJpa, UUID> {
    List<VeiculoFrotaJpa> findAllByDataArquivadoIsNullOrderByPlacaAsc();
    List<VeiculoFrotaJpa> findAllByDataArquivadoIsNotNullOrderByPlacaAsc();
    boolean existsByPlacaAndIdNot(String placa, UUID id);
    boolean existsByRenavamAndIdNot(String renavam, UUID id);
    Optional<VeiculoFrotaJpa> findByPlaca(String placa);
    Optional<VeiculoFrotaJpa> findByRenavam(String renavam);
}
