import { Component, ElementRef, inject, viewChild } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from './core/auth.service';
import { AnuncioService } from './core/anuncio.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <button type="button" class="pular" (click)="irParaConteudo()">Pular para o conteúdo</button>

    @if (auth.logado()) {
      <header class="cabecalho">
        <a class="marca" routerLink="/analisar" aria-label="Sentinela Pix, ir para a análise">
          <svg width="26" height="26" viewBox="0 0 32 32" aria-hidden="true">
            <circle cx="14" cy="14" r="9" fill="none" stroke="#FFD84D" stroke-width="3.5" />
            <path d="M21 21l7 7" stroke="#FFD84D" stroke-width="3.5" stroke-linecap="round" />
          </svg>
          Sentinela Pix
        </a>
        <nav aria-label="Principal">
          <a routerLink="/analisar" routerLinkActive="ativo" ariaCurrentWhenActive="page">Analisar</a>
          <a routerLink="/dossie" routerLinkActive="ativo" ariaCurrentWhenActive="page">Caí no golpe</a>
        </nav>
        <div class="conta">
          <span>{{ auth.nome() }}</span>
          <button type="button" class="link-botao" (click)="auth.sair()">Sair</button>
        </div>
      </header>
    }

    <main #principal id="conteudo" tabindex="-1">
      <router-outlet />
    </main>

    <div class="sr-only" role="status" aria-live="polite">{{ anuncio.mensagem() }}</div>
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly anuncio = inject(AnuncioService);
  private readonly principal = viewChild.required<ElementRef<HTMLElement>>('principal');

  constructor() {
    // A cada troca de tela o foco volta ao topo do conteúdo, como numa página nova.
    inject(Router)
      .events.pipe(filter((e) => e instanceof NavigationEnd))
      .subscribe(() => queueMicrotask(() => this.principal().nativeElement.focus({ preventScroll: false })));
  }

  protected irParaConteudo(): void {
    this.principal().nativeElement.focus();
  }
}
