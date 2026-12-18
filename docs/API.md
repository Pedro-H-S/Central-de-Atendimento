# API REST

A base em desenvolvimento é `http://127.0.0.1:8080/api`. O frontend usa `/api` através do proxy Vite. As respostas paginadas têm formato `{"itens":[],"mais":false}`. Páginas administrativas começam em `pagina=0`. Mensagens usam cursores numéricos de ID e retornam até 30 itens em ordem crescente. Sem cursor, a API retorna os mais recentes. Importe a [coleção Postman](Central-Atendimento.postman_collection.json) para experimentar as requisições de exemplo.

## Portfólio e widget

```html
<iframe
  src="http://localhost:5174/widget"
  title="Chat de atendimento"
  width="380"
  height="610"
  loading="lazy"
  referrerpolicy="no-referrer">
</iframe>
```

Use o nome de host e a porta da instância da central. `VITE_WIDGET_ANCESTORS` aceita origens completas separadas por espaços, como `http://localhost:5173 https://portfolio.example.test`. `CENTRAL_API_TARGET` altera o destino do proxy Vite. `VITE_API_BASE_URL` altera a base usada pelo navegador. Em produção, use HTTPS e prefira servir o frontend e encaminhar `/api` na mesma origem. Se a API estiver em outra origem ou o proxy terminar o HTTPS e encaminhar por HTTP, configure `APP_CORS_ORIGIN` com a origem pública exata **da central que serve o widget**.

No servidor de produção, configure apenas em `/widget` e `/widget/` o cabeçalho HTTP `Content-Security-Policy: frame-ancestors https://portfolio.example.test`, com a allowlist real, e dispense `X-Frame-Options` nessas duas rotas. Para `/admin`, `/demo` e demais páginas, envie `Content-Security-Policy: frame-ancestors 'none'` e `X-Frame-Options: DENY`. Confira os cabeçalhos depois de qualquer fallback de SPA. Mantenha um link para a demo separado do iframe.

| Método e caminho | Contrato público |
| --- | --- |
| `POST /publico/sessoes` | `{"nome":"Visitante fictício","email":"visitante@example.test"}`. Retorna 201 e `token`, `expiraEm`, `upload`. E-mail é opcional e serve para contato, sem vinculação de identidade. |
| `GET /publico/estado` | Retorna `conversaId`, `estado` e disponibilidade de upload. |
| `GET /publico/mensagens?apos=123` | Novas mensagens depois do ID. Use `antes=123` para carregar histórico mais antigo. |
| `POST /publico/mensagens` | `{"texto":"Olá!","clientId":"identificador-unico"}`. `clientId` aceita até 64 caracteres ASCII alfanuméricos, sublinhados e hífens. Reutilize-o ao repetir um pedido de envio. |
| `GET /publico/atualizacoes?ids=123,124` | Consulta estados e anexos atualizados para até 60 IDs da conversa atual. |
| `POST /publico/leitura` | `{"ate":124,"visivel":true}` confirma leitura de respostas até o ID. Com `false`, confirma apenas entrega. Retorna 204. |
| `GET /publico/anexos/123` | Download autorizado de anexo da conversa atual. |

Depois de criar a sessão, envie `Authorization: Bearer <token-opaco>`. A sessão expira em 24 horas, usa `sessionStorage` quando disponível e permanece em memória quando o navegador bloqueia o armazenamento. Em caso de 401, o visitante inicia outra sessão por ação explícita. Após encerramento, enviar uma nova mensagem muda a sessão para uma nova conversa, preservando a conversa anterior para o painel. A reabertura retorna 409 se o contato já tem conversa ativa. Limites por IP e sessão retornam 429. A implementação considera uma instância e usa o IP da conexão, inclusive atrás de proxy. A distribuição de limites em produção depende da topologia escolhida.

Para `multipart/form-data`, use a parte `mensagem` com `Content-Type: application/json` e uma parte `arquivo` com o conteúdo. PNG/JPEG/PDF, até 5 MB. A opção `APP_PUBLIC_UPLOAD` controla uploads no widget.

## Painel privado

`POST /auth/login` recebe `{"email":"admin@central.example","senha":"<senha-local>"}` e retorna `token` e `usuario`. O restante usa `Authorization: Bearer <jwt>`. `GET /auth/me` reflete permissões ativas. Usuários desativados recebem 401. Operações administrativas sem permissão retornam 403. Consultas a registros fora da fila ou atribuição podem retornar 404.

| Recurso | Operações |
| --- | --- |
| `/conversas` | GET com `busca` por nome/e-mail/telefone, `estado` e `pagina` |
| `/conversas/{id}` | GET detalhe |
| `/conversas/{id}/{assumir,encerrar,reabrir}` | POST sem corpo |
| `/conversas/{id}/{mensagens,atualizacoes,leitura}` | Mesmo formato de mensagens e confirmações do widget. O painel confirma mensagens de entrada. |
| `/conversas/{id}/transferencias` | GET histórico paginado e POST com `{"usuarioId":3,"motivo":"Solicitação do contato"}` ou `{"departamentoId":2}` |
| `/anexos/{id}` | GET download protegido |
| `/contatos` | GET paginado com `busca`, POST e PUT `/{id}` com `nome,email,telefone` e DELETE `/{id}` para desativar. Atendente pode editar contatos de conversas autorizadas. |
| `/usuarios` | GET paginado, POST e PUT `/{id}` com `nome,email,senha,perfil,ativo,departamentoId`. Senha obrigatória na criação e opcional na edição. |
| `/departamentos` | GET paginado, POST e PUT `/{id}` com `nome,ativo` |
| `/destinos` | GET opções ativas paginadas. `departamentos=true` lista departamentos, padrão lista usuários. |
| `/respostas-rapidas` | GET paginado com `todas=true` para admin, POST e PUT `/{id}` com `atalho,conteudo,ativo` |

A administração cadastra usuários e departamentos por `POST` e edita ou desativa por `PUT`. Um departamento desativado sai das opções e da fila dos atendentes. O administrador pode transferir as conversas. Os status de mensagem são `PENDENTE`, `ENVIADA`, `ENTREGUE`, `VISUALIZADA` e `FALHA`. Em caso de erro de negócio, a API usa `{"mensagem":"…"}`. Para a Meta, consulte [WHATSAPP.md](WHATSAPP.md).
