// Teste de desempenho do Pix Seguro (k6).
// Uso (Git Bash):
//   k6 run -e BASE=https://SEU-APP.onrender.com -e EMAIL=seu@email -e SENHA=suasenha -e PERFIL=normal desempenho.k6.js
// PERFIL: normal | pico | ia
// A senha e digitada so no seu terminal. Nao compartilhe.
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE;
const PERFIL = __ENV.PERFIL || 'normal';

const perfis = {
  // uso comum: 10 usuarios simultaneos por 2 minutos
  normal: { executor: 'constant-vus', vus: 10, duration: '2m' },
  // pico: sobe a 50 usuarios simultaneos, segura 1 minuto e desce
  pico: {
    executor: 'ramping-vus', startVUs: 0,
    stages: [{ duration: '30s', target: 50 }, { duration: '1m', target: 50 }, { duration: '20s', target: 0 }],
  },
  // IA: 5 analises de texto em sequencia (mede o tempo do Gemini; poucas, para nao gastar a cota)
  ia: { executor: 'per-vu-iterations', vus: 1, iterations: 5, maxDuration: '3m' },
};

export const options = {
  scenarios: { carga: perfis[PERFIL] },
  thresholds: PERFIL === 'ia'
    ? { http_req_failed: ['rate<0.05'], http_req_duration: ['p(95)<20000'] }
    : { http_req_failed: ['rate<0.01'], http_req_duration: ['p(95)<1500'] },
};

export function setup() {
  // acorda o Render (plano gratis dorme) e faz login uma unica vez
  http.get(`${BASE}/actuator/health`, { timeout: '120s' });
  const r = http.post(`${BASE}/api/auth/login`,
    JSON.stringify({ email: __ENV.EMAIL, senha: __ENV.SENHA }),
    { headers: { 'Content-Type': 'application/json' } });
  check(r, { 'login 200': (x) => x.status === 200 });
  return { token: r.json('accessToken') };
}

export default function (d) {
  const h = { headers: { Authorization: `Bearer ${d.token}`, 'Content-Type': 'application/json' } };

  if (PERFIL === 'ia') {
    const r = http.post(`${BASE}/api/mensagens/analise`,
      JSON.stringify({ texto: 'Oi mae, mudei de numero. Meu celular quebrou. Faz um Pix de R$ 980 urgente, nao liga agora.' }),
      { ...h, timeout: '60s' });
    check(r, { 'analise 200': (x) => x.status === 200, 'tem risco': (x) => !!x.json('risco') });
    sleep(3);
    return;
  }

  check(http.get(`${BASE}/`), { 'home 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/actuator/health`), { 'health 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/sandbox/pix/cenarios`, h), { 'cenarios 200': (r) => r.status === 200 });
  check(http.get(`${BASE}/api/sandbox/pix/tentativas`, h), { 'tentativas 200': (r) => r.status === 200 });
  check(http.post(`${BASE}/api/chaves/consulta`, JSON.stringify({ chave: 'teste@exemplo.com' }), h),
    { 'consulta chave 200': (r) => r.status === 200 });
  sleep(1);
}
