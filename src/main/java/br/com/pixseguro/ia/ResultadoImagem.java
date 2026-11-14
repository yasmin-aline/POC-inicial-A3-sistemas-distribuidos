package br.com.pixseguro.ia;

/**
 * Retorno da leitura de um print. Quando {@code legivel} é false não há análise
 * e {@code motivo} explica o que a IA percebeu (ex.: imagem borrada ou sem conversa).
 */
public record ResultadoImagem(boolean legivel, String textoExtraido, ResultadoAnalise analise, String motivo) {}
