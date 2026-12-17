# MarAzul

[![CI](https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2/actions/workflows/ci.yml) [![CD](https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2/actions/workflows/cd.yml/badge.svg)](https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2/actions/workflows/cd.yml)

Plataforma de gestão de bicicletas elétricas partilhadas, entregue como serviço pela MarAzul Mobility ao Grupo Costa Alvina (três hotéis fictícios na Ilha de Santa Clara). Os hóspedes entram com um código pessoal recebido no check-in, sem criar conta. O diferenciador é o **motor de autonomia**: só propõe bicicletas com carga para chegar ao destino e, se o destino não tiver hub, também para voltar.

Projeto da unidade curricular Teste e Qualidade de Software (45426), Universidade de Aveiro.

## Equipa

| Pessoa | Papel |
| :- | :- |
| Rafael Matos | Team Coordinator |
| Henrique Reveles | Product Owner |
| Tiago Vieira | DevOps Master |
| Geovana Lourenço | QA Engineer |
| Henrique Madeira | UI/UX Engineer |

## Arrancar

Só é preciso Docker.

```bash
docker compose up --build
```

| Serviço | Endereço |
| :- | :- |
| Aplicação web (nginx, que encaminha a API) | http://localhost:5173 |
| API e estado | http://localhost:5173/actuator/health |
| Documentação da API (Swagger UI) | http://localhost:5173/swagger-ui.html |
| Feed GBFS v3.0 público ([como usar](docs/manual/programadores.md#feed-gbfs-público)) | http://localhost:5173/gbfs/v3/gbfs.json |
| Métricas Prometheus | http://localhost:5173/actuator/prometheus |
| Painel de SLO (Grafana; utilizador `admin`, palavra-passe `admin` em local) | http://localhost:5173/grafana/ |
| Prometheus e alertas (só no próprio computador) | http://localhost:9090/alerts |
| Simulador de telemetria | http://localhost:8090/health |
| PostgreSQL / Mosquitto (MQTT) | `localhost:5432` / `localhost:1883` |

Com a análise de qualidade local (SonarQube com o quality gate do projeto):

```bash
docker compose --profile quality up --build   # aplicação + SonarQube em http://localhost:9000
./scripts/quality.sh                           # testes, cobertura e análise do backend e do frontend
```

As portas e as palavras-passe locais podem ser mudadas num ficheiro `.env` (ver [.env.example](.env.example)).

### Primeiro administrador e sessões do staff

Para criar o primeiro administrador localmente, forneça as credenciais por variáveis de ambiente ao arrancar a aplicação; não ficam guardadas no repositório:

```bash
MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL=sofia@marazul.test \
MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD='12-char-password' \
docker compose up --build
```

As contas do staff usam palavras-passe com Argon2id e sessões JWT num cookie `HttpOnly`, `Secure` e `SameSite=Strict` (`POST /api/auth/login`). Na VM, que é HTTP, o `Secure` é desligado com `MARAZUL_SECURITY_COOKIE_SECURE=false` (ver [docs/deploy.md](docs/deploy.md)). Defina `MARAZUL_SECURITY_JWT_SECRET` para as sessões sobreviverem a um reinício.

Os hóspedes entram com o código pessoal (`POST /api/auth/guest`) e recebem um JWT próprio, assinado com `JWT_SECRET`. Sem esse valor, o backend gera um segredo aleatório no arranque e as sessões de hóspede caem ao reiniciar; em produção tem de vir do ambiente (`openssl rand -base64 32`).

Os códigos pessoais guardam-se só como HMAC com o `CODE_PEPPER`. Sem esse valor, o backend gera um pepper aleatório no arranque e os códigos das estadias já importadas deixam de funcionar ao reiniciar; com o perfil `prod` o arranque falha se faltar (`openssl rand -base64 32`). A importação de estadias (`POST /api/stays`) exige uma sessão de staff com o papel `ADMINISTRATOR`.

O Grafana (`/grafana/`) arranca com o utilizador `admin` e a palavra-passe `admin` só em local. Em qualquer instalação acessível a outras pessoas, como a VM da demonstração, o `.env` tem de definir `GRAFANA_ADMIN_PASSWORD` (e, se quiser, `GRAFANA_ADMIN_USER`) com um valor próprio; sem ele, o painel fica com a palavra-passe `admin`.
### Entrar para testar

A página inicial (`/`) é pública. Para ver as bicicletas de um hub o hóspede entra primeiro em `/login`; o staff entra em `/entrar`. O `docker compose up` arranca o backend com o perfil `demo`, que carrega os hóspedes e a frota de demonstração:

1. Arranque com `docker compose up --build`.
2. Abra http://localhost:5173, escolha um hub (ou abra `/login`) e escreva um dos códigos:

| Código | Hóspede |
| :- | :- |
| `MARTA-2026` | Adulta; vê e autoriza o Duarte, e vê a Inês |
| `DUARTE-2026` | 16 anos; precisa de autorização |
| `INES-2026` | 12 anos |
| `PEDRO-2026` | Adulto de outra estadia |

As estadias de demonstração são recalculadas em cada arranque (check-in ontem, check-out daqui a 5 dias), por isso os códigos funcionam sempre. Para arrancar sem dados de demonstração, use `SPRING_PROFILES_ACTIVE= docker compose up --build` (ou essa linha vazia no `.env`): não há hóspedes nem frota, e as estadias são importadas por um administrador em `/admin/estadias`.

**Pagamentos simulados.** Ainda não há um gateway de pagamentos real: a pré-autorização da caução é feita por um simulador (`tok_chargeDeclined` simula um cartão recusado). Nos perfis `demo` e `test` (e sem perfil) o simulador está sempre ligado. Com `SPRING_PROFILES_ACTIVE=prod` ele **não arranca** e a aplicação falha ao iniciar, para nunca aprovar cauções por esquecimento. Se a instalação de produção (por exemplo a VM da demonstração) vai usar pagamentos simulados, ligue-o de forma explícita com `MARAZUL_PAYMENT_SIMULATED=true`.

### Frota de demonstração

Com o perfil `demo` (o do `docker compose up`), o backend regista e ativa as bicicletas `B-01` a `B-60` (o mesmo `FLEET_SIZE` do simulador), cada uma no hub que o simulador lhe atribui, com uma CARGO por hub. Um novo arranque não duplica veículos. O perfil liga `marazul.demo.enabled` em `application-demo.yml`; fora do Docker e nos testes está desligado por omissão.

## Estrutura

| Pasta | Conteúdo |
| :- | :- |
| `backend/` | API Spring Boot 4.2 (Java 21), monólito modular com portos e adaptadores: um pacote por épico (`identity`, `contract`, `network`, `fleet`, `telemetry`, `booking`, `autonomy`, `trip`, `payment`, `maintenance`, `metrics`, `gbfs`) mais `shared` |
| `frontend/` | Interface web React 19 + TypeScript (Vite), servida por nginx |
| `simulator/` | Simulador da telemetria da frota (contentor próprio, MQTT) |
| `perf/` | Testes de carga k6 com os limiares dos SLO |
| `infra/` | Configuração do Mosquitto, do SonarQube, do Prometheus (alertas SLO3 e SLO4) e do Grafana (painel de SLO) |
| `docs/` | Especificação do produto, manual de utilização, arquitetura, Manual de Qualidade e ligações aos documentos |

## Testes e qualidade

Para executar o Maven com a versão definida pelo projeto, a partir da raiz:

```bash
cd backend && ../mvnw -B verify
```

| Camada | Ferramenta | Comando |
| :- | :- | :- |
| Unitários (`*Test`) e arquitetura | JUnit 6, AssertJ, Mockito, ArchUnit | `cd backend && ../mvnw test` |
| Integração (`*IT`) | Testcontainers (PostgreSQL, Mosquitto), REST Assured, WireMock, Awaitility | `cd backend && ../mvnw verify` |
| Aceitação (BDD) | Cucumber, cenários em português em `backend/src/test/resources/features` | `cd backend && ../mvnw verify` |
| Cobertura | JaCoCo: ≥ 80 % no total e ≥ 90 % em cada pacote `domain` (o build falha abaixo disso) | `cd backend && ../mvnw verify` |
| Frontend | ESLint, Prettier, TypeScript, Vitest + Testing Library (≥ 80 %) | `cd frontend && npm run lint && npm run test:coverage` |
| Ponta a ponta | Playwright + axe (WCAG 2.1 AA), desktop e 360 px | `cd frontend && npm run e2e` (com a aplicação a correr) |
| Acessibilidade | Lighthouse CI, pontuação ≥ 90 em todas as páginas (SLO6) | `cd frontend && npm run build && npm run lighthouse` |
| Carga | k6 com limiares de SLO1, SLO2 e SLO4 | `k6 run -e BASE_URL=http://localhost:5173 perf/smoke.js` |
| Alertas do Prometheus | `promtool test rules` com séries sintéticas (SLO3 e SLO4) | `./scripts/test-alerts.sh` |
| Análise estática | SonarQube com o quality gate «MarAzul» | `./scripts/quality.sh` |
| Dependências | Trivy e Dependabot | job `dependencias` do CI |

Uma página nova precisa de uma entrada em `frontend/lighthouse/rotas.json` e das respostas da API em `frontend/lighthouse/dados.ts`; o teste `lighthouse/rotas.test.ts` falha se a página faltar em `rotas.json` ou se a sessão indicada não tiver acesso a ela. Uma resposta da API em falta em `dados.ts` faz falhar o passo do Lighthouse, que lista as respostas em falta (também em `.lighthouseci/sem-resposta.txt`, no artefacto `frontend-reports`). O `npm run lighthouse` precisa de Node 22.18 ou superior, porque corre os ficheiros `.ts` diretamente.

Os scripts de carga em `perf/` falham (código de saída 99) quando um limiar é ultrapassado: SLO1 `POST /api/bookings` com p95 < 500 ms, SLO2 pesquisa com p95 < 800 ms e SLO4 menos de 1 % de respostas 5xx (as 4xx não contam). A SLO1 e a SLO2 entram como hóspede e precisam de códigos de acesso em `GUEST_CODES`, por exemplo os do perfil demo: `k6 run -e BASE_URL=http://localhost:5173 -e GUEST_CODES=MARTA-2026,PEDRO-2026 perf/slo2-search.js`. No workflow `Performance`, os códigos vêm do secret `K6_GUEST_CODES`. Os mesmos scripts são a quality gate do staging (job `k6-staging`, a cada push no `dev`); na produção, a sonda `perf/probe.js` corre sem parar e alimenta o dashboard «Produção em tempo real» do Grafana ([docs/deploy.md](docs/deploy.md)).

O pipeline (`.github/workflows/ci.yml`) corre em cada push e PR: `backend`, `frontend`, `simulator`, `dependencias`, `compose` (sobe a aplicação com `docker compose up` e faz um teste de fumo) e `quality-gate` (SonarQube em contentor, bloqueia o merge se o gate falhar). Os workflows `E2E` e `Performance` correm à noite ou a pedido.

### Quality gate do SonarQube

O SonarQube é local, por decisão da equipa: não há instância pública nem badge do Sonar. O quality gate «MarAzul» corre de duas formas:

- **No CI:** o job `quality-gate` sobe um SonarQube em contentor, analisa o backend e o frontend e falha se o gate falhar. É um check obrigatório do ruleset do `main`, por isso um PR com o gate vermelho não faz merge. Para ver o resultado, abrir o PR, ir ao check `quality-gate` e ler o resumo do passo «Quality gate report» (estado do gate e condições por projeto, `marazul-backend` e `marazul-frontend`). O servidor do CI desaparece no fim do job; o que fica é esse resumo.
- **Localmente:** `docker compose --profile quality up` e `./scripts/quality.sh`; o painel fica em http://localhost:9000.

O estado do gate no `main` vê-se no badge do CI acima, porque o `quality-gate` faz parte do workflow `ci.yml`: se o gate falhar, o workflow fica vermelho. Não há um badge só do gate, porque o GitHub só gera badges por workflow e o resultado seria o mesmo.

As regras para contribuir estão em [CONTRIBUTING.md](CONTRIBUTING.md); as instruções para agentes de IA em [AGENTS.md](AGENTS.md).

## Ligações

| O quê | Onde |
| :- | :- |
| Backlog Jira | https://ua-team-aqweupa3.atlassian.net/jira/software/projects/SCRUM/boards/1 |
| Especificação do produto | [PDF](docs/MarAzul_Especificacao_Produto_TQS.pdf) · [Documento partilhado](https://docs.google.com/document/d/1pC8YgKH0SG7CYHzdabAbQR6741JDRjwCg8zh6FbEooU/edit) |
| Manual de utilização (o que cada papel já pode fazer) | [docs/manual](docs/manual/README.md) |
| Arquitetura | Secção 4 (caderno de arquitetura) da [especificação do produto](docs/MarAzul_Especificacao_Produto_TQS.pdf) |
| Manual de Qualidade | [PDF](docs/MarAzul_Manual_Qualidade_TQS.pdf) |
| Relatório final de QA | [PDF](docs/MarAzul_Relatorio_Final_QA_TQS.pdf) |
| Apresentação final | [PDF](docs/MarAzul_Apresentacao_TQS.pdf) |
| Vídeo da demonstração | [WebM, 3 min 16 s](docs/MarAzul_Demo_TQS.webm): as jornadas do hóspede, do operador, da técnica, da gestora do cliente e da administradora em produção |
| Pipeline | [GitHub Actions](https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2/actions) |
| Documentação da API | http://deti-tqs-14.ua.pt/swagger-ui.html (na VM) ou http://localhost:5173/swagger-ui.html com a aplicação a correr |
| Análise estática | SonarQube local (`docker compose --profile quality up`) e resumo em cada execução do job `quality-gate` |
| Observabilidade | Painel de SLO do Grafana: http://deti-tqs-14.ua.pt/grafana/ (na VM; password com o Rafael) ou http://localhost:5173/grafana/ com a aplicação a correr |
| Aplicação implantada | http://deti-tqs-14.ua.pt (rede da UA ou [VPN da UA](docs/vpn-ua.md)) |
| Entrega contínua | [docs/deploy.md](docs/deploy.md): staging (`dev`) e produção (`main`) na VM, a quality gate de k6, repor os dados da demo, logs e o que fazer se falhar |
