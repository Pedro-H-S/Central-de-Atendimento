<h1 align="center">Central de Atendimento</h1>

<p align="center">Plataforma Full Stack para gerenciamento de atendimentos e comunicação com clientes.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring_Boot-6DB33F?style=flat-square&amp;logo=springboot&amp;logoColor=white" alt="Spring Boot">
  <img src="https://img.shields.io/badge/React-20232A?style=flat-square&amp;logo=react&amp;logoColor=61DAFB" alt="React">
  <img src="https://img.shields.io/badge/TypeScript-3178C6?style=flat-square&amp;logo=typescript&amp;logoColor=white" alt="TypeScript">
  <img src="https://img.shields.io/badge/MySQL-4479A1?style=flat-square&amp;logo=mysql&amp;logoColor=white" alt="MySQL">
</p>

<p align="center">
  <a href="https://central-de-atendimento-ashen.vercel.app/demo"><img src="https://img.shields.io/badge/Abrir_demonstra%C3%A7%C3%A3o-4338CA?style=for-the-badge" alt="Abrir demonstração"></a>
  <a href="https://pedrohenrique-dev-pi.vercel.app/"><img src="https://img.shields.io/badge/Ver_portf%C3%B3lio-0F172A?style=for-the-badge" alt="Ver portfólio"></a>
</p>

## Sobre o projeto

A Central de Atendimento reúne em uma caixa de entrada as conversas iniciadas pelo widget de chat de um site. A equipe pode assumir demandas da fila, responder ao visitante e transferir atendimentos com o histórico preservado.

A demonstração em `/demo` simula a experiência do painel com dados fictícios e estado temporário no navegador, sem autenticação ou chamadas à API.

## Capturas de tela

### Painel de atendimento

![Painel com caixa de entrada, conversa selecionada e detalhes do contato](screenshots/painel-web.png)

| Widget de chat | Demonstração no celular |
| --- | --- |
| <img src="screenshots/widget-web.png" alt="Conversa entre visitante e atendente no widget" width="280"> | <img src="screenshots/demo-celular.png" alt="Demonstração do painel em tela de celular" width="280"> |

## Funcionalidades

- **Chat web bidirecional** com widget embutível, envio de texto, atualização periódica e histórico paginado persistido no MySQL.
- **Painel privado** com caixa de entrada, contagem de mensagens não lidas, busca por nome, e-mail ou telefone e filtros por situação do atendimento.
- **Gestão da fila** com atribuição a atendentes, transferência por usuário ou departamento e consulta ao histórico de transferências.
- **Ciclo de atendimento** com encerramento, reabertura e preservação do histórico.
- **Cadastros administrativos** de contatos, usuários, departamentos e respostas rápidas, com acesso por perfil. A equipe usa as respostas rápidas ao compor mensagens.
- **Anexos e confirmações** com envio de PDF, PNG e JPEG pelo painel, upload opcional no widget e indicadores de envio, entrega e visualização no chat web.
- **Interface responsiva** para navegar entre a fila, a conversa e os detalhes do contato em diferentes tamanhos de tela.

## Tecnologias

| Camada | Tecnologias |
| --- | --- |
| Frontend | React, TypeScript, Vite, Ant Design, Axios e CSS |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Hibernate e Maven |
| Banco de dados | MySQL |
| Testes e verificação de API | JUnit, Mockito, Node.js Test Runner e Postman |

## Arquitetura

```mermaid
flowchart LR
    A["React<br/>Painel e widget"] -->|API REST| B["Spring Boot<br/>Autenticação e regras de atendimento"]
    B -->|JPA / Hibernate| C[("MySQL")]
```

```text
central-atendimento/
├── backend/       # API REST, regras de atendimento e testes Java
├── frontend/      # Painel, widget, demonstração e testes do frontend
├── database/      # Scripts de schema e dados fictícios
├── docs/          # Instalação, contratos da API, Postman e scripts de integração
└── screenshots/  # Capturas da aplicação
```

## Segurança

- Senhas com BCrypt, login no painel com JWT de duas horas e criação de usuários restrita à administração.
- Autorização no backend por perfil, fila, departamento ou responsável, incluindo acesso a conversas e anexos.
- Widget com token opaco de 24 horas vinculado à conversa atual e limites de requisições por IP e sessão.
- Anexos validados por tipo, conteúdo e tamanho, armazenados fora da área pública e baixados mediante autorização. Upload no widget desativado por padrão.
- CORS limitado à origem configurada e regras de incorporação do widget e do painel em desenvolvimento e preview.

## Publicação

O frontend é publicado na **Vercel**. O backend Spring Boot e o banco MySQL são hospedados na **Northflank**.

## Execução local

Com Java 21, Maven, Node.js e MySQL instalados, prepare um banco local dedicado, execute os scripts de schema e seed e configure as credenciais do banco, a chave JWT e o primeiro administrador. No PowerShell, inicie o backend com `mvn spring-boot:run` em `backend/` e o frontend com `npm.cmd ci` seguido de `npm.cmd run dev` em `frontend/`. [Guia de instalação local](docs/INSTALACAO.md)

| Endereço local | Uso |
| --- | --- |
| `http://localhost:5174/demo` | Demonstração com dados fictícios |
| `http://localhost:5174/admin` | Painel privado com login |
| `http://localhost:5174/widget` | Chat web do visitante |
| `http://127.0.0.1:8080/api` | Base da API REST |

## Testes automatizados

| Comando | Cobertura |
| --- | --- |
| `mvn test` em `backend/` | Regras de fila, conflitos de reabertura e validação de anexos |
| `npm.cmd test` em `frontend/` | Histórico fictício e isolamento da demonstração em relação à API |
| `node docs/smoke-web.mjs` na raiz | Fluxo web com MySQL dedicado, incluindo permissões, sessões isoladas, concorrência, transferências, anexos e estados das mensagens |

Os comandos de lint, checagem de tipos e build estão no [guia de instalação](docs/INSTALACAO.md#testes-e-build).

## Documentação

- [Instalação e configuração local](docs/INSTALACAO.md)
- [API REST e contrato do widget](docs/API.md)
- [Coleção Postman](docs/Central-Atendimento.postman_collection.json)

## Melhorias futuras

- Integração com WhatsApp Cloud API.

## Autor

**Pedro Henrique da Silva** · Desenvolvedor Full Stack

[Portfólio](https://pedrohenrique-dev-pi.vercel.app/) · [LinkedIn](https://www.linkedin.com/in/pedro-henrique-d-53707a117) · [GitHub](https://github.com/Pedro-H-S) · [E-mail](mailto:pedro-henrique11211@hotmail.com)
