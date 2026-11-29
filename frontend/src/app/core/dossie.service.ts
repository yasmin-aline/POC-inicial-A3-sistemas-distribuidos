import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';
import { Fonte, erroDaApi } from './analise.service';

export interface Evento { quando: string; evento: string }
export interface ValorLido { valor: string; contexto: string; verificado: boolean }
export interface ChaveLida { chave: string; tipo: string; contexto: string; verificado: boolean }
export interface Contato { valor: string; contexto: string }
export interface IndicioLido { descricao: string; trecho: string; verificado: boolean }
export interface Orientacao { titulo: string; texto: string; fontes: string[] }

export type StatusPrazo = 'sem_data' | 'dentro_do_prazo' | 'ultimo_dia' | 'vencido' | 'data_invalida';
export interface Prazo {
  status: StatusPrazo;
  dataPix: string | null;
  limite: string | null;
  diasRestantes: number | null;
  mensagem: string;
}

export interface Dossie {
  tipoGolpe: string;
  tipoGolpeRotulo: string;
  resumo: string;
  linhaDoTempo: Evento[];
  valores: ValorLido[];
  chavesPix: ChaveLida[];
  contatos: Contato[];
  indicios: IndicioLido[];
  prazo: Prazo;
  orientacoes: Orientacao[];
  orientacoesPorIa: boolean;
  textoContestacao: string;
  fontes: Fonte[];
  textoExtraido: string;
  aviso: string;
}

export const MAX_PRINTS = 3;

@Injectable({ providedIn: 'root' })
export class DossieService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  async montar(prints: File[], dataDoPix: string, valor: string): Promise<Dossie> {
    const dados = new FormData();
    prints.forEach((p) => dados.append('imagens', p));
    if (dataDoPix) dados.append('dataDoPix', dataDoPix);
    if (valor.trim()) dados.append('valor', valor.trim());
    try {
      return await firstValueFrom(this.http.post<Dossie>('/api/dossie', dados));
    } catch (e) {
      if (e instanceof HttpErrorResponse) {
        if (e.status === 401) this.auth.sair('Sua sessão expirou. Entre de novo para continuar.');
        const corpo = e.error as { detail?: string } | null;
        throw erroDaApi(e.status, corpo?.detail);
      }
      throw erroDaApi(0);
    }
  }
}

/** Rótulo curto e cor (classe CSS) para cada situação do prazo de 80 dias. */
export function aparenciaDoPrazo(status: StatusPrazo): { rotulo: string; classe: string } {
  switch (status) {
    case 'dentro_do_prazo': return { rotulo: 'Dentro do prazo', classe: 'prazo--ok' };
    case 'ultimo_dia': return { rotulo: 'Último dia', classe: 'prazo--atencao' };
    case 'vencido': return { rotulo: 'Prazo encerrado', classe: 'prazo--vencido' };
    case 'data_invalida': return { rotulo: 'Data inválida', classe: 'prazo--atencao' };
    default: return { rotulo: 'Prazo não calculado', classe: 'prazo--neutro' };
  }
}

export function formatarDataBr(iso: string | null): string {
  if (!iso) return '';
  const [a, m, d] = iso.split('-');
  return `${d}/${m}/${a}`;
}
