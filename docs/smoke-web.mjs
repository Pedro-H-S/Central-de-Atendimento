import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

const base = process.env.CENTRAL_SMOKE_URL || 'http://127.0.0.1:8080/api';
const email = process.env.ADMIN_EMAIL;
const senha = process.env.ADMIN_PASSWORD;
if (!email || !senha) throw new Error('Configure ADMIN_EMAIL e ADMIN_PASSWORD para o teste dedicado.');
const marca = randomUUID().slice(0, 8);
const chave = () => randomUUID();

async function chamada(path, { token, method = 'GET', data, status = 200, binario = false } = {}) {
  const resposta = await fetch(base + path, {
    method, headers: { ...(token ? { Authorization: 'Bearer ' + token } : {}),
      ...(data && !(data instanceof FormData) ? { 'Content-Type': 'application/json' } : {}) },
    body: data instanceof FormData ? data : data ? JSON.stringify(data) : undefined,
  });
  assert.equal(resposta.status, status, method + ' ' + path + ' retornou ' + resposta.status +
    (resposta.status === status ? '' : ' ' + (await resposta.text()).slice(0, 300)));
  if (!resposta.ok || resposta.status === 204) return;
  if (binario) return resposta;
  return resposta.json();
}
const post = (path, token, data, status) => chamada(path, { token, data, status, method: 'POST' });
const get = (path, token, status) => chamada(path, { token, status });
const login = dados => post('/auth/login', null, dados);
const visitante = nome => post('/publico/sessoes', null, { nome }, 201);

await get('/conversas', null, 401);
await post('/publico/sessoes', null, { nome: 'x'.repeat(33 * 1024) }, 413);
await post('/auth/login', null, { email, senha: 'credencial-invalida' }, 401);
const { token: admin } = await login({ email, senha });
const departamento = await post('/departamentos', admin, { nome: 'Equipe ' + marca, ativo: true }, 201);
async function criarAtendente(prefixo, departamentoId = null) {
  const email = prefixo + marca + '@example.test';
  const senha = chave();
  const usuario = await post('/usuarios', admin, { nome: prefixo, email, senha, perfil: 'ATENDENTE', ativo: true, departamentoId }, 201);
  return { ...usuario, token: (await login({ email, senha })).token };
}
const a = await criarAtendente('a-');
const b = await criarAtendente('b-', departamento.id);
await get('/usuarios', a.token, 403);
await get('/webhooks/whatsapp', null, 404);
await post('/webhooks/whatsapp', null, {}, 404);
console.log('Autenticação, 401/403 e WhatsApp desativado.');

const um = await visitante('Visitante ' + marca);
const dois = await visitante('Outro visitante ' + marca);
const conversa = (await get('/publico/estado', um.token)).conversaId;
const outro = (await get('/publico/estado', dois.token)).conversaId;
assert.notEqual(conversa, outro);
const corpo = { texto: 'Mensagem de teste ' + marca, clientId: chave() };
const [primeira, repetida] = await Promise.all([
  post('/publico/mensagens', um.token, corpo), post('/publico/mensagens', um.token, corpo),
]);
assert.equal(primeira.id, repetida.id);
assert.equal((await get('/publico/mensagens', dois.token)).itens.length, 0);
assert.equal((await get('/publico/mensagens', um.token)).itens.length, 1);
await get('/publico/mensagens', admin, 401);
await get('/conversas', um.token, 401);
const fila = await get('/conversas?estado=AGUARDANDO&busca=' + encodeURIComponent('Visitante ' + marca), a.token);
assert.ok(fila.itens.some(x => x.id === conversa && x.naoLidas === 1));
console.log('Sessões isoladas, fila, busca e idempotência concorrente.');

const tentativas = await Promise.all([a, b].map(u => fetch(base + '/conversas/' + conversa + '/assumir', {
  method: 'POST', headers: { Authorization: 'Bearer ' + u.token },
})));
assert.equal(tentativas.filter(r => r.ok).length, 1);
assert.ok(tentativas.every(r => [200, 404, 409].includes(r.status)), 'Assumir: ' + tentativas.map(r => r.status));
const ganhou = tentativas[0].ok ? a : b;
const perdeu = ganhou.id === a.id ? b : a;
await get('/conversas/' + conversa + '/mensagens', perdeu.token, 404);
await post('/conversas/' + conversa + '/leitura', ganhou.token, { ate: primeira.id, visivel: true }, 204);
assert.equal((await get('/conversas/' + conversa, ganhou.token)).naoLidas, 0);
const resposta = await post('/conversas/' + conversa + '/mensagens', ganhou.token, { texto: 'Resposta fictícia', clientId: chave() });
assert.equal(resposta.status, 'ENVIADA');
assert.equal((await get('/publico/mensagens?apos=' + primeira.id, um.token)).itens[0].id, resposta.id);
await post('/publico/leitura', dois.token, { ate: resposta.id, visivel: true }, 404);
await post('/publico/leitura', um.token, { ate: resposta.id, visivel: false }, 204);
assert.equal((await get('/conversas/' + conversa + '/atualizacoes?ids=' + resposta.id, ganhou.token))[0].status, 'ENTREGUE');
await post('/publico/leitura', um.token, { ate: resposta.id, visivel: true }, 204);
assert.equal((await get('/publico/atualizacoes?ids=' + resposta.id, um.token))[0].status, 'VISUALIZADA');
console.log('Assumir em concorrência, resposta, atualização incremental e confirmações de entrega/leitura.');

