# Acessibilidade e cores da interface

Referência: WCAG 2.2, níveis A e AA. Evidências em `docs/checkpoint3/evidencias/` e `docs/checkpoint3/auditoria/`.

## Acessibilidade — o que a interface faz

| Recurso | Como foi feito | Por que importa |
|---|---|---|
| Navegação por teclado | tudo é alcançável por Tab; abas com setas, Home e End | quem não usa mouse |
| Link "Pular para o conteúdo" | primeiro item da página, aparece ao focar | evita percorrer o cabeçalho |
| Foco visível | contorno de 3 px em `#0e6b63` (branco no cabeçalho escuro) | saber onde está |
| Área de envio | botão real "Escolher imagem" (antes era `div role=button` com botão dentro) | leitor de tela e teclado |
| Leitor de tela | região `role=status` anuncia "Analisando…" e o resultado; `aria-busy` no botão; foco vai ao título do resultado ou ao erro (`role=alert`) | quem não vê a tela |
| Texto alternativo | a prévia do print tem `alt` descrevendo a imagem | idem |
| Cor nunca é a única pista | cada risco tem **ícone + palavra + cor** (BAIXO: marca de verificação; MÉDIO: círculo com exclamação; ALTO: triângulo de alerta) | daltonismo |
| Alvos de toque | mínimo de 44 px de altura | celular, tremor nas mãos |
| Reflow | sem rolagem horizontal em 320 px e 360 px; texto a 200% também | tela pequena, zoom |
| Movimento reduzido | `prefers-reduced-motion` desliga transições | sensibilidade a movimento |
| Alto contraste do sistema | estilos para `forced-colors` | modo de alto contraste do Windows |
| Idioma | `lang="pt-BR"` | pronúncia correta do leitor |

## Resultado da auditoria

| Verificação | Antes | Depois |
|---|---|---|
| axe-core, 5 estados da tela | 3 violações (`nested-interactive` nos estados com a área de envio) | **0** |
| Roteiro de teclado/reflow/zoom | — | **18/18** |
| Contraste (24 pares) | 2 falhas: borda da área de envio 1,98:1 e foco 2,48:1 | **0 falhas** |

Correções feitas: dropzone reestruturada com botão real; borda da área de envio `#9dbcb8` → `#5f8a85` (3,73:1);
cor do foco `#5ab3a9` → `#0e6b63` (6,36:1); link "pular" com fundo branco para não se confundir com o logo.

Prints: `a1-skiplink`, `a2-foco-botao`, `a3-foco-analisar`, `a4-foco-resultado`, `a5-320px`.

## Cores da interface

| Papel | Cor | Uso | Contraste |
|---|---|---|---|
| Marca (verde-petróleo) | `#0e6b63` | botão principal, aba ativa, foco | 6,36:1 com branco |
| Marca escura | `#0a4f49` | cabeçalho, botão ao passar o mouse | 9,43:1 com branco |
| Marca clara | `#e3f3f1` | fundo do "próximo passo" | texto `#0a4f49`: 8,24:1 |
| Texto | `#14262a` | texto principal | 15,67:1 em branco |
| Texto suave | `#4a5f63` | textos de apoio | 6,76:1 em branco |
| Risco BAIXO (verde) | `#1d7a3e` sobre `#e6f4ea` | "parece seguro" | 4,73:1 |
| Risco MÉDIO (âmbar) | `#8a5a00` sobre `#fff3d6` | "desconfie" | 5,37:1 |
| Risco ALTO (vermelho) | `#b3261e` sobre `#fde8e6` | "parece golpe" | 5,56:1 |

**Por que essas escolhas**
- Verde-petróleo transmite calma e confiança (assunto é dinheiro e segurança), sem lembrar nenhum banco específico.
- Verde / âmbar / vermelho seguem a convenção de semáforo que o usuário já conhece, mas cada um é um tom escuro o
  bastante para ter texto legível sobre fundo claro.
- Todos os pares de texto passam de 4,5:1 (AA) e os ícones/bordas/foco passam de 3:1.
- Testadas simulações de protanopia, deuteranopia e escala de cinza (`cores-simulacoes.png`): os três níveis de
  risco continuam distinguíveis pelo ícone e pela palavra, mesmo quando as cores se aproximam.

## Como repetir a auditoria
Os scripts em `docs/checkpoint3/auditoria/` usam caminhos da máquina onde foram criados (`/home/claude/...`) e
precisam de `playwright` + `axe-core`. Para refazer na sua máquina, ajuste `AXE`, `URL` e os caminhos dos prints no
topo de cada script, suba `python fake_api.py` e rode `python audit.py` e `python teclado.py`.
O `contraste.py` roda sem dependências: `python contraste.py`.

## Limites
Auditoria automática cobre só parte do WCAG. Não houve teste com leitor de tela real nem com usuários.
