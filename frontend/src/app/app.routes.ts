import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { AuthService } from './core/auth.service';

const exigeLogin: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.logado() ? true : inject(Router).createUrlTree(['/entrar']);
};

const soVisitante: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.logado() ? inject(Router).createUrlTree(['/']) : true;
};

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Sentinela Pix',
    canActivate: [exigeLogin],
    loadComponent: () => import('./pages/inicio').then((m) => m.Inicio),
  },
  {
    path: 'entrar',
    title: 'Entrar · Sentinela Pix',
    canActivate: [soVisitante],
    loadComponent: () => import('./pages/entrar').then((m) => m.Entrar),
  },
  {
    path: 'analisar',
    title: 'Vou pagar · Sentinela Pix',
    canActivate: [exigeLogin],
    loadComponent: () => import('./pages/analisar').then((m) => m.Analisar),
  },
  {
    path: 'resultado',
    title: 'Resultado da análise · Sentinela Pix',
    canActivate: [exigeLogin],
    loadComponent: () => import('./pages/resultado').then((m) => m.Resultado),
  },
  {
    path: 'dossie',
    title: 'Caí no golpe · Sentinela Pix',
    canActivate: [exigeLogin],
    loadComponent: () => import('./pages/dossie').then((m) => m.Dossie),
  },
  { path: '**', redirectTo: '' },
];
