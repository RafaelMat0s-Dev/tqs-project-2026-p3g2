# Entrega contínua na VM (D4): staging e produção

Há dois ambientes na mesma VM. A VM só é acessível na rede da UA ou pela VPN da UA ([guia da VPN](vpn-ua.md)).

| Ambiente | Ramo | Endereço | Para quê |
| :- | :- | :- | :- |
| **Staging** | `dev` | http://deti-tqs-14.ua.pt:8081 | Recebe cada push no `dev`. Os testes de performance k6 correm aqui e são uma quality gate: se falharem, o `dev` não pode entrar na `main` |
| **Produção** | `main` | **http://deti-tqs-14.ua.pt** (Swagger em `/swagger-ui.html`, Grafana em `/grafana/`) | Recebe só o que passou no staging, com as mesmas imagens, sem as voltar a construir. Uma sonda k6 contínua e as métricas do backend mostram no Grafana como o sistema está a funcionar em tempo real |

## 1. Como funciona

```text
feature/SCRUM-n ──PR (squash, CI verde, 2 aprovações)──▶ dev
                                                         │ push
                                                         ▼
CI (ci.yml) no dev: backend, frontend, simulator, dependencias, compose, quality-gate, xray
   │  só continua se tudo estiver verde
   ▼
Staging (staging.yml)
   publish        (images.yml) constrói as 3 imagens, analisa-as com o Trivy (falha com HIGH ou
                  CRITICAL com correção) e só depois publica-as no GHCR com o SHA do dev (e staging);
                  se a imagem desse SHA já existe (CI corrido outra vez), não volta a construir
   deploy-staging no runner da VM: /opt/marazul/staging, projeto Compose marazul-staging,
                  porta 8081, base de dados limpa a cada deploy, teste de fumo; regista os
                  digests das imagens testadas (artefacto staging-images)
   k6-staging     smoke + SLO2 (pesquisa) + SLO1 (reservas) contra o staging, com os limiares
                  dos SLO; um limiar falhado deixa o job vermelho → quality gate falhada.
                  Sem K6_GUEST_CODES falha. A SLO1 reserva bicicletas reais do hub e cancela
                  cada reserva criada logo a seguir (BR8 só deixa uma ativa por hóspede);
                  exige pelo menos 30 reservas criadas (201) e o p95 de POST /api/bookings < 500 ms;
                  o p95 só das reservas criadas (booking_created_duration) é medido e aparece no
                  resumo e no Grafana, mas não bloqueia
   │
   ▼
PR de release dev → main
   staging-gate   check obrigatório: o PR vem do dev e o k6-staging do SHA do dev passou
                  (scripts/staging-verdict.sh encontra a execução pelo título «staging <sha>»,
                  porque uma execução por workflow_run tem o SHA da main, e ignora as saltadas)
   │  merge
   ▼
CD (cd.yml) na main
   release        encontra o SHA do dev que entrou e confirma outra vez o k6-staging dele
                  (no commit que introduz o staging, o job build constrói as imagens pelo images.yml)
   promote        etiqueta as imagens com o SHA da main pelos digests do
                  artefacto staging-images (sem rebuild: vai para produção exatamente o que foi testado)
   deploy         no runner da VM, ambiente production, /opt/marazul:
                  1. valida os Secrets e escreve /opt/marazul/.env
                  2. scripts/deploy.sh <sha>: docker compose up com a configuração de produção
                  3. scripts/smoke.sh: página inicial, readiness, /v3/api-docs, telemetria da B-01
                  4. se falhar → volta às imagens e à configuração da versão anterior e o job fica vermelho
                  5. se correr bem → guarda o SHA em /opt/marazul/deployed-sha e apaga as imagens antigas
                  (antes do passo 1 substituir os ficheiros, scripts/snapshot-config.sh guarda a
                  configuração instalada em /opt/marazul/previous; o staging faz o mesmo em
                  /opt/marazul/staging/previous)
   │
   ▼
Produção: k6-probe (perf/probe.js) corre sem parar, 2 pedidos/s através do nginx,
          e envia as métricas para o Prometheus (remote write) → Grafana «Produção em tempo real»
```

