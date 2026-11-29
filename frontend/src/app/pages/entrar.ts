import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService, mensagemDeErroAuth } from '../core/auth.service';
import { AnuncioService } from '../core/anuncio.service';
import { anotar } from '../core/anotador';

const EXEMPLO = 'Oi mãe, mudei de número. Faz um Pix urgente de R$ 980, não liga agora.';

@Component({
  selector: 'app-entrar',
  template: `
    <div class="entrar">
      <section class="entrar__marca" aria-labelledby="t-marca">
        <div class="marca">
          <svg width="30" height="30" viewBox="0 0 32 32" aria-hidden="true">
            <circle cx="14" cy="14" r="9" fill="none" stroke="#FFD84D" stroke-width="3.5" />
            <path d="M21 21l7 7" stroke="#FFD84D" stroke-width="3.5" stroke-linecap="round" />
          </svg>
          Sentinela Pix
        </div>
        <div class="miolo">
          <h1 id="t-marca">Antes de fazer o Pix, mostre a conversa para a gente.</h1>
          <p class="lead" style="color:#d9d3c5">
            Envie o print ou cole o texto. A IA lê a conversa, marca o que parece golpe e diz o que fazer agora.
          </p>
          <div class="exemplo" aria-label="Exemplo de como a conversa aparece marcada">
            <p>
              @for (s of exemplo.segmentos; track $index) {
                @if (s.marca) { <mark>{{ s.texto }}<sup aria-hidden="true">{{ s.marca }}</sup></mark> } @else { <span>{{ s.texto }}</span> }
              }
            </p>
            <p class="legenda" style="background:none;padding:0">
              @for (m of exemplo.marcas; track m.n) { <span>{{ m.n }} · {{ m.titulo }}</span> }
            </p>
          </div>
        </div>
        <div class="rodape">Projeto acadêmico de sistemas distribuídos. A IA pode errar: confirme sempre por outro canal.</div>
      </section>

      <section class="entrar__form" aria-labelledby="t-form">
        <div class="entrar__caixa">
          <div style="display:flex;flex-direction:column;gap:8px">
            <h2 id="t-form" style="font-size:30px;font-weight:700">{{ cadastro() ? 'Crie sua conta' : 'Entre para analisar' }}</h2>
            <p class="suave">
              {{ cadastro()
                ? 'Leva menos de um minuto. Sua senha é guardada de forma protegida, nunca em texto puro.'
                : 'Use seu e-mail e senha. Assim seus alertas e simulações ficam só seus.' }}
            </p>
          </div>

          @if (aviso()) {
            <div class="aviso-sessao" role="status">{{ aviso() }}</div>
          }

          <form (submit)="enviar($event)" novalidate>
            @if (cadastro()) {
              <div class="campo">
                <label for="nome">Nome</label>
                <input id="nome" name="nome" autocomplete="name" [value]="nome()" (input)="nome.set($any($event.target).value)" />
              </div>
            }
            <div class="campo">
              <label for="email">E-mail</label>
              <input id="email" name="email" type="email" autocomplete="email" [value]="email()" (input)="email.set($any($event.target).value)" />
            </div>
            <div class="campo">
              <label for="senha">Senha</label>
              <input
                id="senha" name="senha" type="password"
                [attr.autocomplete]="cadastro() ? 'new-password' : 'current-password'"
                [attr.aria-describedby]="cadastro() ? 'senha-ajuda' : null"
                [value]="senha()" (input)="senha.set($any($event.target).value)"
              />
              @if (cadastro()) { <span id="senha-ajuda" class="suave">De 8 a 72 caracteres.</span> }
            </div>

            @if (erro()) {
              <div class="erro" role="alert"><strong>Não deu certo</strong><p>{{ erro() }}</p></div>
            }

            <button class="botao" type="submit" [disabled]="carregando()" [attr.aria-busy]="carregando()">
              {{ carregando() ? 'Aguarde…' : cadastro() ? 'Criar conta' : 'Entrar' }}
            </button>
          </form>

          <p class="suave">
            {{ cadastro() ? 'Já tem conta?' : 'Ainda não tem conta?' }}
            <button type="button" class="link-botao" (click)="alternar()">{{ cadastro() ? 'Entrar' : 'Criar conta' }}</button>
          </p>
        </div>
      </section>
    </div>
  `,
})
export class Entrar {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly anuncio = inject(AnuncioService);

  protected readonly exemplo = anotar(EXEMPLO);
  protected readonly cadastro = signal(false);
  protected readonly nome = signal('');
  protected readonly email = signal('');
  protected readonly senha = signal('');
  protected readonly erro = signal('');
  protected readonly carregando = signal(false);
  protected readonly aviso = signal<string>(
    (inject(Router).getCurrentNavigation()?.extras.state?.['aviso'] as string | undefined) ?? '',
  );

  protected alternar(): void {
    this.cadastro.update((v) => !v);
    this.erro.set('');
    this.aviso.set('');
  }

  protected async enviar(ev: Event): Promise<void> {
    ev.preventDefault();
    this.erro.set('');
    const nome = this.nome().trim();
    const email = this.email().trim();
    const senha = this.senha();
    if (this.cadastro() && !nome) return this.erro.set('Informe seu nome.');
    if (!email || email.indexOf('@') < 1) return this.erro.set('Informe um e-mail válido.');
    if (!senha || (this.cadastro() && (senha.length < 8 || senha.length > 72))) {
      return this.erro.set(this.cadastro() ? 'A senha deve ter de 8 a 72 caracteres.' : 'Informe sua senha.');
    }
    this.carregando.set(true);
    try {
      if (this.cadastro()) await this.auth.cadastrar(nome, email, senha);
      else await this.auth.entrar(email, senha);
      this.senha.set('');
      this.anuncio.dizer('Você entrou na conta.');
      await this.router.navigate(['/analisar']);
    } catch (e) {
      const { status, detalhe } = AuthService.erroHttp(e);
      this.erro.set(mensagemDeErroAuth(status, detalhe));
    } finally {
      this.carregando.set(false);
    }
  }
}
