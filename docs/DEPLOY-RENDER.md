# Publicar o Pix Seguro na nuvem (Render)

Passo a passo para colocar a aplicação no ar com um link público (exigência do 3º checkpoint).
O repositório já traz `Dockerfile` e `render.yaml`, então o Render consegue construir e subir sozinho.

## O que você precisa
- Conta no GitHub com o repositório atualizado (veja "Subir no GitHub" no README).
- Conta gratuita em https://render.com (pode entrar com o GitHub).
- Uma chave da API Gemini (grátis em https://aistudio.google.com/apikey). Sem ela a aplicação sobe,
  mas a análise de **print** responde 503 (só a análise de texto funciona, com as regras locais).

## Passo a passo
1. No Render, clique em **New +** → **Blueprint** e escolha o repositório `POC-inicial-A3-sistemas-distribuidos`.
   O Render lê o `render.yaml` e propõe o serviço `pix-seguro` (tipo Web Service, runtime Docker, plano Free).
2. Quando pedir o valor de `GEMINI_API_KEY`, cole a sua chave. Ela fica guardada no Render, **nunca no código**.
3. Clique em **Apply**. O primeiro build leva alguns minutos (Maven baixa as dependências e compila).
4. Ao terminar, o Render mostra o endereço, algo como `https://pix-seguro-xxxx.onrender.com`.
5. Abra o endereço e teste:
   - `/` → a página principal;
   - `/swagger-ui.html` → documentação interativa da API;
   - `/actuator/health` → deve responder `{"status":"UP"}`.

> Alternativa sem Blueprint: **New +** → **Web Service** → repositório → Runtime **Docker** → adicione a variável
> `GEMINI_API_KEY` em *Environment*.

## Variáveis de ambiente
| Variável | Para que serve | Padrão |
|---|---|---|
| `GEMINI_API_KEY` | chave da API Gemini (obrigatória para analisar prints) | vazio |
| `GEMINI_MODEL` | modelo usado | `gemini-3.5-flash-lite` |
| `PIXSEGURO_LIMITE_IMAGEM_POR_MINUTO` | análises de print por IP por minuto (`0` desliga) | `10` |
| `PIXSEGURO_IA_OFFLINE` | `true` simula a IA fora do ar (para demonstrar o erro 503) | `false` |
| `JWT_SECRET` | chave que assina os tokens de login (32+ caracteres). O `render.yaml` pede ao Render que gere uma | aleatória a cada reinício (e os logins caem) |
| `JWT_EXPIRA_EM_MINUTOS` | validade do token | `120` |
| `PIXSEGURO_LIMITE_AUTH_POR_MINUTO` | tentativas de login/cadastro por IP por minuto (`0` desliga) | `10` |
| `SPRING_PROFILES_ACTIVE` | `mysql` para usar MySQL | vazio (H2) |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | banco em nuvem (MySQL `jdbc:mysql://...` ou PostgreSQL `jdbc:postgresql://...`) | H2 em memória |

## O que esperar do plano gratuito
- **Hibernação:** depois de ~15 min sem acesso o serviço dorme; o primeiro acesso seguinte demora cerca de um minuto.
  Antes de gravar o vídeo ou apresentar, abra o link uma vez para "acordar" a aplicação.
- **Banco H2 em memória:** os dados (denúncias, tentativas) somem a cada reinício. Para a demonstração isso basta.
  Para persistir (e atender o "banco em nuvem" do edital), use um banco hospedado e preencha as variáveis
  `SPRING_DATASOURCE_*` no painel do Render (o Flyway cria as tabelas sozinho). Com MySQL, defina também
  `SPRING_PROFILES_ACTIVE=mysql`; veja `docs/MYSQL.md`. Se o provedor só tiver PostgreSQL, funciona sem mudar código.
- **Contas somem com o H2:** sem banco externo, os usuários cadastrados também se perdem a cada reinício.
- **Limite por IP em memória:** vale por instância e, atrás do proxy do Render, o IP vem do cabeçalho
  `X-Forwarded-For` (já configurado em `server.forward-headers-strategy=framework`).
- **Cota do Gemini:** o plano gratuito da API tem limite de uso; o limitador por IP ajuda a não esgotá-lo.

## Atualizar a versão publicada
Basta dar `git push` na branch `main`: o Render refaz o build e publica de novo automaticamente.

## Conferir se a privacidade do print continua valendo na nuvem
O print é lido em memória e enviado só ao Gemini; não é gravado em banco, disco nem log.
Os logs do Render (aba *Logs*) mostram apenas as linhas normais do Spring Boot.
