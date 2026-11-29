# Pix Seguro — Sentinela Pix (PoC)

API Java 17 + Spring Boot que simula uma pré-análise de uma tentativa Pix **antes de uma confirmação fictícia**. Cruza dados sintéticos do simulador, relatos locais por hash e sinais de uma mensagem opcional. Retorna uma decisão explicável e registra o resultado.

> É uma simulação. Não inicia, intercepta, autoriza ou bloqueia transferências reais. Não se conecta ao Bradesco, ao Banco Central, ao DICT nem a titulares de chaves. Use somente dados fictícios.

## Executar localmente

```bash
mvn spring-boot:run
```

- Tela web: `http://localhost:8080/` (criar conta ou entrar; depois enviar print ou colar texto)
- Swagger UI: `http://localhost:8080/swagger-ui.html` (botão **Authorize** para colar o token JWT)
- Saúde: `GET /actuator/health`

Por padrão o banco é H2 em memória (nada para instalar). Com MySQL: veja [`docs/MYSQL.md`](docs/MYSQL.md) ou rode tudo com `docker compose up --build`.
Flyway aplica migrations versionadas (uma pasta por banco). Os exemplos de denúncia são seedados de forma idempotente, por padrão (`PIXSEGURO_SEED_DEMO=true`).

## Autenticação (JWT)

Todas as rotas `/api/**` exigem `Authorization: Bearer <token>`, exceto `/api/auth/**`. O token (HS256, 120 min) é assinado com `JWT_SECRET` (32+ caracteres; sem ela a chave é aleatória e os logins caem a cada reinício). Senhas são guardadas com BCrypt.

| Recurso | Rotas | Quem enxerga |
|---|---|---|
| Cadastro e login | `POST /api/auth/register`, `POST /api/auth/login` | público (com limite de tentativas por IP) |
| Usuário | `GET/PUT/DELETE /api/usuarios/eu` | só a própria conta |
| Alertas (denúncias) | `POST /api/denuncias`, `GET /api/denuncias`, `GET/PUT/DELETE /api/denuncias/{id}` | cada pessoa vê e altera só os seus; ao apagar a conta o alerta fica para a comunidade, sem dono |
| Transações simuladas | `POST /api/sandbox/pix/preflight`, `GET /api/sandbox/pix/tentativas`, `GET/PATCH/DELETE /api/sandbox/pix/tentativas/{id}` | só da própria conta; ao apagar a conta elas são apagadas junto |
| Cenários de demonstração | `GET /api/sandbox/pix/cenarios` | qualquer conta logada |

Recurso de outra pessoa responde `404` (não revela que existe). Sem token ou com token inválido/expirado: `401`.

## Fluxo principal

`tentativa sintética` → validação pelo controller → `PixPreflightService` cruza sinais transacionais simulados, relatos locais e, se houver texto, análise Gemini/regras → classifica risco e recomenda ação → persiste hash, pontuação, decisão e snapshot dos sinais → devolve resposta com `transferenciaExecutada=false`.

Códigos da decisão:

- `SEGUIR_COM_CAUTELA`
- `PAUSAR_E_CONFIRMAR`
- `NAO_CONFIRMAR_E_PEDIR_AJUDA`

Os pesos são heurísticas demonstrativas, não probabilidades calibradas. Consulte [GUIA-CODIGO-E-SWAGGER.md](GUIA-CODIGO-E-SWAGGER.md) para o mapa completo dos componentes e cenários passo a passo no Swagger.

## Analisar print da conversa (novo)

Em vez de colar o texto, a pessoa envia uma foto/print da conversa (por exemplo, do WhatsApp). A IA (Gemini, multimodal) lê a imagem, transcreve o texto, procura sinais de golpe e devolve risco, sinais, orientação e o texto que leu.

- Rota: `POST /api/mensagens/analise-imagem` (`multipart/form-data`, campo `imagem`).
- Formatos: PNG, JPEG ou WEBP, até 5 MB. O tipo é conferido pelos bytes do arquivo, não pelo cabeçalho.
- **A imagem não é guardada**: fica só na memória da requisição (sem tabela, sem arquivo temporário, sem log). A resposta traz `imagemArmazenada: false`.
- Exige `GEMINI_API_KEY` (não há OCR local). Sem a IA a rota responde `503` e a tela sugere colar o texto, que continua funcionando pelo motor de regras.
- Outros códigos: `400` (sem arquivo), `413` (maior que 5 MB), `415` (formato inválido), `422` (a imagem não parece uma conversa legível).
- `GEMINI_BASE_URL` permite apontar para um servidor simulado (usado nos testes).
- **Limite de uso:** 10 análises de print por IP por minuto (`PIXSEGURO_LIMITE_IMAGEM_POR_MINUTO`, `0` desliga). Acima disso: `429` com `Retry-After`.

