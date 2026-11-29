import { Injectable, signal } from '@angular/core';

/** Região aria-live: leitores de tela ouvem o que mudou na tela. */
@Injectable({ providedIn: 'root' })
export class AnuncioService {
  readonly mensagem = signal('');

  dizer(msg: string): void {
    this.mensagem.set('');
    setTimeout(() => this.mensagem.set(msg), 50);
  }
}
