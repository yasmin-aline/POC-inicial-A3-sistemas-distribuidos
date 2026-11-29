package br.com.pixseguro.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SemTravessaoTest {

    @Test
    void trocaTravessaoEntreEspacosPorVirgulaEEmIntervaloPorHifen() {
        assertEquals("{\"texto\":\"Pare, ligue para o banco\"}",
                AnalisadorGemini.semTravessao("{\"texto\":\"Pare \u2014 ligue para o banco\"}"));
        assertEquals("{\"texto\":\"de 10-20 dias\"}",
                AnalisadorGemini.semTravessao("{\"texto\":\"de 10\u201320 dias\"}"));
    }
}
