# Operador

Esta página é para o papel «Operador» (COORDINATOR), por exemplo o Rui. Cobre o painel, o ciclo de vida das bicicletas, os hubs e pontos de interesse, os troços e a consulta do contrato.

[Voltar ao índice do manual](README.md)

## Entrar e ver o painel

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador | Botão «Área reservada» (`/entrar`) e depois `/painel` | Conta de staff ativa com o papel «Operador» |

Origem: US-E1-01 · SCRUM-21 (contas de staff com papéis).

### Passos

1. Escolha «Área reservada» no topo. Preencha «Email profissional» e «Palavra-passe» e escolha «Entrar» (mensagens de erro na [página da administradora](administradora.md#entrar-na-área-reservada)).
2. No «Painel», o título é «Olá, » seguido do seu primeiro nome, com o texto «A frota de agora e o que precisa de si primeiro.»
3. Em «Frota agora», veja quantas bicicletas há em cada estado: «Disponíveis», «Reservadas», «Em uso», «Em manutenção» e «Inativas».
4. Em «Disponíveis abaixo de N % de bateria», veja as bicicletas disponíveis com bateria abaixo do mínimo do contrato (N vem do contrato, regra BR1). Se não houver, aparece «Nenhuma bicicleta disponível está abaixo do mínimo do contrato.»
5. Em «O que pode fazer», use o atalho «Gestão da frota» para registar e gerir bicicletas (ver [Ciclo de vida das bicicletas](#ciclo-de-vida-das-bicicletas)) ou o atalho «Contrato». O atalho «Bilhetes de manutenção» tem a etiqueta «Em breve» (chega com a US-E10-01).
6. O painel completo da frota, com filtros, está descrito em [Painel da frota](painel-frota.md).

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar a frota… | A frota está a carregar. | Aguarde. |
| Não foi possível carregar a frota. | Falha ao ler a frota. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | A página é de outro papel (por exemplo, «Contas de staff»). | Escolha «Voltar ao painel». |

## Ciclo de vida das bicicletas

Na página «Gestão da frota» o operador regista bicicletas novas e muda o estado de cada uma: ativar, desativar ou abater. O técnico usa a mesma página; a administradora e a gestora do cliente não têm acesso.

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador (e Técnico) | «Painel» → «O que pode fazer» → «Gestão da frota» (`/painel/frota/gestao`) | Sessão de staff como «Operador» ou «Técnico» |

Origem: US-E4-01 · SCRUM-20 (registo e ciclo de vida do veículo) e SCRUM-337 (interface web).

### Registar uma bicicleta

1. Em «Registar bicicleta», preencha «Código» no formato `B-NN` ou `B-NNN` (por exemplo `B-12` ou `B-123`), escolha o «Tipo» («Elétrica» ou «De carga») e o «Hub».
2. Escolha «Registar bicicleta». Aparece «B-12 registada. Está Inativa; ative-a para a pôr em serviço.» e a bicicleta entra na lista, ordenada por código.
3. Uma bicicleta nova nasce «Inativa»: só os hóspedes a encontram na pesquisa depois de a ativar.

### Ativar, desativar e abater

1. Na lista «Bicicletas da frota», cada linha mostra o código, o tipo, o hub e o estado, e tem sempre os botões «Ativar», «Desativar» e «Abater» (para leitores de ecrã: «Ativar B-12», «Desativar B-12» e «Abater B-12»).
2. Depois de cada ação, a linha passa ao novo estado e aparece «B-12 ativada.», «B-12 desativada.» ou «B-12 abatida.».
3. Para abater, escolha «Abater». Aparece «Abater B-12? Esta ação não pode ser desfeita.» com «Confirmar abate» e «Cancelar»; o foco fica em «Cancelar», que não altera nada. Enquanto um pedido corre, os botões de todas as linhas ficam desativados.
4. Os botões ficam sempre disponíveis: é o sistema que decide se a mudança é permitida (ver a tabela de estados abaixo). Se não for, a bicicleta não muda e aparece a mensagem da regra.

### Estados e o que o operador pode fazer

| Operação (API) | De | Para |
| :- | :- | :- |
| Registar (`POST /api/vehicles`) | (nova) | Inativa |
| Ativar (`activate`) | Inativa ou Manutenção | Disponível |
| Desativar (`deactivate`) | Disponível | Inativa |
| Abater (`retire`) | Inativa ou Manutenção | Abatida |

Os outros estados mudam sozinhos, por outras funcionalidades: reservar (Disponível para Reservada), libertar a reserva, iniciar e terminar a viagem (Reservada, Em uso, Disponível) e enviar para manutenção ou concluí-la. «Abatida» é definitiva. Na interface, «Manutenção» aparece como «Em manutenção».

### Pela API (alternativa)

Os mesmos pedidos que a página usa podem ser feitos no [Swagger](http://localhost:5173/swagger-ui/index.html).

1. No Swagger, inicie sessão com `POST /api/auth/login` e use o cabeçalho CSRF devolvido por `GET /api/auth/csrf` nos pedidos que alteram dados.
2. Para registar: `POST /api/vehicles` com `code` (formato `B-NN` ou `B-NNN`, por exemplo `B-17`), `type` (até 32 caracteres) e `baseHubCode` (por exemplo `sao-bras`). A bicicleta nasce «Inativa» (resposta 201).
3. Para pôr em serviço: `PATCH /api/vehicles/{id}/activate`. A bicicleta passa a «Disponível» e entra na pesquisa dos hóspedes se tiver a bateria mínima do contrato.
4. Para tirar de serviço temporariamente: `PATCH /api/vehicles/{id}/deactivate`.
5. Para dar baixa definitiva: `PATCH /api/vehicles/{id}/retire`.
6. Para consultar: `GET /api/vehicles`, com os filtros opcionais `status` e `hub`.

### Mensagens na página

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Transição inválida: Abatida → Disponível | A mudança não é permitida a partir do estado atual (a mensagem diz o estado de origem e o de destino). A bicicleta não muda. | Confira a tabela de estados acima. Uma «Abatida» não volta atrás. |
| Já existe um veículo com o código B-12. | O código já está registado. | Use outro código. |
| Use o formato B-12 ou B-123. | O código não cumpre `B-NN` ou `B-NNN`. | Corrija o código. |
| Esta bicicleta já não existe. | Outra pessoa a removeu ou o `id` já não existe; a lista é pedida de novo. | Confira a lista atualizada. |
| Não foi possível concluir a operação. | Falha de rede ou do servidor. | Tente outra vez. |
| Não foi possível carregar a frota. | Falha ao ler a lista. | Escolha «Tentar de novo». |
| Sem acesso: O seu perfil não tem acesso a esta página. | O papel não é «Operador» nem «Técnico» (a administradora e a gestora do cliente veem esta página ao abrir `/painel/frota/gestao`). | Escolha «Voltar ao painel». |
| Sem acesso: O seu perfil não tem acesso à gestão da frota. | A API recusou o pedido com 403 durante o uso da página. | Escolha «Voltar ao painel» e entre com a conta certa. |

### Mensagens da API

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| 422, regra `VEHICLE_LIFECYCLE`: Transição inválida: Abatida → Disponível | A operação não é permitida a partir do estado atual. A mensagem diz o estado de origem e o de destino. | Confira a tabela acima. Uma bicicleta «Reservada» não se desativa; uma «Abatida» não volta atrás. |
| 409, regra `VEHICLE_CODE`: Já existe um veículo com o código … | O código já está registado. | Use outro código. |
| 400 | O código não cumpre `B-NN` ou `B-NNN`, ou falta um campo. | Corrija o pedido. |
| 404, Veículo não encontrado | O `id` não existe. | Confirme o `id` em `GET /api/vehicles`. |
| 403 | O papel não é «Operador» nem «Técnico». | Entre com a conta certa. |

## Hubs e pontos de interesse

Ainda sem ecrã: os hubs e os pontos de interesse registam-se pela API, no [Swagger](http://localhost:5173/swagger-ui/index.html). Só os papéis «Operador» e «Técnico» podem registar; os outros papéis recebem 403.

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador (e Técnico) | `POST /api/hubs`, `POST /api/points-of-interest` e `GET /api/locations` | Sessão de staff como «Operador» ou «Técnico» e o cabeçalho CSRF do pedido |

Origem: US-E3-01 · SCRUM-22.

Um **hub** tem docas e aceita devoluções, por exemplo o «Hotel Alvina Mar». Um **ponto de interesse** é um destino de passeio sem docas, por exemplo o «Miradouro da Costa Norte». As bicicletas não podem ser devolvidas num ponto de interesse.

### Passos

1. No Swagger, inicie sessão com `POST /api/auth/login` e use o cabeçalho CSRF devolvido por `GET /api/auth/csrf`.
2. Para registar um hub: `POST /api/hubs` com:
   - `code`: só letras minúsculas, algarismos e hífenes, até 64 caracteres (por exemplo `hotel-alvina-mar`);
   - `name`: até 120 caracteres (por exemplo «Hotel Alvina Mar»);
   - `latitude` (entre -90 e 90) e `longitude` (entre -180 e 180);
   - `docks`: número de docas, entre 4 e 40 (regra BR12).

   A resposta é 201, com o local criado.
3. Para registar um ponto de interesse: `POST /api/points-of-interest` com `code`, `name`, `latitude` e `longitude`, sem `docks`. A resposta é 201.
4. Para ver a rede: `GET /api/locations`. Cada local mostra `code`, `name`, `kind` (`HUB` ou `POINT_OF_INTEREST`), `latitude`, `longitude` e `acceptsReturns`. Os hubs mostram também `docks` e `freeDocks` (docas livres, ou seja, docas menos bicicletas estacionadas). Os pontos de interesse têm `acceptsReturns` a `false` e não mostram docas.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| 422, regra `BR12`: Um hub tem de ter entre 4 e 40 docas. | O número de docas está fora do intervalo. | Indique um valor de 4 a 40. |
| 422, regra `LOCATION`: O código do local só pode ter letras minúsculas, algarismos e hífenes, até 64 caracteres. | O código tem maiúsculas, espaços, acentos ou é demasiado longo. | Use, por exemplo, `praia-da-ribeira`. |
| 422, regra `LOCATION`: O nome do local é obrigatório e tem no máximo 120 caracteres. | O nome está vazio ou é demasiado longo. | Corrija o nome. |
| 422, regra `LOCATION`: As coordenadas têm de ter latitude entre -90 e 90 e longitude entre -180 e 180. | As coordenadas estão fora do intervalo. | Confirme a latitude e a longitude. |
| 409, regra `LOCATION_EXISTS`: Já existe um local com o código … | O código já está registado, num hub ou num ponto de interesse. | Use outro código. |
| 400 | Falta um campo obrigatório (por exemplo `docks` num hub, ou as coordenadas). | Complete o pedido. |
| 403 | O papel não é «Operador» nem «Técnico». | Entre com a conta certa. |

## Troços (distância e desnível)

Ainda sem ecrã: os troços entre locais consultam-se e registam-se pela API.

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador (e Administradora, para registar) | `GET /api/segments`, `GET /api/segments/{fromCode}/{toCode}`, `POST /api/segments` | Sessão de staff; para registar, o papel «Operador» ou «Administradora» |

Origem: US-E3-02 · SCRUM-26.

1. Para registar um troço, `POST /api/segments` com `fromCode`, `toCode`, `distanceMeters`, `climbMeters` e `descentMeters` (inteiros, em metros).
2. Para consultar todos: `GET /api/segments`. Para um troço: `GET /api/segments/{fromCode}/{toCode}`.
3. Um troço inexistente devolve 404 «Troço não encontrado». Um papel sem permissão para registar recebe 403.

## Consultar o contrato

Operador, atalho «Contrato» do painel (`/painel/contrato`). É só de leitura; os passos e as mensagens estão na [página da administradora](administradora.md#consultar-o-contrato). A publicação de novas versões é só da administradora.

Origem: US-E2-01 · SCRUM-25.
