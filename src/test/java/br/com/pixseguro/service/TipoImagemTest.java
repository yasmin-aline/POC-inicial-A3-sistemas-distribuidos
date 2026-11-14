package br.com.pixseguro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TipoImagemTest {

    @Test
    void reconhecePngJpegEWebp() {
        assertEquals("image/png", TipoImagem.detectar(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}));
        assertEquals("image/jpeg", TipoImagem.detectar(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertEquals("image/webp", TipoImagem.detectar(
                new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}));
    }

    @Test
    void rejeitaOutrosFormatosEEntradasInvalidas() {
        assertNull(TipoImagem.detectar("GIF89a......".getBytes()));
        assertNull(TipoImagem.detectar("%PDF-1.7".getBytes()));
        assertNull(TipoImagem.detectar(new byte[0]));
        assertNull(TipoImagem.detectar(null));
        // RIFF que não é WEBP (ex.: WAV)
        assertNull(TipoImagem.detectar(new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}));
    }
}
