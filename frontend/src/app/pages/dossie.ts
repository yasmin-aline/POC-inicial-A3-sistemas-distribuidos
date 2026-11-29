import { NgTemplateOutlet } from '@angular/common';
import { Component, HostListener, OnDestroy, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ErroAnalise, validarImagem } from '../core/analise.service';
import { AnuncioService } from '../core/anuncio.service';
import { Dossie as DossieModelo, DossieService, MAX_PRINTS, aparenciaDoPrazo, formatarDataBr } from '../core/dossie.service';

interface Previa {
  arquivo: File;
  url: string;
}

const PASSOS_SEM_IA = [
  { titulo: 'Contate o banco agora', texto: 'Use o aplicativo ou o telefone oficial do banco (o do verso do cartão) e diga que foi vítima de golpe por Pix.' },
  { titulo: 'Conteste o Pix no aplicativo', texto: 'Na área Pix existe o autoatendimento do MED: escolha a transação, marque golpe ou fraude e descreva o que aconteceu. Você tem 80 dias a partir da data do Pix.' },
  { titulo: 'Guarde as provas', texto: 'Salve prints da conversa inteira, o comprovante e o número ou perfil de quem pediu o dinheiro. Não apague nada.' },
  { titulo: 'Registre um boletim de ocorrência', texto: 'Faça o B.O. na delegacia ou pela delegacia virtual do seu estado e anexe os prints.' },
  { titulo: 'Acompanhe a contestação', texto: 'Anote o protocolo. O banco de quem recebeu tem até 7 dias para analisar e, se a fraude for confirmada, a devolução começa em até 72 horas depois. Ela não é garantida: depende de haver saldo.' },
];

