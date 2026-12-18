import assert from 'node:assert/strict';
import { createHmac, randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';

const base = 'http://127.0.0.1:18081/api';
const webhook = base + '/webhooks/whatsapp';
const segredo = process.env.WHATSAPP_APP_SECRET;
const verificar = process.env.WHATSAPP_VERIFY_TOKEN;
const telefoneId = process.env.WHATSAPP_PHONE_NUMBER_ID;
if (!segredo || !verificar || !telefoneId || !process.env.ADMIN_EMAIL || !process.env.ADMIN_PASSWORD)
  throw new Error('Configure a instância fictícia local na porta 18081 e as variáveis do smoke.');

const resDesafio = await fetch(webhook + '?' + new URLSearchParams({
  'hub.mode': 'subscribe', 'hub.verify_token': verificar, 'hub.challenge': '1234',
}));
assert.equal(resDesafio.status, 200);
assert.equal(await resDesafio.text(), '1234');

const fixture = JSON.parse(await readFile(new URL('./fixtures/whatsapp-texto.json', import.meta.url), 'utf8'));
const mensagem = fixture.entry[0].changes[0].value.messages[0];
mensagem.id = 'wamid.fixture.' + randomUUID();
mensagem.text.body += ' ' + mensagem.id;
fixture.entry[0].changes[0].value.metadata.phone_number_id = telefoneId;
const corpo = JSON.stringify(fixture);
const assinatura = 'sha256=' + createHmac('sha256', segredo).update(corpo).digest('hex');
const evento = (body, tag) => fetch(webhook, {
  method: 'POST', headers: { 'Content-Type': 'application/json', ...(tag ? { 'X-Hub-Signature-256': tag } : {}) }, body,
});
assert.equal((await evento(corpo)).status, 403);
assert.equal((await evento(corpo + ' ', assinatura)).status, 403);
const replays = await Promise.all([evento(corpo, assinatura), evento(corpo, assinatura), evento(corpo, assinatura)]);
assert.deepEqual(replays.map(r => r.status), [200, 200, 200]);

const login = await fetch(base + '/auth/login', {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({
    email: process.env.ADMIN_EMAIL, senha: process.env.ADMIN_PASSWORD,
  }),
});
assert.equal(login.status, 200);
const { token } = await login.json();
const headers = { Authorization: 'Bearer ' + token };
const lista = await fetch(base + '/conversas?busca=15550101', { headers }).then(r => r.json());
const conversa = lista.itens.find(c => c.canal === 'WHATSAPP');
assert.ok(conversa);
const historico = await fetch(base + '/conversas/' + conversa.id + '/mensagens', { headers }).then(r => r.json());
assert.equal(historico.itens.filter(i => i.texto === mensagem.text.body).length, 1);
console.log('Verificação GET, assinatura ausente e alterada, três replays simultâneos e persistência única do webhook local.');
