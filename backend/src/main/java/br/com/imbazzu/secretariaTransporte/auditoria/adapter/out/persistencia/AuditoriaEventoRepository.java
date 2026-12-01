package br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditoriaEventoRepository extends JpaRepository<AuditoriaEventoJpa, UUID> {

    @Query("""
            SELECT evento
            FROM AuditoriaEventoJpa evento
            WHERE (:entidadeTipo IS NULL OR evento.entidadeTipo = :entidadeTipo)
              AND (:usuario IS NULL OR LOWER(evento.usuarioNome) LIKE LOWER(CONCAT('%', :usuario, '%')))
              AND (:inicio IS NULL OR evento.ocorridoEm >= :inicio)
              AND (:fim IS NULL OR evento.ocorridoEm < :fim)
            """)
    Page<AuditoriaEventoJpa> pesquisar(
            @Param("entidadeTipo") String entidadeTipo,
            @Param("usuario") String usuario,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim,
            Pageable pageable);
}
