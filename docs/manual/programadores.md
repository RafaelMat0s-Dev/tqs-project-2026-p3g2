# Para programadores

Esta página é para quem arranca, testa ou estende o MarAzul. Os utilizadores finais não precisam dela.

[Voltar ao índice do manual](README.md)

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Programadores e QA | Terminal, na raiz do repositório | Docker; para os testes locais, Java 21 e Node.js |

Origem: SCRUM-107 (simulador) e SCRUM-338 (manual).

## Arrancar a aplicação com dados de demonstração

1. Na raiz do repositório, corra `docker compose up --build`.
2. Abra http://localhost:5173. O backend arranca com o perfil `demo`, que carrega os hóspedes e a frota de demonstração (`B-01` a `B-60`).
3. Entre como hóspede com um dos códigos públicos de demonstração:

| Código | Hóspede |
| :- | :- |
| `MARTA-2026` | Adulta; vê e autoriza o Duarte, e vê a Inês |
| `DUARTE-2026` | 16 anos; precisa de autorização |
| `INES-2026` | 12 anos |
| `PEDRO-2026` | Adulto de outra estadia |

4. As estadias de demonstração são recalculadas em cada arranque (check-in ontem, check-out daqui a 5 dias), por isso os códigos funcionam sempre.
5. Para arrancar sem dados de demonstração, use `SPRING_PROFILES_ACTIVE= docker compose up --build`. Aí as estadias entram pela página `/admin/estadias` (ver [Administradora](administradora.md#importar-estadias)).
6. As contas do staff não vêm com a demonstração. Para criar a primeira administradora, defina `MARAZUL_SECURITY_BOOTSTRAP_ADMIN_EMAIL` e `MARAZUL_SECURITY_BOOTSTRAP_ADMIN_PASSWORD` no ambiente ao arrancar, como explica o [README do repositório](../../README.md). Não escreva essas credenciais em ficheiros versionados.

## Perfis dev, test e prod

| Perfil | Como se ativa | Configuração |
| :- | :- | :- |
| dev | Perfil por omissão (`./mvnw spring-boot:run`, `docker compose up`); o `demo` junta os dados de demonstração | `application.yml`; MQTT sem credenciais fora do Compose; no Compose, as palavras-passe de desenvolvimento do `.env.example` |
| test | Os testes (`mvnw verify`) | `src/test/resources/application.properties`; PostgreSQL e Mosquitto em Testcontainers (broker sem autenticação) |
| prod | `SPRING_PROFILES_ACTIVE=prod,demo` na VM, escrito pelo `cd.yml` | Secção `prod` do `application.yml`: `MQTT_USER` e `MQTT_PASSWORD` são obrigatórios, tal como o `CODE_PEPPER`. O `docker-compose.prod.yml` exige `MQTT_BACKEND_PASSWORD` e `MQTT_SIMULATOR_PASSWORD`, vindas dos Secrets (ver [deploy](../deploy.md)) |

## Documentação da API (Swagger)

| O quê | Endereço |
| :- | :- |
| Interface Swagger | http://localhost:5173/swagger-ui/index.html (também http://localhost:5173/swagger-ui.html) |
| Definição OpenAPI | http://localhost:5173/v3/api-docs |
| Estado do serviço | http://localhost:5173/actuator/health |

1. Os pedidos do staff precisam de sessão (`POST /api/auth/login`) e, nos pedidos que alteram dados, do cabeçalho CSRF devolvido por `GET /api/auth/csrf`.
2. Os pedidos do hóspede levam o token devolvido por `POST /api/auth/guest` no cabeçalho `Authorization: Bearer <token>`.
3. Uma regra de negócio violada devolve 422 (ou 409) com o campo `rule` (`BR1` a `BR16`, ou um código como `VEHICLE_LIFECYCLE`).

### Como ler e usar o Swagger

| Onde | O que lá encontra |
| :- | :- |
| Topo da página | Quem chama, como se autentica, o formato dos erros e as convenções (dinheiro em cêntimos, instantes em UTC) |
| Grupos (uma etiqueta por área) | A que histórias e regras de negócio a área responde e quem lá pode entrar |
| Cada operação | O que faz, que papéis a podem chamar, as regras `BRn` que a recusam e todas as respostas possíveis com o seu `rule` |
| Esquemas, no fim | O significado e a unidade de cada campo (cêntimos, minutos, pontos percentuais) |

1. Para chamar uma operação da equipa, entre antes em http://localhost:5173/entrar no mesmo navegador: o cookie de sessão vai sozinho.
2. Para chamar uma operação do hóspede, faça `POST /api/auth/guest` no próprio Swagger, copie o `token` e cole-o em **Authorize** (esquema `guestBearer`).
3. Antes de um POST, PUT, PATCH ou DELETE, chame `GET /api/auth/csrf`, copie o `token` e cole-o em **Authorize** (esquema `csrfToken`); sem ele a resposta é 403.
4. Quem acrescenta um endpoint documenta-o no mesmo PR: `@Tag` na classe, `@Operation` com resumo e descrição, uma `@ApiResponse` por código possível e `@Schema(description = ...)` nos campos dos pedidos e das respostas. O teste `ApplicationIT` falha se uma operação ficar sem resumo, descrição, etiqueta ou descrição de cada resposta.

## Feed GBFS público

O MarAzul publica o estado da rede no formato aberto [GBFS v3.0](https://gbfs.org), para que aplicações de turismo mostrem os hubs e a disponibilidade. Não precisa de sessão e não tem dados de hóspedes nem preços.

| Feed | Endereço | O que traz |
| :- | :- | :- |
| Descoberta | http://localhost:5173/gbfs/v3/gbfs.json | Os endereços dos outros três feeds |
| Sistema | `/gbfs/v3/system_information.json` | Nome, idioma, horário, contacto e fuso horário |
| Hubs | `/gbfs/v3/station_information.json` | Código, nome, coordenadas e lotação de cada hub |
| Estado dos hubs | `/gbfs/v3/station_status.json` | Bicicletas disponíveis e docas livres |

1. Comece sempre pelo `gbfs.json` e siga os endereços que ele anuncia.
2. `num_vehicles_available` conta as bicicletas que um hóspede consegue reservar: Disponíveis e com bateria igual ou superior ao mínimo do contrato (BR1).
3. `num_docks_available` são as docas do hub menos as bicicletas estacionadas, incluindo as que estão em manutenção.
4. Os pontos de interesse não aparecem, porque não aceitam devoluções.
5. `ttl` é 0: os valores são calculados em cada pedido.

| Variável | Por omissão | Para que serve |
| :- | :- | :- |
| `GBFS_CONTACT_EMAIL` | `marazul-feed@example.org` | Contacto de quem publica o feed (obrigatório no GBFS) |

Em cada build, os quatro feeds são validados contra o esquema oficial; um feed inválido faz falhar o build.

## Simulador de telemetria

O simulador publica leituras da frota no Mosquitto por MQTT. O detalhe completo está em [simulator/README.md](../../simulator/README.md).

| Variável | Por omissão | Para que serve |
| :- | :- | :- |
| `MQTT_URL` | `mqtt://localhost:1883` (no Compose, `mqtt://mosquitto:1883`) | URL do broker MQTT |
| `MQTT_USER`, `MQTT_PASSWORD` | vazios (no Compose, `simulator` com `MQTT_SIMULATOR_PASSWORD` e `backend` com `MQTT_BACKEND_PASSWORD`, do `.env`) | Credenciais MQTT; o Mosquitto recusa anónimos e a ACL (`infra/mosquitto/acl.conf`) só deixa o simulador publicar e o backend ler a telemetria |
| `PUBLISH_RATE` | `10` | Leituras por segundo (número maior que 0) |
| `FLEET_SIZE` | `60` | Número de bicicletas (`B-01`, `B-02`, ...) |
| `PORT` | `8090` | Porta HTTP do simulador (no Compose, publicada em `SIMULATOR_PORT`, por omissão `8090`) |

1. O simulador arranca com o resto da aplicação em `docker compose up`. Confirme em http://localhost:8090/health.
2. As leituras vão para o tópico `marazul/vehicles/{code}/telemetry`, com `vehicleId`, `originAt`, `batteryPercentage`, `locked`, `hubId` e `shock`.
3. Para forçar um cenário, envie `POST http://localhost:8090/scenarios` com `vehicleId` e os campos a sobrepor. Exemplo, uma bicicleta com pouca bateria:

```bash
curl -X POST http://localhost:8090/scenarios \
  -H 'content-type: application/json' \
  -d '{"vehicleId":"B-17","batteryPercentage":15,"locked":false,"hubId":null}'
```

| Resposta | O que significa |
| :- | :- |
| 202 | Leitura publicada |
| 400 | Corpo mal formado, `vehicleId` em falta ou desconhecido, ou bateria fora de 0 a 100 |
| 502 | Falha ao publicar no broker |

Uma bicicleta com a bateria abaixo do mínimo do contrato deixa de aparecer na pesquisa do hóspede (regra BR1) depois de a leitura ser processada.

## Comandos de teste e qualidade

```bash
docker compose up --build                       # whole application on http://localhost:5173
cd backend && ../mvnw -B verify                 # unit, integration, Cucumber, ArchUnit, JaCoCo gates
cd frontend && npm ci && npm run lint && npm run typecheck && npm run test:coverage && npm run build
cd simulator && npm ci && npm test
./scripts/quality.sh                            # local SonarQube analysis with the quality gate
```

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Um valor inválido termina o simulador com mensagem de erro | `PUBLISH_RATE`, `FLEET_SIZE` ou `PORT` não é válido | Corrija a variável e arranque de novo |
| O simulador está de pé mas `mqttConnected` é falso em `/health` | O broker não está acessível | Confirme `MQTT_URL` e o serviço `mosquitto` |
| Os códigos de hóspede importados deixam de funcionar após um reinício | Sem `CODE_PEPPER` fixo, o backend gera um novo a cada arranque | Defina `CODE_PEPPER` (ver o README do repositório) |
