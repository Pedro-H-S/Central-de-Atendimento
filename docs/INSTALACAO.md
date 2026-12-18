# Instalação local

Use uma instância MySQL local, um banco dedicado à Central de Atendimento e dados fictícios. Os comandos a seguir consideram Windows e PowerShell. Execute cada bloco a partir do diretório indicado.

## Pré-requisitos

| Ferramenta | Versão |
| --- | --- |
| Java (JDK) | 21 |
| Maven | 3.9 ou superior |
| Node.js | 22.13 ou superior, com npm |
| MySQL Server e cliente de linha de comando | 8.0 ou 8.4 |

Confira as versões no terminal. No Windows, informe o caminho completo do executável do MySQL se ele estiver fora do `PATH`. Os exemplos usam `npm.cmd` para evitar restrições da política de execução de scripts do PowerShell.

```powershell
java -version
mvn -v
node -v
npm.cmd -v
mysql --version
```

## Banco MySQL

Abra o cliente MySQL com uma conta local autorizada a criar banco e usuários. Substitua `<senha-local>` por uma senha aleatória de uso exclusivo da aplicação. Nos comandos `SOURCE`, ajuste o caminho absoluto deste repositório com barras `/`.

```sql
CREATE DATABASE IF NOT EXISTS central_atendimento CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'central_app'@'127.0.0.1' IDENTIFIED BY '<senha-local>';
GRANT SELECT, INSERT, UPDATE, DELETE ON `central\_atendimento`.* TO 'central_app'@'127.0.0.1';
USE central_atendimento;
SOURCE C:/caminho/central-atendimento/database/schema.sql
SOURCE C:/caminho/central-atendimento/database/seed.sql
```