### Métricas em tempo real na produção

O dashboard **MarAzul · Produção em tempo real** (pasta `operations`, atualiza a cada 5 s) junta duas fontes:

| Fonte | Métricas |
| :- | :- |
| Backend (`/actuator/prometheus`) | Pedidos em curso (`marazul_http_requests_inflight`), pedidos por segundo e por classe de resposta, utilizadores ativos nos últimos 5 minutos (`marazul_users_active{kind="guest"\|"staff"}`), erros 5xx (SLO4), p95 por endpoint, viagens em curso e frota por estado, memória e CPU da JVM |
| Sonda k6 (`k6-probe`, `testid="probe"`) | Disponibilidade e latência p95 vistas de fora, através do nginx, como um utilizador: página inicial, readiness e GBFS |

O dashboard **MarAzul · k6 em staging (quality gate)** (pasta `quality`) mostra cada execução do k6 do staging (variável «Execução» = `staging-<sha>`): pedidos, falhas, checks, VUs e o p95 da SLO1 e da SLO2 com o limite desenhado. O dashboard de SLO continua na pasta `operations`.

| Ficheiro | Papel |
| :- | :- |
| [`.github/workflows/staging.yml`](../.github/workflows/staging.yml) | Corre quando o CI termina verde num push para o `dev`: imagens, deploy no staging e k6 com os limiares dos SLO |
| [`.github/workflows/images.yml`](../.github/workflows/images.yml) | Workflow reutilizável: constrói as imagens, passa-as pelo Trivy e publica-as. Usado pelo staging e, uma única vez, pelo CD no commit que introduz o staging |
| [`.github/workflows/cd.yml`](../.github/workflows/cd.yml) | Corre quando o CI termina verde num push para a `main` e esse commit ainda é o topo da `main`: promove as imagens testadas no staging e instala-as; à mão, reinstala a versão que está na VM |
| [`docker-compose.prod.yml`](../docker-compose.prod.yml) | Sobrepõe-se ao `docker-compose.yml`: imagens do GHCR, só a porta 80, `restart`, logs e memória limitados, sonda `k6-probe` |
| [`docker-compose.staging.yml`](../docker-compose.staging.yml) | Sobrepõe-se aos dois anteriores: porta 8081, backend com 768 MB e 1 CPU, sem Prometheus, Grafana nem sonda |
| [`scripts/deploy.sh`](../scripts/deploy.sh) | `deploy.sh <sha|--current> [--reset]`: instala uma versão (ou volta a instalar a atual), corre o teste de fumo e faz rollback se falhar. `PROJECT`, `DEPLOY_DIR`, `OVERLAYS` e `SMOKE_URL` escolhem o ambiente (por omissão, produção) |
| [`scripts/snapshot-config.sh`](../scripts/snapshot-config.sh) | Antes de cada deploy, copia para `previous/` (na pasta da produção ou do staging) os ficheiros Compose, `infra/` e o `.env` instalados; o `deploy.sh` repõe-os num rollback |
| [`scripts/deploy.test.sh`](../scripts/deploy.test.sh) | Testa, com um `docker` falso e no CI, o deploy bem-sucedido, o falhado com rollback e a recusa de passwords MQTT iguais |
| [`scripts/staging-verdict.sh`](../scripts/staging-verdict.sh) | `staging-verdict.sh <sha-do-dev>`: diz se o staging desse SHA passou (`pass`), falhou (`fail`), ainda corre (`pending`) ou não existe (`none`), ignorando as execuções saltadas; usado pelo `staging-gate` e pelo `promote` |
| [`scripts/smoke.sh`](../scripts/smoke.sh) | Teste de fumo através do nginx; também corre no CI de cada PR |
| [`scripts/check-prod-compose.sh`](../scripts/check-prod-compose.sh) | Falha o CI se a configuração de produção ou de staging abrir outra porta, perder o `restart`, os limites, as variáveis da VM ou a sonda k6 |
| [`perf/probe.js`](../perf/probe.js) | A sonda k6 contínua da produção |

