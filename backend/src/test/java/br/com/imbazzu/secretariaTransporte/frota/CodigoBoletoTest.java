package br.com.imbazzu.secretariaTransporte.frota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;

class CodigoBoletoTest {
    @Test
    void converteLinhaDigitavelBancariaERejeitaDigitoAlterado() {
        String linha = "00190.50095 40144.816069 06809.350314 3 37370000000100";
        String barras = "00193373700000001000500940144816060680935031";
        assertEquals(barras, CodigoBoleto.normalizar(linha));
        assertEquals(barras, CodigoBoleto.normalizar(barras));
        assertThrows(RegraDeNegocioException.class,
                () -> CodigoBoleto.normalizar("00190.50096 40144.816069 06809.350314 3 37370000000100"));
        assertThrows(RegraDeNegocioException.class,
                () -> CodigoBoleto.normalizar("00194373700000001000500940144816060680935031"));
        assertNull(CodigoBoleto.normalizar(""));
    }

    @Test
    void converteArrecadacaoNosModulosDezEOnze() {
        assertEquals("83620000000667800481001809756573100158963608",
                CodigoBoleto.normalizar("836200000005 667800481000 180975657313 001589636081"));
        assertEquals("84890000000404201622018060519042958603411122",
                CodigoBoleto.normalizar("848900000002404201622015806051904292586034111220"));
        assertThrows(RegraDeNegocioException.class,
                () -> CodigoBoleto.normalizar("836200000005667800481800180975657313001589636081"));
        assertThrows(RegraDeNegocioException.class,
                () -> CodigoBoleto.normalizar("848900000002404201622015809051904292586034111220"));
    }
}
