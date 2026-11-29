import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-inicio',
  imports: [RouterLink],
  template: `
    <div class="pagina pagina--coluna">
      <section style="display:flex;flex-direction:column;gap:14px" aria-labelledby="t-inicio">
        <span class="rotulo">Olá, {{ auth.nome() }}</span>
        <h1 id="t-inicio" class="titulo-pagina">Em que momento você está?</h1>
        <p class="lead">O Sentinela Pix ajuda antes do pagamento, para evitar o golpe, e depois, para tentar recuperar o dinheiro.</p>
      </section>

      <div class="momentos">
        <article class="momento" aria-labelledby="t-antes">
          <span class="rotulo">Antes de pagar</span>
          <h2 id="t-antes">Vou pagar, mas desconfiei</h2>
          <p>Envie o print ou cole a conversa. A IA marca os trechos que parecem golpe e diz o que fazer antes de mandar o Pix.</p>
          <a class="botao" routerLink="/analisar">Analisar uma conversa</a>
        </article>

        <article class="momento momento--escuro" aria-labelledby="t-depois">
          <span class="rotulo">Depois do Pix</span>
          <h2 id="t-depois">Já paguei e caí no golpe</h2>
          <p>Envie os prints e receba um dossiê pronto para contestar o Pix no banco: linha do tempo, valores, chaves, indícios e o prazo do MED.</p>
          <a class="botao botao--claro" routerLink="/dossie">Montar meu dossiê</a>
        </article>
      </div>

      <p class="suave">
        As orientações vêm de uma base de conhecimento com fontes, entre elas o Guia do Mecanismo Especial de Devolução (MED)
        do Banco Central. A IA pode errar: confirme sempre com o seu banco.
      </p>
    </div>
  `,
})
export class Inicio {
  protected readonly auth = inject(AuthService);
}
