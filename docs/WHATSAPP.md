# WhatsApp Cloud API

A aplicação usa o endpoint oficial da Meta. No modo padrão `disabled`, o chat web e a demo ficam disponíveis e o webhook retorna 404. Em ambiente autorizado, use uma conta Meta pessoal, app WhatsApp Business, número próprio ou de teste, número destinatário permitido e URL HTTPS da central.

| Variável | Uso |
| --- | --- |
| `WHATSAPP_MODE` | `real` para ativar |
| `WHATSAPP_API_VERSION` | Versão Graph suportada no painel da Meta, no formato `vXX.0` |
| `WHATSAPP_PHONE_NUMBER_ID` | ID do telefone, distinto do número exibido |
| `WHATSAPP_ACCESS_TOKEN` | Token da Cloud API com permissão de mensagens |
| `WHATSAPP_VERIFY_TOKEN` | Segredo local que deve coincidir com o informado na verificação do webhook |
| `WHATSAPP_APP_SECRET` | App Secret usado para validar eventos |

Configure o callback HTTPS `/api/webhooks/whatsapp` e assine o campo `messages`. `GET` valida `hub.mode=subscribe`, `hub.verify_token` e retorna `hub.challenge` em texto. `POST` recebe até 1 MiB, valida `X-Hub-Signature-256` sobre os bytes brutos e filtra os eventos pelo identificador configurado. Configure o proxy para preservar o corpo e o cabeçalho e evite que os logs de acesso registrem a query de verificação. O adaptador percorre todos os entries e changes válidos, deduplica mensagens pelo identificador externo e retorna erro se a persistência falhar.

Mensagens de serviço usam a janela de 24 horas após a última entrada conhecida. Fora da janela o painel bloqueia o envio e indica a necessidade de template aprovado. A aplicação cobre texto, imagem e PDF. Antes do uso real, confirme a autorização do destinatário na conta Meta. [Regras da Meta para mensagens de serviço](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/send-messages).

O painel persiste a intenção antes de chamar a Graph API. Uma resposta com ID de mensagem passa a `ENVIADA`. Entrega e leitura dependem dos eventos da Meta, que podem chegar antes da resposta de envio. A API preserva eventos por ID externo e correlaciona o callback opaco quando presente. Eventos mais antigos não reduzem o status de uma mensagem já entregue ou lida. Falhas rejeitadas ficam visíveis. Em timeout, resposta 5xx ou interrupção após a reserva do envio, confira no WhatsApp Business, nos eventos e nos registros de operação se a mensagem saiu antes de decidir reenviar manualmente. O sistema não repete o envio automaticamente. [Estrutura oficial dos webhooks de mensagens e status](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/messages).

O webhook persiste referências a mídia antes de responder. A tarefa periódica retoma mídias pendentes, limita o download a destinos HTTPS da Meta e ao tamanho permitido e faz até três tentativas para indisponibilidade transitória. O armazenamento de anexos usa o mesmo acesso protegido do chat web. [Verificação e assinatura de webhooks da Meta](https://developers.facebook.com/docs/graph-api/webhooks/getting-started/).

Os payloads sintéticos estão em [fixtures](fixtures) e na [coleção Postman](Central-Atendimento.postman_collection.json). Para simular o webhook, use um ambiente local dedicado, configure o mesmo identificador fictício no payload e no backend e informe o segredo fictício apenas no ambiente local do Postman. Os testes automatizados interceptam as chamadas HTTP localmente. A validação em conta Meta real é uma etapa separada.

O teste `node docs/smoke-webhook.mjs` fala exclusivamente com `127.0.0.1:18081`. Inicie uma instância dedicada com `APP_PORT=18081`, `WHATSAPP_MODE=real`, parâmetros sintéticos e os dados de bootstrap de teste. O script lê as mesmas variáveis, testa o desafio, a assinatura e a deduplicação de um texto fictício. O teste usa apenas eventos de entrada e consultas ao banco local.
