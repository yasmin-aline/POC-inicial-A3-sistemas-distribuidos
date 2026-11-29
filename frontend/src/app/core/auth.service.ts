import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

const CHAVE_TOKEN = 'pixseguro.token';
const CHAVE_NOME = 'pixseguro.nome';

function ler(chave: string): string | null {
  try {
    return sessionStorage.getItem(chave);
  } catch {
    return null;
  }
}
function gravar(chave: string, valor: string | null): void {
  try {
    if (valor === null) sessionStorage.removeItem(chave);
    else sessionStorage.setItem(chave, valor);
  } catch {
    /* sem armazenamento: a sessão vale só enquanto a página estiver aberta */
  }
}

export function mensagemDeErroAuth(status: number, detalhe?: string): string {
  if (status === 0) return 'Sem conexão com o servidor. Tente de novo em instantes.';
  if (status === 400 && detalhe && detalhe !== 'Requisição inválida') return detalhe;
  const msgs: Record<number, string> = {
    400: 'Confira os campos e tente de novo.',
    401: 'E-mail ou senha incorretos.',
    409: 'Já existe uma conta com esse e-mail. Tente entrar.',
    429: 'Muitas tentativas seguidas. Aguarde um minuto.',
  };
  return msgs[status] ?? 'Não foi possível concluir. Tente novamente.';
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _token = signal<string | null>(ler(CHAVE_TOKEN));
  private readonly _nome = signal<string | null>(ler(CHAVE_NOME));

  readonly token = this._token.asReadonly();
  readonly nome = this._nome.asReadonly();
  readonly logado = computed(() => this._token() !== null);

  async entrar(email: string, senha: string, nome?: string): Promise<void> {
    const r = await firstValueFrom(
      this.http.post<{ accessToken: string }>('/api/auth/login', { email, senha }),
    );
    this.definirSessao(r.accessToken, nome ?? email.split('@')[0]);
  }

  async cadastrar(nome: string, email: string, senha: string): Promise<void> {
    await firstValueFrom(this.http.post('/api/auth/register', { nome, email, senha }));
    await this.entrar(email, senha, nome);
  }

  sair(aviso?: string): void {
    this._token.set(null);
    this._nome.set(null);
    gravar(CHAVE_TOKEN, null);
    gravar(CHAVE_NOME, null);
    void this.router.navigate(['/entrar'], { state: { aviso } });
  }

  static erroHttp(e: unknown): { status: number; detalhe?: string } {
    if (e instanceof HttpErrorResponse) {
      const corpo = e.error as { detail?: string } | null;
      return { status: e.status, detalhe: corpo?.detail };
    }
    return { status: 0 };
  }

  private definirSessao(token: string, nome: string): void {
    this._token.set(token);
    this._nome.set(nome);
    gravar(CHAVE_TOKEN, token);
    gravar(CHAVE_NOME, nome);
  }
}
