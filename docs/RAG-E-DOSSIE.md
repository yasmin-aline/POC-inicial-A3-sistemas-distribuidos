# Base de conhecimento (RAG) e dossiê de contestação

O Sentinela Pix cobre os dois momentos de um golpe por Pix:

| Momento | Tela | O que faz |
|---|---|---|
| Antes de pagar | "Vou pagar" | A IA lê o print ou o texto, marca os trechos suspeitos e orienta, citando fontes. |
| Depois do Pix | "Caí no golpe" | A IA lê os prints e monta o dossiê para contestar o Pix no banco (MED): linha do tempo, valores, chaves, indícios, prazo e texto pronto. |

## Como o RAG funciona

1. **Base**: `src/main/resources/rag/conhecimento.json` (trechos curtos, cada um com id, categoria, texto, fonte e link). Os trechos de MED vêm do **Guia do MED, versão 4.1, do Banco Central**.
2. **Recuperação**: `rag/Indice.java` faz busca BM25 em memória (sem rede, sem custo, mesmo resultado para a mesma consulta).
3. **Geração com citação**: os trechos recuperados vão ao Gemini como REFERÊNCIAS numeradas por id. A IA devolve a orientação e os ids que usou.
4. **Verificação**: o servidor descarta ids que não foram entregues à IA. No dossiê, passo sem fonte válida é descartado; se sobrarem menos de 3, entram os próprios trechos oficiais.

Isso também corrige o erro de a IA chamar o golpe de "falsidade ideológica": o prompt proíbe enquadramento jurídico e a base tem um trecho dizendo que o app descreve fatos, não classifica crime.

## Dossiê (`POST /api/dossie`)

Multipart: `imagens` (1 a 3 prints, PNG/JPEG/WEBP, 5 MB cada), `dataDoPix` (aaaa-mm-dd, opcional), `valor` (opcional).

Etapas: leitura multimodal dos prints, conferência de cada dado na transcrição (selo "conferido no print" ou "conferir"), cálculo do prazo de 80 dias **por código**, recuperação das regras na base, orientações com fonte e texto de contestação **montado por código** só com dados conferidos.

Privacidade: nada é gravado em banco, disco ou log; as imagens vivem só na memória da requisição.
Erros: 400 (entrada), 413, 415, 422 (imagem sem conversa legível), 503 (IA indisponível).

## Como ampliar a base

Acrescente um objeto ao `conhecimento.json` (id único, categoria `med`, `prova`, `protecao`, `golpe` ou `juridico`, `fonte` e `url`). Trechos `oficial: true` precisam de link `https://`. Rodar `BaseConhecimentoTest` valida o formato.

## Limites assumidos

- A página "Vítima fez um Pix e caiu em um golpe" do BC só abre com JavaScript e não pôde ser lida automaticamente. Os trechos `prova-bo` e `prova-prints` seguem a orientação do BC sobre B.O. e provas; **confira o texto na página e ajuste se precisar**.
- As tipologias de golpe são critérios próprios do projeto (fonte "Sentinela Pix"); podem ser complementadas com a lista de golpes do BC.
- A busca é lexical (BM25). Para uma base muito maior, dá para trocar por embeddings sem mudar o restante.

## Testes

`BaseConhecimentoTest` (formato e busca), `DossieRegrasTest` (prazo, conferência, texto), `DossieApiTest` (endpoint de ponta a ponta com Gemini simulado, incluindo citação de fontes e descarte de ids inventados) e `dossie.spec.ts` no front.