@Component({
  selector: 'app-dossie',
  imports: [RouterLink, NgTemplateOutlet],
  template: `
    <div class="pagina pagina--coluna">
      <section class="nao-imprimir" style="display:flex;flex-direction:column;gap:12px" aria-labelledby="t-dossie">
        <span class="rotulo">Depois do Pix</span>
        <h1 id="t-dossie" class="titulo-pagina">Caí no golpe. Vamos montar o seu dossiê.</h1>
        <p class="lead">Envie os prints da conversa e do comprovante. A IA lê, organiza os fatos e prepara o texto para você contestar o Pix no banco.</p>
      </section>

      @if (!dossie()) {
        <div class="pagina" style="padding:0">
          <section class="coluna" aria-label="Enviar prints">
            <div class="zona" [class.zona--arrastando]="arrastando()"
                 (dragenter)="arrastar($event, true)" (dragover)="arrastar($event, true)"
                 (dragleave)="arrastar($event, false)" (drop)="soltar($event)">
              @if (!previas().length) {
                <div class="zona__vazia">
                  <strong style="font-size:18px">Arraste os prints até aqui</strong>
                  <span class="suave">ou cole com Ctrl+V. De 1 a {{ max }} imagens PNG, JPEG ou WEBP, até 5 MB cada.</span>
                  <button type="button" class="botao botao--sec botao--pequeno" (click)="seletor.click()">Escolher arquivos</button>
                </div>
              } @else {
                <div class="previas">
                  @for (p of previas(); track p.url) {
                    <figure class="previa">
                      <img [src]="p.url" [alt]="'Prévia de ' + (p.arquivo.name || 'imagem colada')" />
                      <button type="button" class="link-botao" (click)="remover(p)">Remover</button>
                    </figure>
                  }
                  @if (previas().length < max) {
                    <button type="button" class="botao botao--sec botao--pequeno" (click)="seletor.click()">Adicionar</button>
                  }
                </div>
              }
              <input #seletor type="file" multiple accept="image/png,image/jpeg,image/webp" class="sr-only" tabindex="-1"
                     (change)="aoEscolher($event)" />
            </div>

            <div class="duas" style="gap:20px">
              <div class="campo" style="flex:1 1 200px">
                <label for="data">Data do Pix <span class="opcional">(opcional)</span></label>
                <input id="data" type="date" [max]="hoje" [value]="data()" (input)="data.set($any($event.target).value)" />
                <span class="suave">Serve para calcular quantos dias restam do prazo de 80 dias.</span>
              </div>
              <div class="campo" style="flex:1 1 200px">
                <label for="valor">Valor do Pix <span class="opcional">(opcional)</span></label>
                <input id="valor" class="mono" inputmode="decimal" placeholder="980,00" [value]="valor()" (input)="valor.set($any($event.target).value)" />
              </div>
            </div>

            @if (erro()) {
              <div class="erro" [class.erro--info]="erro()!.informativo" role="alert">
                <strong>{{ erro()!.titulo }}</strong><p>{{ erro()!.detalhe }}</p>
              </div>
            }
            <div>
              <button type="button" class="botao" [disabled]="!previas().length || carregando()" [attr.aria-busy]="carregando()" (click)="montar()">
                {{ carregando() ? 'Montando o dossiê…' : 'Montar meu dossiê' }}
              </button>
            </div>
            <p class="suave">Os prints são lidos pela IA e descartados: não ficam guardados no servidor.</p>
          </section>

          <aside class="coluna coluna--lateral" aria-labelledby="t-sem-ia">
            <h2 id="t-sem-ia" style="font-size:22px">Sem prints agora? Comece por aqui</h2>
            <ol class="lista-numerada">
              @for (p of passosSemIa; track p.titulo) {
                <li><span class="bolha">{{ $index + 1 }}</span><span><strong>{{ p.titulo }}.</strong> {{ p.texto }}</span></li>
              }
            </ol>
            <p class="suave">Fonte: Guia do MED, do Banco Central, e orientação do Banco Central sobre B.O. e provas.</p>
          </aside>
        </div>
      } @else {
        @if (dossie(); as d) {
          <div class="acoes-topo nao-imprimir">
            <button type="button" class="botao botao--sec botao--pequeno" (click)="novo()">Montar outro dossiê</button>
            <button type="button" class="botao botao--pequeno" (click)="imprimir()">Imprimir ou salvar em PDF</button>
          </div>

          <section class="prazo" [class]="'prazo ' + prazo().classe" aria-labelledby="t-prazo">
            <span class="rotulo">Prazo do MED</span>
            <h2 id="t-prazo">{{ prazo().rotulo }}@if (d.prazo.diasRestantes !== null && d.prazo.diasRestantes >= 0) { · {{ d.prazo.diasRestantes }} {{ d.prazo.diasRestantes === 1 ? 'dia' : 'dias' }} }</h2>
            <p>{{ d.prazo.mensagem }}</p>
          </section>

          <section aria-labelledby="t-resumo" style="display:flex;flex-direction:column;gap:12px">
            <span class="rotulo">{{ d.tipoGolpeRotulo }}</span>
            <h2 id="t-resumo" style="font-size:28px">O que aconteceu</h2>
            <p class="lead">{{ d.resumo }}</p>
          </section>

          <div class="duas">
            @if (d.linhaDoTempo.length) {
              <div style="flex:1 1 420px">
                <h2 style="font-size:24px">Linha do tempo</h2>
                <ol class="lista-numerada">
                  @for (e of d.linhaDoTempo; track $index) {
                    <li><span class="n">{{ $index + 1 }}</span><span>@if (e.quando) { <strong>{{ e.quando }}.</strong> } {{ e.evento }}</span></li>
                  }
                </ol>
              </div>
            }
            <div style="flex:1 1 360px">
              @if (d.valores.length) {
                <h2 style="font-size:24px">Valores</h2>
                <ul class="dados">
                  @for (v of d.valores; track $index) {
                    <li><span><strong class="mono">{{ v.valor }}</strong> {{ v.contexto }}</span>
                      <ng-container *ngTemplateOutlet="selo; context: { ok: v.verificado }" /></li>
                  }
                </ul>
              }
              @if (d.chavesPix.length) {
                <h2 style="font-size:24px">Chaves e destinatários</h2>
                <ul class="dados">
                  @for (c of d.chavesPix; track $index) {
                    <li><span><strong class="mono">{{ c.chave }}</strong> @if (c.tipo && c.tipo !== 'DESCONHECIDO') { ({{ c.tipo }}) } {{ c.contexto }}</span>
                      <ng-container *ngTemplateOutlet="selo; context: { ok: c.verificado }" /></li>
                  }
                </ul>
              }
              @if (d.contatos.length) {
                <h2 style="font-size:24px">Contato do golpista</h2>
                <ul class="dados">
                  @for (c of d.contatos; track $index) {
                    <li><span><strong>{{ c.valor }}</strong> {{ c.contexto }}</span></li>
                  }
                </ul>
              }
            </div>
          </div>

          @if (d.indicios.length) {
            <section aria-labelledby="t-ind">
              <h2 id="t-ind" style="font-size:24px">Indícios de golpe</h2>
              <ol class="lista-numerada">
                @for (i of d.indicios; track $index) {
                  <li><span class="bolha">{{ $index + 1 }}</span>
                    <span><strong>{{ semPonto(i.descricao) }}.</strong>
                      @if (i.trecho) { No print: <mark>{{ i.trecho }}</mark> }
                      <ng-container *ngTemplateOutlet="selo; context: { ok: i.verificado }" /></span></li>
                }
              </ol>
            </section>
          }

          <section aria-labelledby="t-passos">
            <h2 id="t-passos" style="font-size:24px">O que fazer, passo a passo</h2>
            <ol class="lista-numerada">
              @for (o of d.orientacoes; track $index) {
                <li><span class="bolha">{{ $index + 1 }}</span>
                  <span><strong>{{ semPonto(o.titulo) }}.</strong> {{ o.texto }}
                    <span class="citacoes">
                      @for (f of o.fontes; track f) { <sup class="cit" [title]="tituloFonte(f)">[{{ numeroFonte(f) }}]</sup> }
                    </span></span></li>
              }
            </ol>
            @if (!d.orientacoesPorIa) {
              <p class="suave">Estes passos vêm direto das fontes oficiais, sem reescrita da IA.</p>
            }
          </section>

          <section aria-labelledby="t-texto" class="coluna" style="gap:12px">
            <h2 id="t-texto" style="font-size:24px">Texto para o banco</h2>
            <p class="suave">Revise e preencha o que estiver entre colchetes, como o ID da transação (E2E) que aparece no comprovante. Só entram aqui os dados conferidos nos prints.</p>
            <div class="campo">
              <label for="texto-banco" class="sr-only">Texto para o banco</label>
              <textarea id="texto-banco" style="min-height:360px" [value]="texto()" (input)="editado.set($any($event.target).value)"></textarea>
            </div>
            <div class="nao-imprimir" style="display:flex;gap:12px;flex-wrap:wrap">
              <button type="button" class="botao botao--pequeno" (click)="copiar()">Copiar texto</button>
            </div>
          </section>

          <section aria-labelledby="t-fontes">
            <h2 id="t-fontes" style="font-size:24px">Fontes</h2>
            <ol class="lista-numerada">
              @for (f of d.fontes; track f.id) {
                <li><span class="n">[{{ $index + 1 }}]</span>
                  <span>
                    @if (f.url) { <a [href]="f.url" target="_blank" rel="noopener noreferrer">{{ f.titulo }}</a> } @else { {{ f.titulo }} }
                    <span class="suave"> · {{ f.fonte }} @if (f.oficial) { · fonte oficial }</span></span></li>
              }
            </ol>
          </section>

          <p class="suave">{{ d.aviso }}</p>
          <div class="nao-imprimir"><a class="botao botao--sec botao--pequeno" routerLink="/">Voltar ao início</a></div>
        }
      }
    </div>

    <ng-template #selo let-ok="ok">
      @if (ok) { <span class="selo selo--ok">conferido no print</span> } @else { <span class="selo selo--conferir">conferir</span> }
    </ng-template>
  `,
})
export class Dossie implements OnDestroy {
  private readonly servico = inject(DossieService);
  private readonly anuncio = inject(AnuncioService);

