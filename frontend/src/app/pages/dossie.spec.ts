import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { Dossie } from './dossie';
import { Dossie as DossieDados, aparenciaDoPrazo, formatarDataBr } from '../core/dossie.service';

const RESPOSTA: DossieDados = {
  tipoGolpe: 'falso_parente',
  tipoGolpeRotulo: 'Golpe do falso parente ou amigo',
  resumo: 'Alguém se passou pela filha e pediu um Pix urgente.',
  linhaDoTempo: [{ quando: '10:20', evento: 'Diz ter trocado de número' }],
  valores: [{ valor: 'R$ 980,00', contexto: 'pedido urgente', verificado: true }],
  chavesPix: [{ chave: 'inventada@x.com', tipo: 'EMAIL', contexto: '', verificado: false }],
  contatos: [],
  indicios: [{ descricao: 'Diz ter trocado de número', trecho: 'mudei de número', verificado: true }],
  prazo: { status: 'dentro_do_prazo', dataPix: '2026-10-29', limite: '2027-01-17', diasRestantes: 49, mensagem: 'Você está dentro do prazo.' },
  orientacoes: [
    { titulo: 'Conteste no app do banco', texto: 'Abra a área Pix.', fontes: ['med-autoatendimento'] },
    { titulo: 'Registre o B.O.', texto: 'Anexe os prints.', fontes: ['prova-bo'] },
  ],
  orientacoesPorIa: true,
  textoContestacao: 'Assunto: Contestação de Pix por golpe (MED)',
  fontes: [
    { id: 'med-autoatendimento', titulo: 'Contestar pelo aplicativo do banco', fonte: 'Guia do MED', url: 'https://www.bcb.gov.br/x.pdf', oficial: true },
    { id: 'prova-bo', titulo: 'Registrar boletim de ocorrência', fonte: 'FAQ BC', url: '', oficial: true },
  ],
  textoExtraido: 'Oi mãe',
  aviso: 'A IA pode errar.',
};

function png(): File {
  return new File([new Uint8Array([137, 80, 78, 71])], 'print.png', { type: 'image/png' });
}

describe('Dossie (tela)', () => {
  function criar() {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const fixture = TestBed.createComponent(Dossie);
    fixture.detectChanges();
    return { fixture, http: TestBed.inject(HttpTestingController), comp: fixture.componentInstance as any };
  }

  it('começa pedindo os prints e deixa o botão desligado', () => {
    const { fixture } = criar();
    const botao = Array.from(fixture.nativeElement.querySelectorAll('button')).find((b: any) => b.textContent.includes('Montar meu dossiê')) as HTMLButtonElement;
    expect(botao.disabled).toBe(true);
  });

  it('envia os prints e mostra prazo, linha do tempo, orientações com fonte e selos de conferência', async () => {
    const { fixture, http, comp } = criar();
    comp.adicionar([png()]);
    comp.data.set('2026-10-29');
    comp.valor.set('980,00');
    const promessa = comp.montar();

    const req = http.expectOne('/api/dossie');
    expect(req.request.method).toBe('POST');
    const corpo = req.request.body as FormData;
    expect(corpo.getAll('imagens').length).toBe(1);
    expect(corpo.get('dataDoPix')).toBe('2026-10-29');
    expect(corpo.get('valor')).toBe('980,00');
    req.flush(RESPOSTA);
    await promessa;
    fixture.detectChanges();

    const html: string = fixture.nativeElement.textContent;
    expect(html).toContain('Dentro do prazo');
    expect(html).toContain('49 dias');
    expect(html).toContain('Diz ter trocado de número');
    expect(html).toContain('Conteste no app do banco');
    expect(html).toContain('[1]');
    expect(html).toContain('conferido no print');
    expect(html).toContain('conferir');
    const link = fixture.nativeElement.querySelector('a[href="https://www.bcb.gov.br/x.pdf"]');
    expect(link).not.toBeNull();
    expect(link.getAttribute('rel')).toContain('noopener');
    expect((fixture.nativeElement.querySelector('#texto-banco') as HTMLTextAreaElement).value).toContain('Contestação de Pix');
  });

  it('mostra o erro da API sem esconder os prints escolhidos', async () => {
    const { fixture, http, comp } = criar();
    comp.adicionar([png()]);
    const promessa = comp.montar();
    http.expectOne('/api/dossie').flush({ detail: 'IA fora do ar' }, { status: 503, statusText: 'Service Unavailable' });
    await promessa;
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('A leitura por IA está indisponível');
    expect(comp.previas().length).toBe(1);
  });

  it('recusa arquivo que não é imagem e mais de 3 prints', () => {
    const { comp } = criar();
    comp.adicionar([new File(['x'], 'a.pdf', { type: 'application/pdf' })]);
    expect(comp.erro().titulo).toBe('Formato não suportado');
    comp.adicionar([png(), png(), png(), png()]);
    expect(comp.previas().length).toBe(3);
    expect(comp.erro().titulo).toBe('Limite de prints');
  });
});

describe('prazo', () => {
  it('traduz cada situação em rótulo e classe', () => {
    expect(aparenciaDoPrazo('vencido').classe).toBe('prazo--vencido');
    expect(aparenciaDoPrazo('dentro_do_prazo').rotulo).toBe('Dentro do prazo');
    expect(aparenciaDoPrazo('sem_data').classe).toBe('prazo--neutro');
  });
  it('formata data ISO em dd/mm/aaaa', () => {
    expect(formatarDataBr('2026-10-29')).toBe('29/10/2026');
    expect(formatarDataBr(null)).toBe('');
  });
});