## 2. Decisões

| Decisão | Porquê |
| :- | :- |
| Runner do GitHub Actions na VM, em vez de SSH a partir do GitHub | A VM só é acessível pela VPN da UA; os servidores do GitHub não lá chegam |
| As imagens são construídas no GitHub, não na VM | A VM tem 3,7 GB de memória e 2 CPUs |
| O deploy só corre a partir da `main`, nunca em PRs | O repositório é público |
| HTTP sem TLS | A VM é interna e não há certificado gratuito possível para ela |
| Só o nginx aberto, na porta 80 | Especificação, secção 4.4; o PostgreSQL, o Mosquitto, o simulador e o Prometheus ficam fechados; o Grafana só passa pelo nginx, em `/grafana/` |
| Perfil `prod,demo` com `MARAZUL_PAYMENT_SIMULATED=true` | Dados representativos (D4) e pagamentos simulados, porque não há gateway real |
| Staging e produção na mesma VM | Pedido do professor em 15 dez (substitui a decisão de 6 dez de um só ambiente). Não há outra máquina; o staging fica numa pasta, projeto Compose e porta próprios |
| A quality gate de performance é o k6 no staging, não na produção | Uma carga de 50 VUs na produção estragava a experiência de quem está a usar a aplicação; na produção a sonda faz só 2 pedidos/s |
| A produção recebe as imagens do staging, sem rebuild | O que vai para produção é exatamente o que passou no k6 |
| A promoção usa os digests registados pelo staging, não a etiqueta | Uma etiqueta pode ser reescrita; o digest identifica a imagem testada |
| Só um 404 do GitHub faz o caminho de arranque (main sem `staging.yml`) | Qualquer outro erro da API falha o job, em vez de deixar passar sem staging |
| Base de dados do staging limpa a cada deploy | Os testes de carga ficam repetíveis e os códigos da demo valem sempre |
| A lógica do deploy no `deploy.sh` | O `cd.yml` só corre depois do merge; o script testa-se antes, localmente |

**O que muda por a VM ser HTTP:**

- O cookie de sessão do staff vai sem `Secure` (`MARAZUL_SECURITY_COOKIE_SECURE=false`, só no `docker-compose.prod.yml`). Em HTTP o browser deitava fora um cookie `Secure` e o login não funcionava. Fora da VM o valor por omissão continua `true`.
- O botão de copiar códigos na importação de estadias mostra «Não foi possível copiar. Copie manualmente.», porque o browser só dá acesso à área de transferência em HTTPS.

## 3. Secrets do ambiente `production`

Estão em Settings → Environments → `production`, que só aceita a `main`. Nunca ficam no repositório.

| Secret | Para quê |
| :- | :- |
| `DB_PASSWORD` | Password do PostgreSQL |
| `CODE_PEPPER` | HMAC dos códigos dos hóspedes (obrigatório com `prod`) |
| `JWT_SECRET` | Sessões dos hóspedes |
| `MARAZUL_SECURITY_JWT_SECRET` | Sessões do staff |
| `MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL` | Email do primeiro administrador |
| `MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD` | Password do primeiro administrador (mínimo 12 caracteres) |
| `MQTT_BACKEND_PASSWORD` | Password do utilizador MQTT `backend` (só lê telemetria; mínimo 32 caracteres) |
| `MQTT_SIMULATOR_PASSWORD` | Password do utilizador MQTT `simulator` (só publica telemetria; mínimo 32 caracteres; diferente da do backend) |
| `GRAFANA_ADMIN_PASSWORD` | Password do utilizador `admin` do Grafana (mínimo 12 caracteres). Sem ela, o compose de produção não arranca, para o Grafana nunca ficar com `admin`/`admin` na VM |

