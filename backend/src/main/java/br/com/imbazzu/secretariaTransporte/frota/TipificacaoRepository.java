package br.com.imbazzu.secretariaTransporte.frota;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TipificacaoRepository extends JpaRepository<TipificacaoJpa, String> {
    List<TipificacaoJpa> findAllByOrderByCodigoAsc();
}
