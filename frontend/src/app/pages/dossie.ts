import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AnaliseService } from '../core/analise.service';
import { AnuncioService } from '../core/anuncio.service';

interface Passo {
  titulo: string;
  texto: string;
}

const PASSOS: Passo[] = [
  { titulo: 'Contate o banco agora', texto: 'Ligue ou use o chat do aplicativo e diga que foi vítima de golpe por Pix. Quanto antes, maior a chance de bloquear o valor na conta de quem recebeu.' },
  { titulo: 'Use o botão de contestação', texto: 'Nos aplicativos de banco existe a opção de contestar o Pix (Mecanismo Especial de Devolução). Escolha o Pix do golpe e descreva o que aconteceu.' },
  { titulo: 'Guarde as provas', texto: 'Salve prints da conversa inteira, o comprovante do Pix, o número e o nome do perfil do golpista. Não apague nada.' },
  { titulo: 'Registre um boletim de ocorrência', texto: 'Faça o B.O. na delegacia ou pela delegacia virtual do seu estado e anexe os prints. Ele ajuda o banco a analisar o caso.' },
  { titulo: 'Acompanhe o pedido', texto: 'Anote o número do protocolo. A devolução, quando há saldo para bloquear, costuma levar alguns dias úteis.' },
];

@Component({
  selector: 'app-dossie',
  imports: [RouterLink],
  template: `
    <div class="pagina">
      <section class="coluna" aria-labelledby="t-dossie">
        <div style="display:flex;flex-direction:column;gap:12px">
          <span class="rotulo">Se já fez o Pix</span>
          <h1 id="t-dossie" class="titulo-pagina">Caí no golpe. E agora?</h1>
          <p class="lead">Calma: dá tempo de agir. Siga os passos na ordem e use o texto abaixo para abrir a contestação no seu banco.</p>
        </div>

        <ol class="lista-numerada">
          @for (p of passos; track p.titulo) {
            <li><span class="bolha">{{ $index + 1 }}</span><span><strong>{{ p.titulo }}.</strong> {{ p.texto }}</span></li>
          }
        </ol>
      </section>

      <section class="coluna coluna--lateral" style="flex-basis:420px" aria-labelledby="t-texto">
        <h2 id="t-texto" style="font-size:24px">Texto para o banco</h2>
        <div class="campo">
          <label for="valor">Valor do Pix <span class="opcional">(opcional)</span></label>
          <input id="valor" class="mono" inputmode="decimal" placeholder="980,00" [value]="valor()" (input)="valor.set($any($event.target).value)" />
        </div>
        <div class="campo">
          <label for="quando">Data e hora <span class="opcional">(opcional)</span></label>
          <input id="quando" class="mono" placeholder="29/11, 14h30" [value]="quando()" (input)="quando.set($any($event.target).value)" />
        </div>
        <div class="campo">
          <label for="relato">Texto pronto, pode editar</label>
          <textarea id="relato" style="min-height:260px" [value]="relato()" (input)="editado.set($any($event.target).value)"></textarea>
        </div>
        <div style="display:flex;gap:12px;flex-wrap:wrap">
          <button type="button" class="botao botao--pequeno" (click)="copiar()">Copiar texto</button>
          <a class="botao botao--sec botao--pequeno" routerLink="/analisar">Voltar</a>
        </div>
        <p class="suave">O texto é montado no seu navegador e não é enviado a lugar nenhum.</p>
      </section>
    </div>
  `,
})
export class Dossie {
  private readonly analise = inject(AnaliseService);
  private readonly anuncio = inject(AnuncioService);

  protected readonly passos = PASSOS;
  protected readonly valor = signal('');
  protected readonly quando = signal('');
  protected readonly editado = signal<string | null>(null);

  protected readonly relato = computed(() => {
    const e = this.editado();
    if (e !== null) return e;
    const v = this.valor().trim();
    const q = this.quando().trim();
    const sinais = this.analise.ultimo()?.sinais ?? [];
    const linhas = [
      'Prezados,',
      '',
      `Fui vítima de golpe${q ? ` em ${q}` : ''} e realizei um Pix${v ? ` no valor de R$ ${v}` : ''} induzido por uma conversa fraudulenta.`,
    ];
    if (sinais.length) {
      linhas.push('', 'Sinais do golpe identificados na conversa:', ...sinais.map((s) => `- ${s}`));
    }
    linhas.push(
      '',
      'Solicito a contestação da transação por meio do Mecanismo Especial de Devolução (MED) e o bloqueio dos valores na conta de destino.',
      'Tenho prints da conversa e do comprovante, e vou registrar boletim de ocorrência.',
      '',
      'Peço o número de protocolo deste atendimento.',
    );
    return linhas.join('\n');
  });

  protected async copiar(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.relato());
      this.anuncio.dizer('Texto copiado.');
    } catch {
      this.anuncio.dizer('Não foi possível copiar. Selecione o texto e copie manualmente.');
    }
  }
}