  protected readonly max = MAX_PRINTS;
  protected readonly passosSemIa = PASSOS_SEM_IA;
  protected readonly hoje = new Date().toISOString().slice(0, 10);

  protected readonly previas = signal<Previa[]>([]);
  protected readonly data = signal('');
  protected readonly valor = signal('');
  protected readonly erro = signal<ErroAnalise | null>(null);
  protected readonly carregando = signal(false);
  protected readonly arrastando = signal(false);
  protected readonly dossie = signal<DossieModelo | null>(null);
  protected readonly editado = signal<string | null>(null);

  protected readonly texto = computed(() => this.editado() ?? this.dossie()?.textoContestacao ?? '');
  protected readonly prazo = computed(() => {
    const p = this.dossie()?.prazo;
    return aparenciaDoPrazo(p?.status ?? 'sem_data');
  });
  private readonly numeros = computed(() => {
    const mapa = new Map<string, number>();
    (this.dossie()?.fontes ?? []).forEach((f, i) => mapa.set(f.id, i + 1));
    return mapa;
  });

  ngOnDestroy(): void {
    this.previas().forEach((p) => URL.revokeObjectURL(p.url));
  }

  protected numeroFonte(id: string): number | string {
    return this.numeros().get(id) ?? '?';
  }

  protected tituloFonte(id: string): string {
    return this.dossie()?.fontes.find((f) => f.id === id)?.titulo ?? '';
  }

