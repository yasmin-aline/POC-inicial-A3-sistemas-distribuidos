import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

export type Risco = 'ALTO' | 'MEDIO' | 'BAIXO';

export interface Fonte {
  id: string;
  titulo: string;
  fonte: string;
  url: string;
  oficial: boolean;
}

export interface Analise {
  risco: Risco;
  pontuacao?: number;
  sinais?: string[];
  dica?: string;
  proximoPasso?: string;
  textoExtraido?: string;
  aviso?: string;
  fontes?: Fonte[];
}

export interface ErroAnalise {
  titulo: string;
  detalhe: string;
  informativo: boolean;
}

export const TIPOS_ACEITOS = ['image/png', 'image/jpeg', 'image/webp'];
export const MAX_BYTES = 5 * 1024 * 1024;

export function validarImagem(arq: { type: string; size: number }): ErroAnalise | null {
  if (!TIPOS_ACEITOS.includes(arq.type)) {
    return { titulo: 'Formato não suportado', detalhe: 'Envie uma imagem PNG, JPEG ou WEBP.', informativo: false };
  }
  if (arq.size > MAX_BYTES) {
    return { titulo: 'Imagem muito grande', detalhe: 'O limite é 5 MB. Tente um print menor.', informativo: false };
  }
  return null;
}

export function erroDaApi(status: number, detalhe?: string): ErroAnalise {
  const titulos: Record<number, string> = {
    0: 'Sem conexão com o servidor',
    413: 'Imagem muito grande',
    415: 'Formato não suportado',
    422: 'Não consegui ler uma conversa nessa imagem',
    429: 'Muitas tentativas seguidas',
    503: 'A leitura por IA está indisponível',
  };
  return {
    titulo: titulos[status] ?? 'Algo deu errado',
    detalhe: detalhe ?? (status === 0 ? 'Verifique a conexão e tente de novo.' : 'Tente novamente em instantes.'),
    informativo: status === 503 || status === 422,
  };
}

@Injectable({ providedIn: 'root' })
export class AnaliseService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  /** Último resultado, guardado só em memória para a tela de resultado. */
  readonly ultimo = signal<Analise | null>(null);
  /** Texto que foi enviado (ou lido do print) para marcar os trechos. */
  readonly ultimoTexto = signal<string>('');

  async analisarTexto(texto: string): Promise<Analise> {
    const r = await this.chamar(this.http.post<Analise>('/api/mensagens/analise', { texto }));
    this.ultimo.set(r);
    this.ultimoTexto.set(r.textoExtraido?.trim() ? r.textoExtraido : texto);
    return r;
  }

  async analisarImagem(arquivo: File): Promise<Analise> {
    const dados = new FormData();
    dados.append('imagem', arquivo);
    const r = await this.chamar(this.http.post<Analise>('/api/mensagens/analise-imagem', dados));
    this.ultimo.set(r);
    this.ultimoTexto.set(r.textoExtraido ?? '');
    return r;
  }

  limpar(): void {
    this.ultimo.set(null);
    this.ultimoTexto.set('');
  }

  private async chamar<T>(req: import('rxjs').Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(req);
    } catch (e) {
      if (e instanceof HttpErrorResponse) {
        if (e.status === 401) {
          this.auth.sair('Sua sessão expirou. Entre de novo para continuar.');
        }
        const corpo = e.error as { detail?: string } | null;
        throw erroDaApi(e.status, corpo?.detail);
      }
      throw erroDaApi(0);
    }
  }
}
