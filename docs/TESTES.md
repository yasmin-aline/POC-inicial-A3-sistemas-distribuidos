# Testes — Pix Seguro

Este documento reúne os testes do projeto: o que existe, como rodar e o que foi verificado em cada camada.

## 1. Testes automatizados do back-end (JUnit 5 + Spring Boot Test)

Rodar: `mvn clean test` (precisa de Java 17 e Maven; usa H2 em memória e não precisa de chave do Gemini nem de MySQL instalado).

| Classe | Testes | O que cobre |
|---|---:|---|
| `AnalisadorPorRegrasTest` | 3 | regras locais de texto (sinais de golpe, mensagem normal) |
| `PixPreflightTest` | 9 | verificação do Pix antes de pagar (valor, chave, histórico) |
| `ServicosTest` | 4 | regras dos services de mensagem, chave e denúncia |
| `FluxoCompletoTest` | 4 | fluxo ponta a ponta via MockMvc com banco |
| `IaForaDoArTest` | 1 | texto continua funcionando com a IA indisponível (fallback local) |
| `AnaliseImagemTest` | 9 | **análise de print** (ver abaixo) |
| `TipoImagemTest` | 2 | detecção PNG/JPEG/WebP pelos bytes |
| `LimiteImagemTest` | 1 | limite por IP: 3ª análise no minuto recebe 429 com `Retry-After` |
| `AuthTest` | 11 | **JWT**: cadastro (sem expor senha), e-mail repetido 409, dados inválidos 400, login, 401 igual para senha errada e e-mail inexistente, sem token / token inválido / expirado / assinado com outra chave = 401, páginas públicas |
| `UsuarioCrudTest` | 6 | **CRUD de usuários** + persistência: consultar, atualizar nome, trocar senha (400/403/200), excluir, só hash BCrypt no banco |
| `DenunciaCrudTest` | 9 | **CRUD de alertas** + persistência: criar, listar, consultar, atualizar, excluir, alerta alheio = 404, 400, 401, alerta fica sem dono ao apagar a conta (`SET NULL`) |
| `TentativaCrudTest` | 8 | **CRUD de transações simuladas** + persistência: criar, listar, consultar, atualizar observação (PATCH), excluir, posse, 400/404/401, apagar a conta apaga as transações (`CASCADE`) |
| `LimiteAutenticacaoTest` | 1 | 4ª tentativa de login no minuto recebe 429 com `Retry-After` |
| **Total** | **68** | |

> **Atenção às variáveis de ambiente:** se o terminal ainda tiver `SPRING_PROFILES_ACTIVE=mysql` (ou `SPRING_DATASOURCE_*`) exportadas de uma execução do app, o `mvn test` usa o MySQL e **grava contas e registros de teste nele**. Para rodar sempre em H2, num Git Bash:
> ```bash
> env -u SPRING_PROFILES_ACTIVE -u SPRING_DATASOURCE_URL -u SPRING_DATASOURCE_USERNAME -u SPRING_DATASOURCE_PASSWORD mvn clean test
> ```
> Rodar a suíte contra o MySQL também é válido (prova que as migrations e as chaves estrangeiras funcionam nele), mas use um banco descartável.

Os testes antigos de API (`FluxoCompletoTest`, `PixPreflightTest`, `AnaliseImagemTest`, `IaForaDoArTest`, `LimiteImagemTest`) importam `AuthTestConfig`, que cria uma conta de teste e manda o token em toda chamada. `ContaDeTeste` cria contas reais pela API (cadastro + login) para os testes de CRUD e de posse dos dados.

**Cobertura pedida pelo edital:** persistência (CRUD de usuários, transações, alertas) em `UsuarioCrudTest`, `DenunciaCrudTest` e `TentativaCrudTest` (conferem o banco por repositório, não só a resposta HTTP); API (criar, consultar, atualizar, erros) nas mesmas classes e em `AuthTest`.

### `AnaliseImagemTest` — análise de print
Usa um **Gemini falso** (servidor HTTP do próprio JDK) apontado por `pixseguro.ia.base-url`, então o teste não gasta
cota nem depende de internet. Casos:

| Caso | Resultado esperado |
|---|---|
| print de "falso parente pedindo Pix" | 200, risco ALTO, `imagemArmazenada=false`, **nenhuma linha gravada no banco** |
| envio de PNG | a imagem chega ao Gemini em base64 com o tipo detectado **pelos bytes**, não pelo nome |
| imagem sem conversa legível | 422 |
| resposta malformada da IA | 503 |
| arquivo que não é imagem | 415, sem chamar a IA |
| arquivo vazio | 400 |
| imagem maior que 5 MB | 413 |
| requisição sem a parte `imagem` | 400 |
| configuração de upload | `file-size-threshold=5MB` (arquivo fica em memória, não em disco temporário) |

## 2. Verificação do limitador (sem Maven)
A lógica de `LimitadorDeRequisicoes` é Java puro e foi testada isoladamente: 1ª e 2ª passam, 3ª bloqueia, outro IP
não é afetado, libera exatamente ao completar 60 s, limite `0` desliga e a limpeza com muitas chaves não quebra.