  protected arrastar(e: DragEvent, dentro: boolean): void {
    e.preventDefault();
    this.arrastando.set(dentro);
  }

  protected soltar(e: DragEvent): void {
    e.preventDefault();
    this.arrastando.set(false);
    this.adicionar(Array.from(e.dataTransfer?.files ?? []));
  }

  protected aoEscolher(e: Event): void {
    const input = e.target as HTMLInputElement;
    this.adicionar(Array.from(input.files ?? []));
    input.value = '';
  }

  @HostListener('document:paste', ['$event'])
  protected aoColar(e: ClipboardEvent): void {
    if (this.dossie()) return;
    this.adicionar(Array.from(e.clipboardData?.files ?? []));
  }

  protected adicionar(arquivos: File[]): void {
    if (!arquivos.length) return;
    this.erro.set(null);
    const atuais = [...this.previas()];
    for (const arq of arquivos) {
      const problema = validarImagem(arq);
      if (problema) {
        this.erro.set(problema);
        this.anuncio.dizer(`${problema.titulo}. ${problema.detalhe}`);
        continue;
      }
      if (atuais.length >= MAX_PRINTS) {
        this.erro.set({ titulo: 'Limite de prints', detalhe: `Envie no máximo ${MAX_PRINTS} imagens por dossiê.`, informativo: true });
        break;
      }
      atuais.push({ arquivo: arq, url: URL.createObjectURL(arq) });
    }
    this.previas.set(atuais);
  }

  protected remover(p: Previa): void {
    URL.revokeObjectURL(p.url);
    this.previas.update((l) => l.filter((x) => x !== p));
  }

  protected async montar(): Promise<void> {
    this.erro.set(null);
    this.carregando.set(true);
    this.anuncio.dizer('Montando o dossiê. Isso pode levar alguns segundos.');
    try {
      const d = await this.servico.montar(this.previas().map((p) => p.arquivo), this.data(), this.valor());
      this.editado.set(null);
      this.dossie.set(d);
      this.anuncio.dizer('Dossiê pronto.');
    } catch (e) {
      const erro = e as ErroAnalise;
      this.erro.set(erro);
      this.anuncio.dizer(`${erro.titulo}. ${erro.detalhe}`);
    } finally {
      this.carregando.set(false);
    }
  }

  protected novo(): void {
    this.dossie.set(null);
    this.editado.set(null);
  }

  protected imprimir(): void {
    window.print();
  }

  protected async copiar(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.texto());
      this.anuncio.dizer('Texto copiado.');
    } catch {
      this.anuncio.dizer('Não foi possível copiar. Selecione o texto e copie manualmente.');
    }
  }

  protected semPonto(t: string): string {
    return t.replace(/[.\s]+$/, '');
  }

  protected formatar(iso: string | null): string {
    return formatarDataBr(iso);
  }
}
