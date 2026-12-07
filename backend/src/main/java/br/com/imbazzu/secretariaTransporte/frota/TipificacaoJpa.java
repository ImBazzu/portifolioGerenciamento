package br.com.imbazzu.secretariaTransporte.frota;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tipificacoes_infracao")
@Getter
@Setter
@NoArgsConstructor
public class TipificacaoJpa {
    @Id
    @Column(length = 20)
    private String codigo;

    @Column(nullable = false, length = 200)
    private String descricao;
}
