package br.com.pixseguro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.pixseguro.web.DossieDtos.ChavePix;
import br.com.pixseguro.web.DossieDtos.Evento;
import br.com.pixseguro.web.DossieDtos.Prazo;
import br.com.pixseguro.web.DossieDtos.Valor;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class DossieRegrasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 29);

    @Test
    void semDataNaoCalculaPrazo() {
        Prazo p = DossieRegras.prazo(null, HOJE);
        assertEquals("sem_data", p.status());
        assertNull(p.limite());
    }

    @Test
    void trintaEUmDiasDepoisAindaRestamQuarentaENoveDias() {
        Prazo p = DossieRegras.prazo(HOJE.minusDays(31), HOJE);
        assertEquals("dentro_do_prazo", p.status());
        assertEquals(49L, p.diasRestantes());
        assertEquals(HOJE.minusDays(31).plusDays(80).toString(), p.limite());
    }

    @Test
    void oOitentesimoDiaEhOUltimo() {
        assertEquals("ultimo_dia", DossieRegras.prazo(HOJE.minusDays(80), HOJE).status());
    }

    @Test
    void depoisDeOitentaDiasEstaVencido() {
        Prazo p = DossieRegras.prazo(HOJE.minusDays(81), HOJE);
        assertEquals("vencido", p.status());
        assertTrue(p.diasRestantes() < 0);
    }

    @Test
    void dataFuturaEhInvalida() {
        assertEquals("data_invalida", DossieRegras.prazo(HOJE.plusDays(1), HOJE).status());
    }

    @Test
    void valorSoCasaComONumeroInteiroCompleto() {
        assertTrue(DossieRegras.valorAparece("R$ 980,00", "Faz um Pix de R$ 980 urgente"));
        assertTrue(DossieRegras.valorAparece("R$ 1.500,00", "mandei R$ 1500 ontem"));
        assertFalse(DossieRegras.valorAparece("R$ 15", "pediu R$ 150"));
        assertFalse(DossieRegras.valorAparece("sem número", "R$ 150"));
    }

    @Test
    void chaveEIndicioIgnoramFormatacao() {
        assertTrue(DossieRegras.aparece("(11) 99999-0000", "chave 11999990000 por favor"));
        assertTrue(DossieRegras.aparece("MUDEI DE NUMERO", "Oi mãe, mudei de número."));
        assertFalse(DossieRegras.aparece("fake@x.com", "Oi mãe, mudei de número."));
    }

    @Test
    void textoDeContestacaoUsaOsDadosEMarcaOQueFalta() {
        String t = DossieRegras.textoContestacao("29/10/2026", null, "Alguém se passou pela filha.",
                List.of(new Evento("10:20", "Pediu o Pix")),
                List.of(new Valor("R$ 980,00", "", true)),
                List.of(new ChavePix("11999990000", "TELEFONE", "", true)),
                List.of(), List.of());
        assertTrue(t.contains("Data do Pix: 29/10/2026"));
        assertTrue(t.contains("Valor: R$ 980,00"));
        assertTrue(t.contains("11999990000 (TELEFONE)"));
        assertTrue(t.contains("10:20: Pediu o Pix"));
        assertTrue(t.contains("ID da transação (E2E, no comprovante): [preencha]"));
        assertTrue(t.contains("Mecanismo Especial de Devolução (MED)"));
    }

    @Test
    void valorInformadoPelaPessoaTemPrioridade() {
        String t = DossieRegras.textoContestacao(null, "R$ 10.000", "x", List.of(),
                List.of(new Valor("R$ 980,00", "", true)), List.of(), List.of(), List.of());
        assertTrue(t.contains("Valor: R$ 10.000"));
        assertTrue(t.contains("Data do Pix: [preencha]"));
    }

    @Test
    void validaDataEValorDeEntrada() {
        assertEquals(LocalDate.of(2026, 10, 29), DossieService.lerData("2026-10-29"));
        assertNull(DossieService.lerData(" "));
        assertEquals("R$ 980,00", DossieService.lerValor("980,00"));
        assertEquals("R$ 10.000", DossieService.lerValor("R$ 10.000"));
    }
}
