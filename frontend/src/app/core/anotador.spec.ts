import { describe, expect, it } from 'vitest';
import { anotar } from './anotador';

describe('anotar', () => {
  it('devolve o texto inteiro sem marcas quando não há padrão', () => {
    const r = anotar('Oi, tudo bem? Almoço amanhã?');
    expect(r.marcas).toEqual([]);
    expect(r.segmentos).toEqual([{ texto: 'Oi, tudo bem? Almoço amanhã?', marca: null }]);
  });

  it('marca os trechos de um golpe do falso parente e numera por ordem de aparição', () => {
    const t = 'Oi mãe, mudei de número. Meu celular quebrou. Faz um Pix de R$ 980 urgente, não liga agora.';
    const r = anotar(t);
    expect(r.marcas.map((m) => m.titulo)).toEqual([
      'Número novo',
      'Desculpa pronta',
      'Pedido de Pix',
      'Urgência',
      'Evita a confirmação',
    ]);
    // a concatenação dos segmentos reproduz o texto original
    expect(r.segmentos.map((s) => s.texto).join('')).toBe(t);
  });

  it('reaproveita o número quando o mesmo padrão aparece duas vezes', () => {
    const r = anotar('Pix urgente. Preciso agora mesmo, é urgente.');
    const urgencia = r.marcas.find((m) => m.titulo === 'Urgência')!;
    const usos = r.segmentos.filter((s) => s.marca === urgencia.n);
    expect(usos.length).toBeGreaterThanOrEqual(2);
    expect(r.marcas.filter((m) => m.titulo === 'Urgência').length).toBe(1);
  });

  it('não deixa trechos sobrepostos', () => {
    const r = anotar('não liga agora, estou em reunião');
    const joined = r.segmentos.map((s) => s.texto).join('');
    expect(joined).toBe('não liga agora, estou em reunião');
    expect(r.segmentos.filter((s) => s.marca !== null).length).toBe(2);
  });

  it('não interpreta HTML: só devolve pedaços de texto', () => {
    const t = '<img src=x onerror=alert(1)> faz um pix urgente';
    const r = anotar(t);
    expect(r.segmentos.map((s) => s.texto).join('')).toBe(t);
  });

  it('é indiferente a maiúsculas e acentos comuns', () => {
    const r = anotar('MUDEI DE NUMERO');
    expect(r.marcas[0]?.titulo).toBe('Número novo');
  });
});
