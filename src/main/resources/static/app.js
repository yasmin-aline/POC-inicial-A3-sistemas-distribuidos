(function () {
  'use strict';

  var MAX_BYTES = 5 * 1024 * 1024;
  var TIPOS = ['image/png', 'image/jpeg', 'image/webp'];

  var $ = function (id) { return document.getElementById(id); };
  var arquivoAtual = null;
  var urlPrevia = null;


  // ---------- sessão (token JWT guardado só nesta aba, em sessionStorage) ----------
  var CHAVE_TOKEN = 'pixseguro.token';
  var CHAVE_NOME = 'pixseguro.nome';
  var modoCadastro = false;

  function guardado(chave) { try { return sessionStorage.getItem(chave); } catch (e) { return null; } }
  function guardar(chave, valor) {
    try { if (valor == null) sessionStorage.removeItem(chave); else sessionStorage.setItem(chave, valor); } catch (e) { /* sem armazenamento: vale só nesta página */ }
  }
  var memoria = { token: null, nome: null };
  function token() { return memoria.token || guardado(CHAVE_TOKEN); }
  function cabecalhoAuth() { var t = token(); return t ? { 'Authorization': 'Bearer ' + t } : {}; }

  function mostrarArea(logado) {
    $('area-auth').hidden = logado;
    $('area-app').hidden = !logado;
    $('sair').hidden = !logado;
    $('sessao-nome').hidden = !logado;
    $('sessao-nome').textContent = logado ? (memoria.nome || guardado(CHAVE_NOME) || '') : '';
  }

  function sair(mensagem) {
    memoria.token = null; memoria.nome = null;
    guardar(CHAVE_TOKEN, null); guardar(CHAVE_NOME, null);
    $('resultado').replaceChildren();
    mostrarArea(false);
    definirModo(false);
    if (mensagem) erroAuth(mensagem);
    anunciar(mensagem || 'Você saiu da conta.');
    $('auth-email').focus();
  }
  $('sair').addEventListener('click', function () { sair(); });

  function definirModo(cadastro) {
    modoCadastro = cadastro;
    $('campo-nome').hidden = !cadastro;
    $('auth-senha-ajuda').hidden = !cadastro;
    $('auth-senha').setAttribute('autocomplete', cadastro ? 'new-password' : 'current-password');
    $('auth-titulo').textContent = cadastro ? 'Crie sua conta' : 'Entre para analisar';
    $('auth-sub').textContent = cadastro
      ? 'Leva menos de um minuto. Sua senha é guardada de forma protegida, nunca em texto puro.'
      : 'Use seu e-mail e senha. Assim seus alertas e simulações ficam só seus.';
    $('auth-enviar').textContent = cadastro ? 'Criar conta' : 'Entrar';
    $('auth-troca-texto').textContent = cadastro ? 'Já tem conta?' : 'Ainda não tem conta?';
    $('auth-troca').textContent = cadastro ? 'Entrar' : 'Criar conta';
    limparErroAuth();
  }
  $('auth-troca').addEventListener('click', function () { definirModo(!modoCadastro); $('auth-email').focus(); });

  function erroAuth(msg) { var e = $('auth-erro'); e.textContent = msg; e.hidden = false; }
  function limparErroAuth() { var e = $('auth-erro'); e.textContent = ''; e.hidden = true; }

  function pedir(url, corpo) {
    return fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(corpo) })
      .then(function (r) { return r.json().catch(function () { return {}; }).then(function (c) { return { ok: r.ok, status: r.status, corpo: c }; }); });
  }

  $('form-auth').addEventListener('submit', function (ev) {
    ev.preventDefault();
    limparErroAuth();
    var nome = $('auth-nome').value.trim(), email = $('auth-email').value.trim(), senha = $('auth-senha').value;
    if (modoCadastro && !nome) { erroAuth('Informe seu nome.'); $('auth-nome').focus(); return; }
    if (!email || email.indexOf('@') < 1) { erroAuth('Informe um e-mail válido.'); $('auth-email').focus(); return; }
    if (!senha || (modoCadastro && senha.length < 8)) {
      erroAuth(modoCadastro ? 'A senha deve ter de 8 a 72 caracteres.' : 'Informe sua senha.'); $('auth-senha').focus(); return;
    }
    var botao = $('auth-enviar'), rotulo = botao.textContent;
    botao.disabled = true; botao.textContent = 'Aguarde…';
    var passo = modoCadastro ? pedir('/api/auth/register', { nome: nome, email: email, senha: senha }) : Promise.resolve({ ok: true });
    passo.then(function (r) {
      if (!r.ok) return r;
      return pedir('/api/auth/login', { email: email, senha: senha });
    }).then(function (r) {
      if (!r.ok) {
        var msgs = { 400: 'Confira os campos e tente de novo.', 401: 'E-mail ou senha incorretos.',
                     409: 'Já existe uma conta com esse e-mail. Tente entrar.', 429: 'Muitas tentativas seguidas. Aguarde um minuto.' };
        erroAuth((r.status === 400 && r.corpo && r.corpo.detail && r.corpo.detail !== 'Requisição inválida') ? r.corpo.detail : (msgs[r.status] || 'Não foi possível concluir. Tente novamente.'));
        return;
      }
      memoria.token = r.corpo.accessToken;
      memoria.nome = modoCadastro ? nome : (email.split('@')[0]);
      guardar(CHAVE_TOKEN, memoria.token); guardar(CHAVE_NOME, memoria.nome);
      $('auth-senha').value = '';
      mostrarArea(true);
      $('conteudo').focus();
      anunciar('Você entrou na conta.');
    }).catch(function () { erroAuth('Sem conexão com o servidor. Verifique se a aplicação está rodando.'); })
      .then(function () { botao.disabled = false; botao.textContent = modoCadastro ? 'Criar conta' : 'Entrar'; });
  });

  mostrarArea(!!token());

  // ---------- abas ----------
  var abas = document.querySelectorAll('.aba');
  abas.forEach(function (aba) {
    aba.addEventListener('click', function () { trocarAba(aba.dataset.aba); });
    aba.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowRight' || e.key === 'ArrowLeft' || e.key === 'Home' || e.key === 'End') {
        var outra = e.key === 'Home' ? 'print' : e.key === 'End' ? 'texto' : (aba.dataset.aba === 'print' ? 'texto' : 'print');
        e.preventDefault();
        trocarAba(outra);
        $('aba-' + outra).focus();
      }
    });
  });
  function trocarAba(nome) {
    abas.forEach(function (a) {
      var ativa = a.dataset.aba === nome;
      a.setAttribute('aria-selected', String(ativa));
      a.tabIndex = ativa ? 0 : -1;
    });
    $('painel-print').hidden = nome !== 'print';
    $('painel-texto').hidden = nome !== 'texto';
    $('resultado').replaceChildren();
  }

  // ---------- seleção do print ----------
  var zona = $('zona');
  $('escolher').addEventListener('click', function () { $('arquivo').click(); });
  // Conveniência para o mouse: clicar na área vazia também abre o seletor (teclado usa o botão acima).
  zona.addEventListener('click', function (e) {
    if (!e.target.closest('button') && !$('zona-vazia').hidden) $('arquivo').click();
  });
  $('arquivo').addEventListener('change', function (e) { escolher(e.target.files[0]); e.target.value = ''; });
  ['dragenter', 'dragover'].forEach(function (ev) {
    zona.addEventListener(ev, function (e) { e.preventDefault(); zona.classList.add('arrastando'); });
  });
  ['dragleave', 'drop'].forEach(function (ev) {
    zona.addEventListener(ev, function (e) { e.preventDefault(); zona.classList.remove('arrastando'); });
  });
  zona.addEventListener('drop', function (e) { escolher(e.dataTransfer.files[0]); });
  document.addEventListener('paste', function (e) {
    if ($('painel-print').hidden) return;
    var itens = e.clipboardData ? e.clipboardData.files : [];
    if (itens.length) escolher(itens[0]);
  });
  $('remover').addEventListener('click', function (e) { e.stopPropagation(); limpar(); $('escolher').focus(); });

  function escolher(arq) {
    if (!arq) return;
    $('resultado').replaceChildren();
    if (TIPOS.indexOf(arq.type) < 0) { return mostrarErro('Formato não suportado', 'Envie uma imagem PNG, JPEG ou WEBP.'); }
    if (arq.size > MAX_BYTES) { return mostrarErro('Imagem muito grande', 'O limite é 5 MB. Tente um print menor.'); }
    limpar();
    arquivoAtual = arq;
    urlPrevia = URL.createObjectURL(arq); // fica só no navegador até o envio
    $('previa').src = urlPrevia;
    $('previa').alt = 'Prévia do print selecionado: ' + (arq.name || 'imagem colada');
    $('previa-nome').textContent = arq.name || 'imagem colada';
    $('previa-tamanho').textContent = formatarTamanho(arq.size);
    $('zona-vazia').hidden = true;
    $('zona-previa').hidden = false;
    $('analisar-print').disabled = false;
    anunciar('Imagem selecionada: ' + (arq.name || 'imagem colada') + ', ' + formatarTamanho(arq.size) + '. Use o botão Analisar print.');
  }
  function limpar() {
    arquivoAtual = null;
    if (urlPrevia) { URL.revokeObjectURL(urlPrevia); urlPrevia = null; }
    $('previa').removeAttribute('src');
    $('previa').alt = '';
    $('zona-vazia').hidden = false;
    $('zona-previa').hidden = true;
    $('analisar-print').disabled = true;
  }
  function formatarTamanho(b) { return b < 1048576 ? Math.round(b / 1024) + ' KB' : (b / 1048576).toFixed(1) + ' MB'; }

  function anunciar(msg) { $('status').textContent = ''; setTimeout(function () { $('status').textContent = msg; }, 50); }

  // ---------- chamadas à API ----------
  $('analisar-print').addEventListener('click', function () {
    if (!arquivoAtual) return;
    var dados = new FormData();
    dados.append('imagem', arquivoAtual);
    enviar($('analisar-print'), '/api/mensagens/analise-imagem', { method: 'POST', body: dados });
  });

  var texto = $('texto');
  texto.addEventListener('input', function () {
    $('contador').textContent = texto.value.length;
    $('analisar-texto').disabled = texto.value.trim() === '';
  });
  $('analisar-texto').addEventListener('click', function () {
    enviar($('analisar-texto'), '/api/mensagens/analise', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texto: texto.value })
    });
  });

  function enviar(botao, url, opcoes) {
    var rotulo = botao.textContent;
    botao.disabled = true;
    botao.classList.add('carregando');
    botao.setAttribute('aria-busy', 'true');
    botao.textContent = 'Analisando…';
    anunciar('Analisando. Isso pode levar alguns segundos.');
    $('resultado').replaceChildren();
    opcoes.headers = Object.assign({}, opcoes.headers, cabecalhoAuth());
    fetch(url, opcoes)
      .then(function (r) {
        return r.json().catch(function () { return {}; }).then(function (corpo) { return { ok: r.ok, status: r.status, corpo: corpo }; });
      })
      .then(function (r) {
        if (r.ok) return mostrarResultado(r.corpo);
        if (r.status === 401) return sair('Sua sessão expirou. Entre de novo para continuar.');
        var detalhe = r.corpo && r.corpo.detail;
        var titulos = { 413: 'Imagem muito grande', 415: 'Formato não suportado', 422: 'Não consegui ler uma conversa nessa imagem',
                        429: 'Muitas tentativas seguidas', 503: 'A leitura por IA está indisponível' };
        mostrarErro(titulos[r.status] || 'Algo deu errado', detalhe || 'Tente novamente em instantes.', r.status === 503 || r.status === 422);
      })
      .catch(function () { mostrarErro('Sem conexão com o servidor', 'Verifique se a aplicação está rodando e tente de novo.'); })
      .then(function () {
        botao.classList.remove('carregando');
        botao.removeAttribute('aria-busy');
        botao.textContent = rotulo;
        botao.disabled = botao.id === 'analisar-print' ? !arquivoAtual : texto.value.trim() === '';
      });
  }

  // ---------- resultado (tudo via textContent: nada vindo da IA vira HTML) ----------
  var TITULOS = {
    ALTO: ['Parece golpe', 'Risco alto'],
    MEDIO: ['Tem sinais de alerta', 'Risco médio'],
    BAIXO: ['Não encontramos sinais comuns de golpe', 'Risco baixo']
  };
  var PASSOS = {
    NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL: 'Não pague agora. Confirme por outro canal: ligue para a pessoa em um número que você já conhecia ou fale pessoalmente.',
    SEGUIR_COM_PAGAMENTO_CONFERINDO_NOME: 'Se for pagar, confira o nome do recebedor no aplicativo do seu banco antes de confirmar.'
  };
  var ICONES = {
    ALTO: 'M12 8v5m0 3h.01M10.3 3.9L2.4 18a2 2 0 001.7 3h15.8a2 2 0 001.7-3L13.7 3.9a2 2 0 00-3.4 0z',
    MEDIO: 'M12 8v5m0 3h.01M12 3a9 9 0 100 18 9 9 0 000-18z',
    BAIXO: 'M5 13l4 4L19 7'
  };

  function el(tag, classe, conteudo) {
    var n = document.createElement(tag);
    if (classe) n.className = classe;
    if (conteudo != null) n.textContent = conteudo;
    return n;
  }
  function secao(titulo, filho) { var s = el('div'); s.append(el('h3', null, titulo), filho); return s; }

  function mostrarResultado(r) {
    var t = TITULOS[r.risco] || ['Resultado', ''];
    var raiz = el('article', 'resultado resultado--' + r.risco);

    var topo = el('div', 'resultado__topo');
    var selo = el('span', 'resultado__selo');
    selo.innerHTML = '<svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="' + (ICONES[r.risco] || ICONES.MEDIO) + '"/></svg>';
    var titulos = el('div');
    titulos.append(el('h2', 'resultado__titulo', t[0]),
      el('p', 'resultado__nivel', t[1] + (r.pontuacao != null ? ' · pontuação ' + r.pontuacao + '/10' : '')));
    topo.append(selo, titulos);

    var corpo = el('div', 'resultado__corpo');
    if (r.sinais && r.sinais.length) {
      var lista = el('ul');
      r.sinais.forEach(function (s) { lista.append(el('li', null, s)); });
      corpo.append(secao('O que chamou atenção', lista));
    }
    if (r.dica) corpo.append(secao('Orientação', el('p', null, r.dica)));
    if (PASSOS[r.proximoPasso]) corpo.append(el('div', 'passo', PASSOS[r.proximoPasso]));
    if (r.textoExtraido) {
      var d = el('details'); d.append(el('summary', null, 'O que a IA leu no print'), el('p', 'leitura', r.textoExtraido));
      corpo.append(d);
    }
    var aviso = r.aviso || 'A IA pode errar. Ausência de sinais não prova que o pagamento é seguro.';
    corpo.append(el('p', 'aviso', aviso));

    raiz.append(topo, corpo);
    $('resultado').replaceChildren(raiz);
    var titulo = raiz.querySelector('.resultado__titulo');
    titulo.tabIndex = -1;
    titulo.focus();
    anunciar('Análise concluída: ' + t[0] + '. ' + t[1] + '.');
  }

  function mostrarErro(titulo, detalhe, informativo) {
    var e = el('div', 'erro' + (informativo ? ' erro--info' : ''));
    e.setAttribute('role', 'alert');
    e.append(el('strong', null, titulo), el('p', null, detalhe));
    e.tabIndex = -1;
    $('resultado').replaceChildren(e);
    e.focus();
    anunciar(titulo + '. ' + detalhe);
  }
})();
