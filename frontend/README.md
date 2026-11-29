# Sentinela Pix — front-end (Angular + TypeScript)

Interface do Sentinela Pix. Telas: entrar/criar conta, analisar (print ou texto), resultado com os trechos marcados e "Caí no golpe" (dossiê).

Angular 22, componentes standalone, signals, rotas com hash (`#/analisar`), HttpClient com interceptor que anexa o token JWT.

## Rodar em desenvolvimento
Com a API Spring rodando em `localhost:8080`:

```bash
cd frontend
npm ci
npm start        # http://localhost:4200 (chamadas /api vão para :8080 pelo proxy.conf.json)
```

## Testes e build
```bash
npm test -- --watch=false   # testes unitários (Vitest)
npm run build               # gera dist/sentinela-pix/browser
```

## Em produção
O `Dockerfile` da raiz compila este projeto e copia o resultado para `src/main/resources/static` antes de empacotar o Spring. A interface em HTML/JS puro que está nessa pasta é mantida só para os testes automáticos e como reserva.

## Acessibilidade
Link "pular para o conteúdo", foco visível, foco movido a cada troca de tela, região `aria-live` para avisos, abas com setas do teclado, contrastes conferidos e `prefers-reduced-motion`.
