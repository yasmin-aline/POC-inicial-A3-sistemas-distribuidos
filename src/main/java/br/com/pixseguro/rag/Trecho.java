package br.com.pixseguro.rag;

/**
 * Um pedaço da base de conhecimento: um fato curto, com a fonte de onde veio.
 *
 * @param id        identificador estável, usado pela IA para citar a fonte
 * @param categoria med, prova, protecao, golpe ou juridico
 * @param palavras  termos extras que ajudam a busca (pode ser nulo)
 * @param oficial   true quando o texto vem de documento do Banco Central
 */
public record Trecho(String id, String titulo, String categoria, String texto, String fonte, String url,
                     boolean oficial, String palavras) {}
