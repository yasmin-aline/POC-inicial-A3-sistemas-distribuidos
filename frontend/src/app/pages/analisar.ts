import { NgTemplateOutlet } from '@angular/common';
import { Component, HostListener, OnDestroy, inject, signal, computed } from '@angular/core';
import { Router } from '@angular/router';
import { AnaliseService, ErroAnalise, validarImagem } from '../core/analise.service';
import { AnuncioService } from '../core/anuncio.service';

type Aba = 'print' | 'texto';

@Component({
  selector: 'app-analisar',
  template: `
    <div class="pagina">
      <section class="coluna" aria-labelledby="t-analisar">
        <div style="display:flex;flex-direction:column;gap:12px">
          <span class="rotulo">Passo 1 de 2</span>
          <h1 id="t-analisar" class="titulo-pagina">Mostre a conversa antes de pagar</h1>
          <p class="lead">Envie o print da conversa ou cole o texto. Quanto mais da conversa, melhor a leitura.</p>
        </div>

        <div class="abas" role="tablist" aria-label="Como enviar a conversa" (keydown)="teclasAbas($event)">
          <button type="button" role="tab" id="aba-print" [attr.aria-selected]="aba() === 'print'" aria-controls="painel-print"
                  [tabindex]="aba() === 'print' ? 0 : -1" (click)="trocar('print')">Enviar print</button>
          <button type="button" role="tab" id="aba-texto" [attr.aria-selected]="aba() === 'texto'" aria-controls="painel-texto"
                  [tabindex]="aba() === 'texto' ? 0 : -1" (click)="trocar('texto')">Colar texto</button>
        </div>

        @if (aba() === 'print') {
          <div id="painel-print" role="tabpanel" aria-labelledby="aba-print" style="display:flex;flex-direction:column;gap:20px">
            <div class="zona" [class.zona--arrastando]="arrastando()"
                 (dragenter)="arrastar($event, true)" (dragover)="arrastar($event, true)"
                 (dragleave)="arrastar($event, false)" (drop)="soltar($event)">
              @if (!arquivo()) {
                <div class="zona__vazia">
                  <strong style="font-size:18px">Arraste o print até aqui</strong>
                  <span class="suave">ou cole com Ctrl+V. PNG, JPEG ou WEBP, até 5 MB.</span>
                  <button type="button" class="botao botao--sec botao--pequeno" (click)="seletor.click()">Escolher arquivo</button>
                </div>
              } @else {
                <div class="zona__previa"><img [src]="previa()" [alt]="'Prévia do print selecionado: ' + arquivo()!.name" /></div>
                <div class="zona__info">
                  <strong>{{ arquivo()!.name || 'imagem colada' }}</strong>
                  <span class="suave">{{ tamanho() }}. A imagem fica só no seu navegador até você enviar.</span>
                  <div class="zona__acoes">
                    <button type="button" class="botao botao--sec botao--pequeno" (click)="seletor.click()">Trocar</button>
                    <button type="button" class="botao botao--sec botao--pequeno" (click)="limparArquivo()">Remover</button>
                  </div>
                </div>
              }
              <input #seletor type="file" accept="image/png,image/jpeg,image/webp" class="sr-only" tabindex="-1"
                     (change)="aoEscolher($event)" />
            </div>

            @if (erro()) { <ng-container *ngTemplateOutlet="msgErro" /> }
            <div>
              <button type="button" class="botao" [disabled]="!arquivo() || carregando()" [attr.aria-busy]="carregando()" (click)="analisarPrint()">
                {{ carregando() ? 'Analisando…' : 'Analisar print' }}
              </button>
            </div>
          </div>
        } @else {
          <div id="painel-texto" role="tabpanel" aria-labelledby="aba-texto" style="display:flex;flex-direction:column;gap:20px">
            <div class="campo">
              <label for="texto">Texto da conversa</label>
              <textarea id="texto" maxlength="4000" [value]="texto()" (input)="texto.set($any($event.target).value)"></textarea>
              <span class="suave">{{ texto().length }} / 4000 caracteres</span>
            </div>
            @if (erro()) { <ng-container *ngTemplateOutlet="msgErro" /> }
            <div>
              <button type="button" class="botao" [disabled]="!texto().trim() || carregando()" [attr.aria-busy]="carregando()" (click)="analisarTexto()">
                {{ carregando() ? 'Analisando…' : 'Analisar texto' }}
              </button>
            </div>
          </div>
        }
      </section>

      <aside class="coluna coluna--lateral" aria-labelledby="t-sinais">
        <h2 id="t-sinais" style="font-size:22px">O que a gente procura</h2>
        <ol class="lista-numerada">
          @for (s of sinais; track s) {
            <li><span class="n">{{ $index + 1 }}</span><span>{{ s }}</span></li>
          }
        </ol>
        <p class="suave">A IA pode errar. Ausência de sinais não prova que o pagamento é seguro.</p>
      </aside>
    </div>

    <ng-template #msgErro>
      <div class="erro" [class.erro--info]="erro()!.informativo" role="alert">
        <strong>{{ erro()!.titulo }}</strong><p>{{ erro()!.detalhe }}</p>
      </div>
    </ng-template>
  `,
  imports: [NgTemplateOutlet],
})
export class Analisar implements OnDestroy {
  private readonly servico = inject(AnaliseService);
  private readonly router = inject(Router);
  private readonly anuncio = inject(AnuncioService);

