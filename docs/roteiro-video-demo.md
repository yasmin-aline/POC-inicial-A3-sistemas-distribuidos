# Roteiro do vídeo (até 10 min) — solução publicada em nuvem

**Antes de gravar**
1. Abra o link do Render uma vez para "acordar" o serviço (plano gratuito hiberna) e espere carregar.
2. Confirme `https://SEU-APP.onrender.com/actuator/health` → `UP`.
3. Deixe abertas: a página principal, `/swagger-ui.html` e os prints de `docs/exemplos/` (só prints fictícios).
4. Para o passo 6, tenha o local pronto: `PIXSEGURO_IA_OFFLINE=true mvn spring-boot:run` (porta 8080) **ou**
   mude essa variável no painel do Render e aguarde o redeploy (demora; prefira gravar o trecho local).
5. Mostre a barra de endereço do navegador com `https://...onrender.com` em pelo menos um momento do vídeo:
   é a prova de que está em nuvem.

**Roteiro**
1. (1 min) Problema: golpe do Pix (dados do 1º checkpoint) e a ideia: enviar o print da conversa.
2. (1 min) Arquitetura: diagrama de nuvem (usuário → Render → Gemini/banco) e o fluxo do print.
3. (3 min) Na URL pública: enviar `print-falso-parente.png` → "Parece golpe", sinais, próximo passo e "O que a IA leu".
   Depois `print-conversa-normal.png` → risco baixo.
4. (1 min) Privacidade: no Swagger da URL pública, `POST /api/mensagens/analise-imagem` mostrando
   `imagemArmazenada: false`; dizer que não existe tabela de imagens (DER) e que a chave da IA fica só no servidor.
5. (1 min) Acessibilidade: navegar só com Tab (link "pular", foco visível), mostrar a tela em 320 px e a paleta com
   ícone + palavra + cor.
6. (1 min) Falhas: PDF renomeado para .png (415); foto sem conversa (422); com IA offline (503) e a aba "Colar texto".
7. (1 min) Testes e entrega: `mvn clean test` verde, repositório no GitHub, deploy automático por push.
8. (1 min) Desafios e próximos passos.
