package br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.repositorio;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.imbazzu.secretariaTransporte.agendamento.adpter.out.entidadeJpa.DiaAgendamentoJpa;

public interface DiaAgendamentoRepository extends JpaRepository<DiaAgendamentoJpa, LocalDate> {
    @Modifying
    @Query(value = "INSERT INTO dias_agendamento (data, aberto_em) VALUES (:data, CURRENT_TIMESTAMP) "
            + "ON DUPLICATE KEY UPDATE data = data", nativeQuery = true)
    void criarSeAusente(@Param("data") LocalDate data);
}