**Ambiente `staging`** (Settings → Environments → `staging`): os mesmos Secrets, incluindo `MQTT_BACKEND_PASSWORD` e `MQTT_SIMULATOR_PASSWORD`, exceto o `GRAFANA_ADMIN_PASSWORD` (o staging não tem Grafana). Usar valores diferentes dos da produção. Como o `staging.yml` corre por `workflow_run`, o GitHub vê-o a correr na `main`: a regra de ramos do ambiente tem de aceitar a `main`. O secret do repositório `K6_GUEST_CODES` (códigos da demo) é obrigatório: sem ele o `k6-staging` falha.

- Gerar as chaves com `openssl rand -hex 32`. O deploy falha antes de mexer na VM se um Secret estiver vazio, tiver uma plica ou uma quebra de linha, se uma das três chaves ou das duas passwords MQTT tiver menos de 32 caracteres, se as duas passwords MQTT forem iguais, ou se a password do admin ou a do Grafana tiver menos de 12. Mostra só o nome do Secret.
- **O `DB_PASSWORD`, a password do admin e a do Grafana só contam no primeiro arranque.** A base de dados guarda a password com que foi criada, a conta de admin só é criada se ainda não existir, e o Grafana guarda a sua no volume `grafana-data`. Para os mudar depois, muda-se o Secret e carrega-se em «Repor dados da demo».
- Uma variável de ambiente nova no backend tem de entrar no `docker-compose.yml`, no `.env` que o `cd.yml` escreve e, se for segredo, nos Secrets do ambiente.

## 4. Instalar o runner na VM

A VM precisa de Docker com o Docker Compose ≥ 2.24.4 (o `docker-compose.prod.yml` usa `!reset` e `!override`); confirmar com `docker compose version`.

Feito uma vez, por alguém com acesso à VM, com um token de registo gerado por um admin do repositório (Settings → Actions → Runners → New self-hosted runner, Linux x64; o token expira em 1 hora).

```bash
sudo useradd -m -s /bin/bash -G docker github-runner
sudo install -d -o github-runner -g github-runner -m 750 /opt/marazul
sudo -iu github-runner
mkdir actions-runner && cd actions-runner
# descarregar e extrair o runner com os comandos da página do GitHub
./config.sh --url https://github.com/RafaelMat0s-Dev/tqs-project-2026-p3g2 --token <TOKEN> --labels marazul-vm --name deti-tqs-14 --unattended
exit
cd /home/github-runner/actions-runner
sudo ./svc.sh install github-runner
sudo ./svc.sh start
```

O runner deve aparecer «Idle» em Settings → Actions → Runners. Como serviço, arranca sozinho se a VM reiniciar.

**Segurança.** Num repositório pessoal não há grupos de runners. A proteção contra um PR de um fork que tente correr código no runner da VM é a regra «Require approval for all external contributors» (Settings → Actions → General), que está ligada. Regras para a equipa:

- Nunca carregar em «Approve and run» num PR de um fork sem ler o que muda, sobretudo em `.github/workflows`.
- Só o job `deploy` do `cd.yml` (a partir da `main`) e os jobs `deploy-staging` e `k6-staging` do `staging.yml` (a partir do `dev`) usam `runs-on: [self-hosted, marazul-vm]`. Nenhum outro workflow o pode usar. Os dois workflows correm por `workflow_run`, por isso nunca a partir de um PR; o `dev` só recebe PRs revistos.

## 5. Repor os dados da demo

Actions → CD → Run workflow (na `main`) → marcar «Repor dados da demo (apaga a base de dados)».