```bash
curl -X POST http://localhost:8080/api/mensagens/analise-imagem -F "imagem=@docs/exemplos/print-falso-parente.png"
```

Prints de exemplo (fictícios) em `docs/exemplos/`.

## Persistência e migrations

- `V1__cria_tabela_denuncia.sql`
- `V2__cria_tabela_pix_tentativa.sql`
- `V3__cria_cenarios_demo.sql`
- `V4__cria_tabela_usuario.sql`
- `V5__vincula_dados_ao_usuario.sql` (dono do alerta e da transação, observação da transação)

Há uma pasta de migrations por banco (`db/migration/h2`, `mysql`, `postgresql`); o Flyway escolhe a pasta pelo banco em uso.

- **H2 em memória** é o padrão (testes e uso rápido).
- **MySQL**: `SPRING_PROFILES_ACTIVE=mysql` + `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` (e `SPRING_DATASOURCE_URL` para um servidor em nuvem). Guia completo, inclusive como recuperar a senha do Workbench: [`docs/MYSQL.md`](docs/MYSQL.md).
- **PostgreSQL**: `SPRING_DATASOURCE_URL=jdbc:postgresql://...` com usuário e senha.

Um deploy padrão no Render não cria banco persistente por si só; aponte `SPRING_DATASOURCE_*` para um banco em nuvem se os registros precisarem sobreviver a reinícios.

## Gemini e fallback

- Sem `GEMINI_API_KEY`, a mensagem é analisada pelo motor local de regras.
- Com a chave, o servidor chama Gemini; não coloque segredo no cliente/front-end.
- Modelo configurável por `GEMINI_MODEL` (padrão `gemini-3.5-flash-lite`).
- Se o Gemini falhar, o motor local continua a análise.
- `PIXSEGURO_IA_OFFLINE=true` simula indisponibilidade remota.

## Testes

```bash
mvn clean test
```

68 testes automatizados (JUnit 5 + Spring Boot Test), com H2 em memória por padrão (se `SPRING_PROFILES_ACTIVE=mysql` estiver exportada no terminal, rodam no MySQL; veja `docs/TESTES.md`), incluindo login/JWT, CRUD de usuários, alertas e transações, posse dos dados e erros da API. A análise de print é testada com um Gemini falso, sem gastar cota. Detalhes, roteiro manual e auditoria da interface em [`docs/TESTES.md`](docs/TESTES.md).

## Publicar na nuvem

Passo a passo para o Render (Docker): [`docs/DEPLOY-RENDER.md`](docs/DEPLOY-RENDER.md).

## Documentação do 3º checkpoint

- [`docs/ACESSIBILIDADE-E-CORES.md`](docs/ACESSIBILIDADE-E-CORES.md): recursos de acessibilidade, paleta e contrastes.
- `docs/checkpoint3/`: arquitetura na nuvem, fluxo da análise de print, prints de evidência e scripts de auditoria.
- [`docs/roteiro-video-demo.md`](docs/roteiro-video-demo.md): roteiro do vídeo de demonstração.

## Rotas preservadas do fluxo original

`POST /api/chaves/consulta`, `POST /api/mensagens/analise`, `GET /api/autodiagnostico/perguntas`, `POST /api/autodiagnostico`, `POST /api/decisao` e `POST /api/denuncias` continuam disponíveis para os outros ramos do fluxograma.

## Limites

O print enviado pode conter dados de terceiros: use apenas conversas suas e, na demonstração, os exemplos fictícios. A leitura depende de um serviço externo (Gemini) e pode errar. A reputação é local e baseada em relatos não verificados. A API exige login (JWT) e limita tentativas por IP, mas não há moderação de denúncias nem recuperação de senha; não a use para coletar relatos reais. O limitador é em memória (vale por instância). H2 é volátil, SHA-256 simples não é segredo, e nenhum dado de tentativa deve ser interpretado como evidência bancária oficial.

## Front-end (Angular + TypeScript)

A interface fica em `frontend/` (Angular, componentes standalone, rotas com hash). O `Dockerfile` compila o Angular e copia o resultado para `src/main/resources/static` antes de empacotar o Spring, então o deploy continua sendo um único serviço. Para desenvolver: `cd frontend && npm ci && npm start` (com a API em `localhost:8080`). Detalhes em `frontend/README.md`. A interface antiga em HTML/JS puro permanece em `src/main/resources/static` apenas para os testes automáticos e como reserva.

## IA com base de conhecimento (RAG) e dossiê pós-golpe

O app cobre o antes e o depois do golpe: a análise de conversa cita fontes de uma base de conhecimento (Guia do MED do Banco Central e tipologias de golpe), e a tela "Caí no golpe" lê os prints e monta o dossiê para contestar o Pix (MED), com prazo de 80 dias calculado pelo servidor. Detalhes em `docs/RAG-E-DOSSIE.md`.
