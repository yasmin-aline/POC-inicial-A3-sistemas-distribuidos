import { describe, expect, it } from 'vitest';
import { erroDaApi, validarImagem, MAX_BYTES } from './analise.service';
import { mensagemDeErroAuth } from './auth.service';

describe('validarImagem', () => {
  it('aceita PNG, JPEG e WEBP dentro do limite', () => {
    for (const type of ['image/png', 'image/jpeg', 'image/webp']) {
      expect(validarImagem({ type, size: 1000 })).toBeNull();
    }
  });
  it('recusa formato não suportado', () => {
    expect(validarImagem({ type: 'application/pdf', size: 10 })?.titulo).toBe('Formato não suportado');
  });
  it('recusa imagem acima de 5 MB', () => {
    expect(validarImagem({ type: 'image/png', size: MAX_BYTES + 1 })?.titulo).toBe('Imagem muito grande');
  });
});

describe('erroDaApi', () => {
  it('trata 503 e 422 como informativos', () => {
    expect(erroDaApi(503).informativo).toBe(true);
    expect(erroDaApi(422).informativo).toBe(true);
    expect(erroDaApi(500).informativo).toBe(false);
  });
  it('usa o detalhe devolvido pela API quando existe', () => {
    expect(erroDaApi(429, 'Aguarde um minuto').detalhe).toBe('Aguarde um minuto');
  });
  it('trata falta de conexão', () => {
    expect(erroDaApi(0).titulo).toBe('Sem conexão com o servidor');
  });
});

describe('mensagemDeErroAuth', () => {
  it('traduz os códigos mais comuns', () => {
    expect(mensagemDeErroAuth(401)).toBe('E-mail ou senha incorretos.');
    expect(mensagemDeErroAuth(409)).toContain('Já existe uma conta');
    expect(mensagemDeErroAuth(429)).toContain('Aguarde');
  });
  it('mostra o detalhe de validação no 400', () => {
    expect(mensagemDeErroAuth(400, 'Senha curta')).toBe('Senha curta');
    expect(mensagemDeErroAuth(400, 'Requisição inválida')).toBe('Confira os campos e tente de novo.');
  });
});