  protected readonly sinais = [
    'Número novo ou “mudei de telefone”',
    'Pressa e urgência para pagar',
    'Pedido de Pix para chave desconhecida',
    'Quem pede evita ligar ou mandar áudio',
    'Boleto, link ou código pedidos por mensagem',
  ];

  protected readonly aba = signal<Aba>('print');
  protected readonly arquivo = signal<File | null>(null);
  protected readonly previa = signal<string>('');
  protected readonly texto = signal('');
  protected readonly erro = signal<ErroAnalise | null>(null);
  protected readonly carregando = signal(false);
  protected readonly arrastando = signal(false);
  protected readonly tamanho = computed(() => {
    const b = this.arquivo()?.size ?? 0;
    return b < 1048576 ? `${Math.round(b / 1024)} KB` : `${(b / 1048576).toFixed(1)} MB`;
  });

  ngOnDestroy(): void {
    this.revogar();
  }

  protected trocar(aba: Aba): void {
    this.aba.set(aba);
    this.erro.set(null);
  }

  protected teclasAbas(e: KeyboardEvent): void {
    if (!['ArrowRight', 'ArrowLeft', 'Home', 'End'].includes(e.key)) return;
    e.preventDefault();
    const outra: Aba = e.key === 'Home' ? 'print' : e.key === 'End' ? 'texto' : this.aba() === 'print' ? 'texto' : 'print';
    this.trocar(outra);
    queueMicrotask(() => document.getElementById('aba-' + outra)?.focus());
  }

  protected arrastar(e: DragEvent, dentro: boolean): void {
    e.preventDefault();
    this.arrastando.set(dentro);
  }

  protected soltar(e: DragEvent): void {
    e.preventDefault();
    this.arrastando.set(false);
    this.escolher(e.dataTransfer?.files?.[0]);
  }

  protected aoEscolher(e: Event): void {
    const input = e.target as HTMLInputElement;
    this.escolher(input.files?.[0]);
    input.value = '';
  }

  @HostListener('document:paste', ['$event'])
  protected aoColar(e: ClipboardEvent): void {
    if (this.aba() !== 'print') return;
    const f = e.clipboardData?.files?.[0];
    if (f) this.escolher(f);
  }

  private escolher(arq: File | undefined): void {
    if (!arq) return;
    const problema = validarImagem(arq);
    if (problema) {
      this.erro.set(problema);
      this.anuncio.dizer(`${problema.titulo}. ${problema.detalhe}`);
      return;
    }
    this.revogar();
    this.erro.set(null);
    this.arquivo.set(arq);
    this.previa.set(URL.createObjectURL(arq));
    this.anuncio.dizer(`Imagem selecionada: ${arq.name || 'imagem colada'}. Use o botão Analisar print.`);
  }

  protected limparArquivo(): void {
    this.revogar();
    this.arquivo.set(null);
  }

  private revogar(): void {
    const url = this.previa();
    if (url) URL.revokeObjectURL(url);
    this.previa.set('');
  }

  protected analisarPrint(): Promise<void> {
    const arq = this.arquivo();
    return arq ? this.executar(() => this.servico.analisarImagem(arq)) : Promise.resolve();
  }

  protected analisarTexto(): Promise<void> {
    const t = this.texto();
    return this.executar(() => this.servico.analisarTexto(t));
  }

  private async executar(chamada: () => Promise<unknown>): Promise<void> {
    this.erro.set(null);
    this.carregando.set(true);
    this.anuncio.dizer('Analisando. Isso pode levar alguns segundos.');
    try {
      await chamada();
      await this.router.navigate(['/resultado']);
    } catch (e) {
      const erro = e as ErroAnalise;
      this.erro.set(erro);
      this.anuncio.dizer(`${erro.titulo}. ${erro.detalhe}`);
    } finally {
      this.carregando.set(false);
    }
  }
}