O `GRANT` considera `partial_revokes=OFF` e usa a barra invertida para limitar a concessão ao nome exato do banco. Se `SELECT @@GLOBAL.partial_revokes` retornar `1`, use `central_atendimento` sem a barra invertida no `GRANT`. [Manual do MySQL sobre escopo de GRANT](https://dev.mysql.com/doc/refman/8.0/en/grant.html)

O [schema](../database/schema.sql) cria as tabelas e o [seed](../database/seed.sql) insere apenas departamentos fictícios. O Hibernate valida as tabelas na inicialização com `spring.jpa.hibernate.ddl-auto=validate`. A conta da aplicação usa somente `SELECT`, `INSERT`, `UPDATE` e `DELETE` nesse banco.

## Backend e credenciais

O Spring Boot lê as variáveis do processo. O [`.env.example`](../.env.example) serve de referência e o Spring Boot requer que os valores sejam exportados no terminal ou definidos em `backend/application-local.properties`. Se usar o arquivo local, inicie o backend a partir de `backend/`.

| Variável | Uso local |
| --- | --- |
| `DB_URL` | URL JDBC. Por padrão, seleciona `central_atendimento` em `127.0.0.1:3306` e configura UTC na conexão. Altere se o MySQL usar outro endereço ou porta. |
| `DB_USER` e `DB_PASSWORD` | Usuário da aplicação, por padrão `central_app`, e senha definida no MySQL. |
| `JWT_SECRET` | Chave de pelo menos 32 bytes aleatórios, codificados em Base64. |
| `ADMIN_EMAIL` e `ADMIN_PASSWORD` | E-mail e senha inicial do administrador. Use no mínimo 12 caracteres na senha. |
| `APP_BIND_ADDRESS` e `APP_PORT` | Endereço e porta HTTP do backend. Os padrões locais são `127.0.0.1` e `8080`. |
| `APP_CORS_ORIGIN` | Origem exata autorizada para chamadas do navegador entre origens. Deixe em branco com o proxy Vite padrão. |
| `APP_UPLOAD_DIR` e `APP_PUBLIC_UPLOAD` | Diretório de anexos, por padrão `./var/anexos` relativo ao backend, e controle do upload no widget, desativado por padrão. |
| `WHATSAPP_MODE` | Use `disabled` para o ambiente local descrito neste guia. |

Na raiz do projeto, execute o bloco abaixo. As senhas são solicitadas interativamente e a chave JWT é gerada no processo, sem inserir esses valores no histórico do PowerShell.

```powershell
Set-Location backend
$env:DB_USER = 'central_app'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Senha do usuário MySQL' -AsSecureString)).Password
$env:ADMIN_EMAIL = 'admin@central.example'
$env:ADMIN_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Senha de bootstrap, mínimo 12 caracteres' -AsSecureString)).Password
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$env:WHATSAPP_MODE = 'disabled'
mvn spring-boot:run
```

O bootstrap cria a conta administrativa se o e-mail estiver ausente no banco. Use o e-mail e a senha escolhidos no primeiro login. Depois, cadastre atendentes em **Cadastros → Usuários**.

Para reutilizar a configuração entre reinicializações, o arquivo ignorado `backend/application-local.properties` aceita `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password` e `app.jwt-secret`. Reutilize a chave local para manter válidos os tokens que ainda estiverem dentro do prazo. Para o primeiro acesso, o arquivo também aceita `app.admin-email` e `app.admin-password`. Remova as duas entradas de bootstrap depois de confirmar o login. O hash da senha fica no MySQL. Mantenha as credenciais e a chave fora do Git.

## Frontend, portas e CORS

Em outro terminal PowerShell, a partir da raiz do projeto:

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

| Endereço local | Uso |
| --- | --- |
| `http://localhost:5174/admin` | Painel autenticado |
| `http://localhost:5174/widget` | Chat web público |
| `http://localhost:5174/demo` | Demonstração com dados fictícios e estado temporário por aba |
| `http://127.0.0.1:8080/api` | Base da API REST |
| `127.0.0.1:3306` | MySQL local padrão |

O frontend usa `VITE_API_BASE_URL=/api` por padrão. O Vite encaminha pedidos para `http://127.0.0.1:8080`, por isso o navegador usa a mesma origem do frontend. Se mudar a porta do backend, ajuste `CENTRAL_API_TARGET` para apontar o proxy ao novo endereço. Se o navegador chamar a API diretamente em outra origem, ajuste `VITE_API_BASE_URL` e defina `APP_CORS_ORIGIN` como a origem HTTP(S) exata que serve o frontend, por exemplo `http://localhost:5174`, sem caminho ou barra final.

Para incorporar o chat no portfólio, use a rota `/widget` em um iframe. Em desenvolvimento e preview, o Vite aplica a política de incorporação ao widget com `VITE_WIDGET_ANCESTORS`, que autoriza `http://localhost:5173` por padrão. A configuração aceita origens completas separadas por espaços. O painel e a demonstração recebem cabeçalhos que bloqueiam a incorporação nesses dois ambientes. Em publicação, configure e verifique os cabeçalhos HTTP no servidor do frontend. [Contrato e configuração do iframe](API.md#portfólio-e-widget)

## Verificação manual do chat web

1. Abra o widget e inicie uma conversa com um nome fictício. Envie uma mensagem.
2. Em outra aba, entre no painel, selecione a conversa, assuma o atendimento e responda.
3. Confira se a resposta aparece no widget. Com a página visível, a atualização normalmente ocorre em cerca de quatro segundos.
4. Recarregue a página para verificar o histórico. Teste a busca, encerre e reabra a conversa no painel.

No chat web, a API confirma `ENVIADA` após persistir a mensagem. Entrega e visualização dependem das confirmações do cliente. A interface registra visualização quando o histórico está aberto e a página está visível. O estado indica que o histórico foi exibido. A demonstração usa dados simulados e dispensa a API.

## Testes e build

Em `backend/`, execute os testes JUnit e gere o pacote Maven.

```powershell
mvn test
mvn package
```

Em `frontend/`, instale as dependências a partir do lockfile, verifique o código e gere o build.

```powershell
npm.cmd ci
npm.cmd run lint
npm.cmd run typecheck
npm.cmd test
npm.cmd run build
```

### Teste de integração web

Inicie o backend com MySQL local dedicado e com `WHATSAPP_MODE=disabled`. No terminal do teste, configure `ADMIN_EMAIL` e `ADMIN_PASSWORD` com a conta administrativa desse banco. Use os mesmos comandos de leitura interativa do bootstrap para evitar gravar a senha no histórico. Na raiz do projeto, execute:

```powershell
node docs/smoke-web.mjs
```

O [script](smoke-web.mjs) insere registros fictícios. Ele verifica 401 e 403, sessões isoladas, fila, busca, idempotência de envio, concorrência ao assumir, estados das mensagens, transferências, encerramento, reabertura, cadastros e downloads autorizados.

Para exercitar também o proxy, mantenha o Vite em execução e rode o mesmo cenário pela porta do frontend.

```powershell
$env:CENTRAL_SMOKE_URL = 'http://localhost:5174/api'
node docs/smoke-web.mjs
```

## Limitações e cuidados

- O painel aceita PDF, PNG e JPEG de até 5 MB, com limite adicional de 12 megapixels para imagens. A validação reconhece o formato, decodifica e regrava imagens e verifica partes estruturais mínimas do PDF. Os arquivos são armazenados fora da área pública e servidos como anexos para download autorizado.
- Para testar uploads no widget localmente, defina `APP_PUBLIC_UPLOAD=true` antes de iniciar o backend. A aplicação ainda carece de antivírus. Mantenha o upload público desativado até avaliar essa proteção no ambiente de publicação.
- Sessões públicas expiram em 24 horas e uma tarefa remove as sessões expiradas. O histórico é preservado ao desativar contatos, usuários ou departamentos. Mensagens e anexos permanecem armazenados. Defina uma política de retenção antes de armazenar dados reais.
- O limite de requisições do widget é mantido em memória por instância e considera o IP da conexão. Aplique HTTPS em publicação e avalie os limites conforme o proxy e a topologia do ambiente. [Documentação da API](API.md)