function upload(bytes, nome) {
  const form = new FormData();
  form.append('mensagem', new Blob([JSON.stringify({ texto: '', clientId: chave() })], { type: 'application/json' }));
  form.append('arquivo', new Blob([bytes]), nome);
  return form;
}
const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a34sAAAAASUVORK5CYII=', 'base64');
await post('/conversas/' + conversa + '/mensagens', ganhou.token, upload('texto', 'falso.png'), 400);
await post('/conversas/' + conversa + '/mensagens', ganhou.token, upload(Buffer.alloc(5 * 1024 * 1024 + 1), 'grande.pdf'), 413);
const anexo = await post('/conversas/' + conversa + '/mensagens', ganhou.token, upload(png, 'imagem.png'));
assert.equal(anexo.anexo.mime, 'image/png');
const arquivo = await chamada('/publico/anexos/' + anexo.anexo.id, { token: um.token, binario: true });
assert.match(arquivo.headers.get('content-disposition'), /^attachment/);
assert.ok((await arquivo.arrayBuffer()).byteLength > 0);
await get('/publico/anexos/' + anexo.anexo.id, dois.token, 404);
await get('/anexos/' + anexo.anexo.id, perdeu.token, 404);
const cabecalho = '%PDF-1.4\n';
const objeto = '1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n';
const paginas = '2 0 obj\n<< /Type /Pages /Count 0 /Kids [] >>\nendobj\n';
const tabela = 'xref\n0 3\n0000000000 65535 f \n' +
  [cabecalho.length, cabecalho.length + objeto.length].map(n => String(n).padStart(10, '0') + ' 00000 n \n').join('');
const pdf = cabecalho + objeto + paginas + tabela +
  'trailer\n<< /Root 1 0 R /Size 3 >>\nstartxref\n' + (cabecalho.length + objeto.length + paginas.length) + '\n%%EOF\n';
const documento = await post('/conversas/' + conversa + '/mensagens', ganhou.token, upload(pdf, 'documento.pdf'));
assert.equal(documento.anexo.mime, 'application/pdf');
const pdfBaixado = await chamada('/publico/anexos/' + documento.anexo.id, { token: um.token, binario: true });
assert.equal(await pdfBaixado.text(), pdf);
if (um.upload) {
  const enviado = await post('/publico/mensagens', um.token, upload(png, 'visitante.png'));
  assert.equal(enviado.anexo.mime, 'image/png');
} else await post('/publico/mensagens', um.token, upload(png, 'visitante.png'), 403);
console.log('Anexos válidos, tipo e tamanho inválidos, download autorizado e isolamento.');

const movida = await post('/conversas/' + conversa + '/transferencias', ganhou.token, { usuarioId: perdeu.id, motivo: 'Teste fictício' });
assert.equal(movida.atendenteId, perdeu.id);
await get('/conversas/' + conversa, ganhou.token, 404);
assert.equal((await get('/conversas/' + conversa + '/transferencias', perdeu.token)).itens[0].motivo, 'Teste fictício');
await post('/conversas/' + conversa + '/encerrar', perdeu.token);
await post('/conversas/' + conversa + '/reabrir', perdeu.token);
assert.ok((await get('/conversas/' + conversa + '/mensagens', perdeu.token)).itens.some(m => m.id === primeira.id));
const naFila = await post('/conversas/' + conversa + '/transferencias', perdeu.token, { departamentoId: departamento.id });
assert.equal(naFila.estado, 'AGUARDANDO');
await get('/conversas/' + conversa, a.token, 404);
await get('/conversas/' + conversa, b.token);
await post('/conversas/' + conversa + '/assumir', b.token);
await post('/conversas/' + conversa + '/encerrar', b.token);
await post('/publico/mensagens', um.token, { texto: 'Novo atendimento', clientId: chave() });
assert.notEqual((await get('/publico/estado', um.token)).conversaId, conversa);
assert.equal((await get('/publico/mensagens', um.token)).itens.length, 1);
await post('/conversas/' + conversa + '/reabrir', b.token, undefined, 409);
assert.equal((await get('/publico/estado', dois.token)).conversaId, outro);
await post('/respostas-rapidas', admin, { atalho: 'Saudação ' + marca, conteudo: 'Olá, como podemos ajudar?', ativo: true }, 201);
assert.ok((await get('/respostas-rapidas', a.token)).itens.some(r => r.atalho === 'Saudação ' + marca));
const ficha = await post('/contatos', admin, { nome: 'Cadastro ' + marca }, 201);
assert.ok((await get('/contatos?busca=' + marca, admin)).itens.some(c => c.id === ficha.id));
await chamada('/contatos/' + ficha.id, { token: admin, method: 'DELETE', status: 204 });
console.log('Transferência, histórico, encerramento, reabertura, conflito, contatos e respostas rápidas.');
console.log('Smoke WEB concluído no banco dedicado.');