## 3. Testes da interface (navegador real)
Scripts em `docs/checkpoint3/auditoria/` (Playwright + Chrome), rodados contra a página real com uma API simulada
(`fake_api.py`, respostas fixas ALTO/MÉDIO/BAIXO, 503 e 422).

| Verificação | Resultado |
|---|---|
| `teclado.py` — teclado, foco, leitor de tela, reflow, zoom, alvos de toque, movimento reduzido | **18/18 passaram** (`auditoria/teclado.txt`) |
| `audit.py` — axe-core (WCAG 2.0/2.1/2.2 A e AA + boas práticas) em 5 estados da tela | **0 violações** nos 5 estados; antes das correções havia 3 (`audit_antes.txt` × `audit_depois.txt`) |
| `auth_flow.py` — tela de entrada: erro de login, cadastro, e-mail repetido, sessão que expira (401), Sair, recarregar a página, Enter envia, 375 px sem rolagem lateral, axe em login/cadastro/logada | **22/22 passaram**, 0 violações |
| `contraste.py` — razão de contraste de cada par de cores | **24/24 ok** depois das correções (`auditoria/contraste.txt`) |

Detalhes e prints: `docs/ACESSIBILIDADE-E-CORES.md`.

## 4. Teste manual / de aceitação (roteiro)
Faça com o app rodando (local ou no Render) e `GEMINI_API_KEY` configurada.

| # | Passo | Esperado |
|---|---|---|
| 0 | Abrir `/`, criar conta, sair e entrar de novo | entra direto após criar; senha errada mostra "E-mail ou senha incorretos."; após Sair a tela volta ao login |
| 1 | Entrar e ver a tela principal | página carrega, aba "Enviar print" ativa |
| 2 | Escolher `docs/exemplos/print-falso-parente.png` e clicar "Analisar" | risco **ALTO** com sinais (urgência, pedido de Pix, número novo) e próximo passo |
| 3 | Escolher `docs/exemplos/print-conversa-normal.png` | risco **BAIXO** |
| 4 | Enviar um `.gif` ou `.pdf` | mensagem clara de formato não aceito (415) |
| 5 | Enviar uma foto qualquer (ex.: paisagem) | "não parece uma conversa" (422) |
| 6 | Iniciar com `PIXSEGURO_IA_OFFLINE=true` e enviar um print | erro de IA indisponível com orientação de colar o texto (503) |
| 7 | Aba "Colar texto", colar uma mensagem suspeita | análise local por regras funciona mesmo sem IA |
| 8 | Enviar 11 prints em menos de 1 minuto | a 11ª recebe 429 "aguarde um minuto" |
| 9 | Navegar só com Tab/Enter/Setas | todos os controles alcançáveis, foco visível |
| 10 | Abrir `/swagger-ui.html` e `/actuator/health` | documentação aparece; health = `UP` |

## 5. Execução automática no GitHub Actions
O arquivo `.github/workflows/testes.yml` roda a cada push: no back-end, `mvn clean test` (Java 17, JUnit 5, banco H2 em
memória); no front-end, `npm ci`, `ng test` (Vitest) e `npm run build`. O resultado fica na aba **Actions** do
repositório, e os relatórios do JUnit ficam disponíveis como artefato da execução. Na última execução, os dois jobs
passaram.

## 6. Teste de desempenho (k6)
Script: `testes/desempenho.k6.js`. Mede o tempo de resposta da API publicada no Render (plano gratuito) em três cenários.
Os endpoints de análise de imagem e de dossiê ficam fora da carga (limite por IP e cota da IA); a IA é medida à parte,
com poucas chamadas.

Como rodar (a senha é digitada só no terminal):
```bash
winget install k6          # ou outro instalador do k6
k6 run -e BASE=https://SEU-APP.onrender.com -e EMAIL=usuario@teste -e SENHA=sua-senha -e PERFIL=normal testes/desempenho.k6.js
```
`PERFIL` aceita `normal` (10 usuários por 2 min), `pico` (sobe a 50 usuários, segura 1 min e desce) e `ia` (5 análises
de texto em sequência).

| Cenário | Usuários | Requisições | Req/s | Média | p95 | Máximo | Erros |
|---|---|---:|---:|---:|---:|---:|---:|
| Normal | 10 | 1.587 | 12,6 | 571,7 ms | 1,16 s | 2,5 s | 0,00% |
| Pico | até 50 | 3.512 | 30,5 | 1,03 s | 2,46 s | 7,68 s | 0,00% |
| IA (5 análises) | 1 | 5 análises | n/a | cerca de 2,1 s por análise | n/a | cerca de 4,0 s | 0,00% |

Critério adotado: p95 abaixo de 1,5 s e erros abaixo de 1%. O cenário normal atendeu; no pico o p95 passou do critério,
sem erros, o que é compatível com os recursos do plano gratuito. Cada cenário foi executado uma vez, de um único ponto de
rede (os tempos incluem a latência da internet).

## 7. Limites desta documentação
- Os testes JUnit rodam em H2. A compatibilidade das migrations com MySQL se confirma subindo o app com
  `SPRING_PROFILES_ACTIVE=mysql` (veja `docs/MYSQL.md`) ou no próprio TiDB Cloud em produção.
- Não houve teste de usabilidade automatizado nem teste com leitor de tela real; a avaliação com pessoas é feita à parte.