Apaga a base de dados da VM e volta a arrancar **a versão que já está instalada** (`deploy.sh --current --reset`), com os dados de demonstração acabados de carregar. Não constrói nem instala código novo: o código só chega à VM por um merge na `main` com o CI verde. Sem a opção marcada, o «Run workflow» só reinstala a versão atual (por exemplo, para aplicar Secrets novos). É preciso:

- depois de um merge que mude os dados da demo (os carregadores não mexem em registos que já existem);
- antes de uma demonstração ou de aceitações do PO, se não houve deploy nos últimos dias (os códigos dos hóspedes da demo expiram ao fim de ~5 dias);
- depois de mudar o `DB_PASSWORD` ou a password do admin.

## 6. Ver os logs e mexer na stack à mão

Com a VPN ligada, entrar na VM por SSH e depois:

```bash
sudo -iu github-runner
cd /opt/marazul
export IMAGE_TAG=$(cat deployed-sha)
docker compose -p marazul -f docker-compose.yml -f docker-compose.prod.yml ps
docker compose -p marazul -f docker-compose.yml -f docker-compose.prod.yml logs -f --tail 200 backend
```

O `.env` não tem o `IMAGE_TAG`, por isso o `export` é necessário antes de qualquer `docker compose`.

Para testar o `deploy.sh` no próprio computador, usar uma pasta temporária como `DEPLOY_DIR` e saber que o projeto Compose se chama `marazul`, o mesmo da stack de desenvolvimento: o `--reset` apaga também a base de dados de desenvolvimento. Para voltar a instalar a versão atual à mão: `scripts/deploy.sh --current`. Para instalar outra versão, é preferível voltar a correr («Re-run») a execução do CD dessa versão no Actions, que faz o login no GHCR (os pacotes são privados) e fica registado.

## 7. Se o deploy falhar

1. Abrir o job `deploy` no Actions. O passo «Deploy» mostra os últimos 200 logs dos serviços e diz o que aconteceu:
   - «rollback para \<sha\>»: a versão anterior voltou e a aplicação continua de pé. Corrigir na `main`;
   - «sem versão anterior para rollback»: aconteceu no primeiro deploy; a stack ficou como o `up` a deixou;
   - «a versão que falhou é a que estava instalada; sem rollback»: aconteceu ao repor os dados ou ao reinstalar a versão atual. Ver os logs e, se for preciso, fazer um merge com a correção;
   - «rollback falhou»: ver os logs na VM (secção 6).
2. Se o passo «Check secrets and write .env» falhar, o erro diz o nome do Secret. A VM não foi tocada.
3. **O rollback repõe também os ficheiros Compose, o `infra/` e o `.env` da versão anterior** (a cópia está em `/opt/marazul/previous`, só legível pelo utilizador do runner, e nunca é artefacto), porque as imagens antigas não percebem a configuração nova (por exemplo, as credenciais MQTT). Os volumes e os dados não são tocados. Os `scripts/` não se repõem: são o próprio deploy. Se não houver cópia, o rollback não é tentado («rollback falhou»).
4. **O rollback não desfaz migrações da base de dados.** Uma migração nova tem de deixar a versão anterior funcionar: acrescentar colunas e tabelas sim; apagar ou mudar o nome de colunas, não de uma vez. Nunca alterar uma migração que já está na `main`. Se uma migração partir os dados, «Repor dados da demo».

## 8. Disco e memória

A VM tem 3,7 GB de memória, 2 CPUs e disco partilhado (o professor pediu uso moderado).

