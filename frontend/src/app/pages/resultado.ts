import { Component, OnInit, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AnaliseService, Risco } from '../core/analise.service';
import { AnuncioService } from '../core/anuncio.service';
import { anotar } from '../core/anotador';

const TITULOS: Record<Risco, { titulo: string; nivel: string }> = {
  ALTO: { titulo: 'Parece golpe', nivel: 'Risco alto' },
  MEDIO: { titulo: 'Tem sinais de alerta', nivel: 'Risco médio' },
  BAIXO: { titulo: 'Não encontramos sinais comuns de golpe', nivel: 'Risco baixo' },
};

const PASSOS: Record<string, string> = {
  NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL:
    'Não pague agora. Confirme por outro canal: ligue para a pessoa em um número que você já conhecia ou fale pessoalmente.',
  SEGUIR_COM_PAGAMENTO_CONFERINDO_NOME:
    'Se for pagar, confira o nome do recebedor no aplicativo do seu banco antes de confirmar.',
};

const NIVEIS: { id: Risco; rotulo: string }[] = [
  { id: 'BAIXO', rotulo: 'Baixo' },
  { id: 'MEDIO', rotulo: 'Médio' },
  { id: 'ALTO', rotulo: 'Alto' },
];

@Component({
  selector: 'app-resultado',
  imports: [RouterLink],
  template: `
    @if (r(); as r) {
      <div class="pagina pagina--coluna">
        <section class="veredito" [class]="'veredito veredito--' + r.risco" aria-labelledby="t-res">
          <div class="veredito__texto">
            <span class="rotulo">Passo 2 de 2 · Resultado</span>
            <h1 id="t-res" tabindex="-1">{{ info().titulo }}</h1>
            @if (r.dica) { <p class="veredito__dica">{{ r.dica }}</p> }
          </div>
          <div class="veredito__nivel">
            <span class="rotulo">{{ info().nivel }}@if (r.pontuacao != null) { · pontuação {{ r.pontuacao }}/10 }</span>
            <div class="escala" role="img" [attr.aria-label]="info().nivel">
              @for (n of niveis; track n.id) {
                <div [class]="ativo(n.id) ? 'on ' + r.risco : ''">{{ n.rotulo }}</div>
              }
            </div>
          </div>
        </section>

        <div class="duas">
          @if (anotacao().segmentos.length) {
            <div style="flex:1 1 520px">
              <h2 style="font-size:26px">O que a IA leu, com os alertas marcados</h2>
              <div class="conversa">
                <div class="conversa__texto">
                  @for (s of anotacao().segmentos; track $index) {
                    @if (s.marca) { <mark>{{ s.texto }}<sup aria-hidden="true">{{ s.marca }}</sup></mark> } @else { <span>{{ s.texto }}</span> }
                  }
                </div>
              </div>
            </div>
          }
          <div style="flex:1 1 320px">
            @if (anotacao().marcas.length) {
              <h2 style="font-size:26px">Por que cada trecho preocupa</h2>
              <ol class="lista-numerada">
                @for (m of anotacao().marcas; track m.n) {
                  <li><span class="bolha">{{ m.n }}</span><span><strong>{{ m.titulo }}.</strong> {{ m.explicacao }}</span></li>
                }
              </ol>
            }
            @if (r.sinais?.length) {
              <h2 style="font-size:26px">O que chamou atenção na análise</h2>
              <ul class="sinais">
                @for (s of r.sinais; track $index) { <li>{{ s }}</li> }
              </ul>
            }
          </div>
        </div>

        @if (r.fontes?.length) {
          <section aria-labelledby="t-fontes">
            <h2 id="t-fontes" style="font-size:22px">Fontes consultadas</h2>
            <ul class="dados">
              @for (f of r.fontes; track f.id) {
                <li><span>
                  @if (f.url) { <a [href]="f.url" target="_blank" rel="noopener noreferrer">{{ f.titulo }}</a> } @else { {{ f.titulo }} }
                  <span class="suave"> · {{ f.fonte }}</span></span></li>
              }
            </ul>
          </section>
        }

        <section class="proximo" aria-labelledby="t-prox">
          <div>
            <h2 id="t-prox">O que fazer agora</h2>
            <p>{{ passo() }}</p>
          </div>
          <div class="proximo__acoes">
            @if (r.risco !== 'BAIXO') {
              <a class="botao botao--claro" routerLink="/dossie">Já fiz o Pix: montar meu dossiê</a>
            }
            <a class="botao botao--sec" style="color:var(--papel);border-color:var(--papel)" routerLink="/analisar" (click)="nova()">Analisar outra conversa</a>
          </div>
        </section>

        <p class="suave">{{ r.aviso || 'A IA pode errar. Ausência de sinais não prova que o pagamento é seguro.' }}</p>
      </div>
    }
  `,
})
export class Resultado implements OnInit {
  private readonly servico = inject(AnaliseService);
  private readonly router = inject(Router);
  private readonly anuncio = inject(AnuncioService);

  protected readonly r = this.servico.ultimo;
  protected readonly niveis = NIVEIS;
  protected readonly info = computed(() => TITULOS[this.r()?.risco ?? 'MEDIO']);
  protected readonly anotacao = computed(() => anotar(this.servico.ultimoTexto()));
  protected readonly passo = computed(
    () => PASSOS[this.r()?.proximoPasso ?? ''] ?? 'Confirme com a pessoa por outro canal antes de pagar qualquer valor.',
  );

  ngOnInit(): void {
    const r = this.r();
    if (!r) {
      void this.router.navigate(['/analisar']);
      return;
    }
    this.anuncio.dizer(`Análise concluída: ${this.info().titulo}. ${this.info().nivel}.`);
  }

  protected ativo(id: Risco): boolean {
    const risco = this.r()?.risco;
    const ordem: Risco[] = ['BAIXO', 'MEDIO', 'ALTO'];
    return !!risco && ordem.indexOf(id) <= ordem.indexOf(risco);
  }

  protected nova(): void {
    this.servico.limpar();
  }
}
