/**
 * Marca, na conversa lida do print, os trechos que costumam aparecer em golpes e explica cada um.
 * É uma lista local de padrões: serve para mostrar ONDE está o sinal. A decisão de risco continua
 * sendo da API (IA + regras). Nenhum texto vira HTML: o resultado é só uma lista de pedaços de texto.
 */
export interface Padrao {
  id: string;
  titulo: string;
  explicacao: string;
  regex: RegExp;
}

export interface Segmento {
  texto: string;
  marca: number | null;
}

export interface Marca {
  n: number;
  titulo: string;
  explicacao: string;
}

export interface Anotacao {
  segmentos: Segmento[];
  marcas: Marca[];
}

export const PADROES: Padrao[] = [
  {
    id: 'numero-novo',
    titulo: 'Número novo',
    explicacao: 'Golpistas dizem ter trocado de telefone para você não desconfiar de um contato desconhecido.',
    regex: /mudei de n[uú]mero|n[uú]mero novo|(novo|outro) n[uú]mero|troquei (o|de) (n[uú]mero|celular|telefone)/gi,
  },
  {
    id: 'desculpa',
    titulo: 'Desculpa pronta',
    explicacao: '“Celular quebrado” ou “conta bloqueada” explicam por que a pessoa não pode ligar nem mandar áudio.',
    regex: /(celular|telefone|aparelho) (quebr|estrag|perd|roub)\w*|(quebrou|estragou|perdi|roubaram) (o |meu )?(celular|telefone)|conta (bloqueada|travada)/gi,
  },
  {
    id: 'urgencia',
    titulo: 'Urgência',
    explicacao: 'A pressa tira o tempo de você conferir se a história é verdadeira.',
    regex: /urgente|urg[eê]ncia|agora mesmo|o quanto antes|s[oó] hoje|vence hoje|hoje ainda|preciso (j[aá]|agora)/gi,
  },
  {
    id: 'pedido-pix',
    titulo: 'Pedido de Pix',
    explicacao: 'Pedido de dinheiro por Pix para uma chave que você não conhece. O Pix é imediato e difícil de desfazer.',
    regex: /pix (de|no valor de) r\$ ?\d[\d.,]*|(faz|fazer|manda|mandar|envia|enviar)( um| uma)? pix|r\$ ?\d[\d.,]*|(pra|para|nessa|nesta) (essa |esta )?chave/gi,
  },
  {
    id: 'evita-confirmar',
    titulo: 'Evita a confirmação',
    explicacao: 'Impedir ligação ou vídeo impede você de ouvir a voz de verdade e confirmar a identidade.',
    regex: /n[aã]o (liga|ligue|me liga)( agora| a[ií])?|n[aã]o (posso|consigo) (falar|atender|ligar)|(estou|to|tô) em reuni[aã]o|n[aã]o d[aá] pra (ligar|falar)|s[oó] por mensagem/gi,
  },
  {
    id: 'devolucao',
    titulo: 'Promessa de devolver',
    explicacao: '“Te devolvo amanhã” faz o pedido parecer pequeno e sem risco.',
    regex: /(te |eu )?devolvo( amanh[aã]| depois)?|pago (amanh[aã]|depois)/gi,
  },
  {
    id: 'boleto',
    titulo: 'Boleto com prazo',
    explicacao: 'Um boleto que “vence hoje” cria pressa e justifica um valor alto.',
    regex: /boleto/gi,
  },
  {
    id: 'codigo',
    titulo: 'Pedido de código ou senha',
    explicacao: 'Nenhum banco nem familiar pede código de verificação, token ou senha por mensagem.',
    regex: /c[oó]digo (de verifica[cç][aã]o|que (chegou|enviei|recebeu))|\btoken\b|\bsenha\b|\bcvv\b/gi,
  },
  {
    id: 'link',
    titulo: 'Link para clicar',
    explicacao: 'Links recebidos por mensagem podem levar a páginas falsas que roubam seus dados.',
    regex: /https?:\/\/\S+|\bwww\.\S+|clique (no|nesse|neste) link|acesse (o|esse|este) link/gi,
  },
];

interface Ocorrencia {
  inicio: number;
  fim: number;
  padrao: string;
}

export function anotar(texto: string, padroes: Padrao[] = PADROES): Anotacao {
  const todas: Ocorrencia[] = [];
  for (const p of padroes) {
    for (const m of texto.matchAll(p.regex)) {
      if (m[0].length > 0) {
        todas.push({ inicio: m.index, fim: m.index + m[0].length, padrao: p.id });
      }
    }
  }
  // Em caso de sobreposição vale o trecho que começa antes (e, empatando, o mais longo).
  todas.sort((a, b) => a.inicio - b.inicio || b.fim - a.fim);
  const validas: Ocorrencia[] = [];
  let ultimoFim = 0;
  for (const o of todas) {
    if (o.inicio >= ultimoFim) {
      validas.push(o);
      ultimoFim = o.fim;
    }
  }

  const numeros = new Map<string, number>();
  const marcas: Marca[] = [];
  const segmentos: Segmento[] = [];
  let cursor = 0;
  for (const o of validas) {
    if (o.inicio > cursor) {
      segmentos.push({ texto: texto.slice(cursor, o.inicio), marca: null });
    }
    let n = numeros.get(o.padrao);
    if (n === undefined) {
      n = numeros.size + 1;
      numeros.set(o.padrao, n);
      const padrao = padroes.find((p) => p.id === o.padrao)!;
      marcas.push({ n, titulo: padrao.titulo, explicacao: padrao.explicacao });
    }
    segmentos.push({ texto: texto.slice(o.inicio, o.fim), marca: n });
    cursor = o.fim;
  }
  if (cursor < texto.length) {
    segmentos.push({ texto: texto.slice(cursor), marca: null });
  }
  return { segmentos, marcas };
}