- **Imagens:** depois de cada deploy bem-sucedido o `deploy.sh` apaga as imagens antigas do MarAzul. As da versão anterior só são apagadas depois de a nova passar no teste de fumo, por isso o rollback automático encontra-as sempre.
- **Logs:** cada serviço guarda no máximo 3 ficheiros de 10 MB.
- **Memória:** o backend de produção tem `mem_limit: 1g` e o de staging `768m` e 1 CPU; a sonda k6 tem `128m`; o k6 do staging corre com 0,75 CPU e 512 MB, para a produção ficar com CPU livre durante o quality gate. Confirmar com `docker stats` na primeira execução do staging. Medido localmente com a stack de produção: o backend usa ~400 MB depois do arranque e com telemetria a correr; a stack inteira ~500 MB. O Prometheus e o Grafana (SCRUM-237) também correm na VM; confirmar a memória com `docker stats` depois do primeiro deploy. Serviços novos na VM têm de caber no que sobra. Não se arranca mais nada na VM.

## 9. O que fica de fora, e porquê

- **Sem `pg_dump` diário.** Os dados da VM são de demonstração e o «Repor dados da demo» recria-os.
- **Os códigos dos hóspedes da demo estão no repositório** (`MARTA-2026`, …): qualquer pessoa na rede da UA entra como hóspede. É aceitável numa demonstração.
- **O `/actuator/prometheus` fica público**, para o Prometheus (SCRUM-237).
- **O k6 corre no runner da VM**, porque os servidores do GitHub não chegam à VM. Durante os ~6 minutos do `k6-staging` a produção partilha CPU com o teste; é o preço de não haver outra máquina.

## 10. O que muda para a equipa

1. **Os PRs das histórias vão para o `dev`, não para a `main`.** A `main` só recebe PRs de release `dev → main` (merge commit), e só se o `k6-staging` do topo do `dev` estiver verde. Se o k6 falhar, corrige-se no `dev`. **Cada merge na `main` vai para produção.** Se o CI ficar vermelho, não há deploy. Se o deploy falhar, a VM volta às imagens e à configuração da versão anterior (ficheiros do compose, `infra/`, `perf/` e `.env`, guardados pelo `snapshot-config.sh`) e o CD fica vermelho. O staging faz o mesmo na sua pasta. Quem faz o merge confirma o CD no Actions e não o cancela. Voltar a correr um CI antigo não reinstala esse commit: só o topo da `main` é implantado.
2. **Migrações:** compatíveis com a versão anterior (secção 7).
3. **Configuração nova:** nos três sítios da secção 3. Uma pasta nova de `infra/` montada por um serviço tem de ser copiada pelo `cd.yml`; o `check-prod-compose.sh` falha o CI se faltar.
4. **O teste de fumo usa `/api/telemetry/vehicles/B-01` sem login.** Se essa rota deixar de ser pública, o `scripts/smoke.sh` tem de mudar na mesma altura; senão o CI e todos os deploys falham.
5. **Só o nginx está aberto.** Rotas novas do backend fora de `/api`, `/actuator`, `/v3/api-docs`, `/swagger-ui` e `/gbfs` têm de entrar no `frontend/nginx.conf`. Publicar uma porta nova faz o CI falhar.
6. **A VM é HTTP.** O que o browser só permite em HTTPS não funciona lá (área de transferência, geolocalização, service workers, cookies `Secure`). Para testar antes do merge, abrir a stack local pelo IP da rede (`http://192.168.…`), não pelo `localhost`.
7. **Dados da demo:** «Repor dados da demo» nos casos da secção 5.
8. **Memória:** o que se acrescentar tem de caber na VM (secção 8).
9. **Segurança do runner:** as regras da secção 4.

| Quem | O quê |
| :- | :- |
| Toda a equipa | Fora da UA, ligar a VPN ([guia](vpn-ua.md)). Entrar como staff com o admin da demo (password com o Rafael) ou como hóspede com os códigos da demo |
| DevOps Master | Rever alterações ao CD; o Grafana tem de caber na memória da VM |
| QA Engineer | Linha D4 do Manual de Qualidade com o link de um deploy verde; k6 contra a VM com a VPN ou no runner da VM |
| Admin do repositório | Secrets do ambiente `production`, regra dos forks e token do runner quando for preciso reinstalá-lo |
| Product Owner | Aceitar as histórias na aplicação da VM |
