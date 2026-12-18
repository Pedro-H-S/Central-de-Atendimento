import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { cenaInicial, responderDemo } from '../src/pages/demoDados.ts';

test('a demonstração cria um histórico fictício sem alterar as fixtures', () => {
  const antes = cenaInicial();
  const depois = responderDemo(antes, 1042, 'Mensagem de teste', new Date().toISOString());
  assert.equal(depois.mensagens[1042].at(-1).status, 'ENTREGUE');
  assert.equal(depois.mensagens[1042].at(-1).texto, 'Mensagem de teste');
  assert.equal(antes.mensagens[1042].length + 1, depois.mensagens[1042].length);
  assert.deepEqual(cenaInicial(), antes);
  assert.ok(antes.conversas.every(c => c.contato.email.endsWith('.test') && !c.contato.telefone));
});

test('a página de demo e suas dependências locais dispensam a API', async () => {
  const arquivos = ['../src/pages/Demo.tsx', '../src/pages/demoDados.ts', '../src/components/Interface.tsx'];
  for (const arquivo of arquivos) {
    const codigo = await readFile(new URL(arquivo, import.meta.url), 'utf8');
    assert.doesNotMatch(codigo, /services\/api|hooks\/usePoll|fetch\(|axios|XMLHttpRequest/);
  }
});
