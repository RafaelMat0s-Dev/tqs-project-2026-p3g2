# Operador

Esta página é para o papel «Operador» (COORDINATOR), por exemplo o Rui. Cobre o painel, os bilhetes de manutenção, o ciclo de vida das bicicletas, os hubs e pontos de interesse, os troços e a consulta do contrato.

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
5. Em «O que pode fazer», use os atalhos «Gestão da frota» (ver [Ciclo de vida das bicicletas](#ciclo-de-vida-das-bicicletas)), «Contrato» e «Bilhetes de manutenção» (ver [Abrir um bilhete de manutenção](#abrir-um-bilhete-de-manutenção)).
6. O painel completo da frota, com filtros, está descrito em [Painel da frota](painel-frota.md). Os avisos de choque e como os confirmar estão em [Alertas de choque](painel-frota.md#alertas-de-choque).

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar a frota… | A frota está a carregar. | Aguarde. |
| Não foi possível carregar a frota. | Falha ao ler a frota. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | A página é de outro papel (por exemplo, «Contas de staff»). | Escolha «Voltar ao painel». |

## Abrir um bilhete de manutenção

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador | Atalho «Bilhetes de manutenção» do painel (`/painel/bilhetes`) | Sessão de staff com o papel «Operador» |

Origem: US-E10-01 · SCRUM-33.

Abrir um bilhete tira a bicicleta de serviço: passa a «Em manutenção» e deixa de aparecer aos hóspedes. Uma bicicleta «Em uso» só passa a «Em manutenção» quando a viagem terminar (regra BR16). As reservas confirmadas dessa bicicleta, a que está à espera de levantamento e as marcadas para mais tarde, são canceladas e as cauções libertadas (regra BR16). Por agora, o hóspede deixa de ver a reserva em «As minhas reservas», sem aviso do motivo. O prazo conta em horas de operação e depende da severidade, com as horas do contrato em vigor (regra BR15). O bilhete fecha-se do lado da técnica, e a bicicleta volta ao serviço (ver [Fechar um bilhete](tecnica.md#fechar-um-bilhete)).

### Passos

1. No painel, escolha «Bilhetes de manutenção».
2. No campo «Bicicleta», escreva parte do código (por exemplo `17`, que encontra a B-17 e a B-117) ou o nome do hub (por exemplo `sao bras`; maiúsculas e acentos não contam). A lista abre por baixo do campo e, por baixo, aparece quantas bicicletas foram encontradas. Para ver todas, clique no campo ou na seta.
3. Escolha a bicicleta na lista, com um clique, ou com as setas e Enter. Escrever não chega: é preciso escolher na lista. Se voltar a escrever no campo, a escolha anula-se. O Escape fecha a lista; um segundo Escape limpa o campo. Cada opção mostra o código, o hub, o tipo e o estado. Não aparecem as bicicletas «Abatidas», as que já estão «Em manutenção» nem as que já têm um bilhete aberto.
4. Em «Severidade», escolha «Crítica», «Normal» ou «Planeada». Cada opção mostra o prazo em horas de operação, por exemplo «Crítica — prazo de 4 h de operação». Nenhuma vem escolhida.
5. Em «Descrição da avaria», descreva o problema (até 500 caracteres; o contador mostra quantos já escreveu).
6. Escolha «Abrir bilhete». Aparece, por exemplo, «Bilhete aberto para a B-17. A bicicleta saiu de serviço. Prazo: 10/12 às 11:00.» Se a bicicleta estiver em uso nesse momento, a mensagem diz «A bicicleta entra em manutenção quando a viagem terminar.» em vez de «A bicicleta saiu de serviço.» O formulário fica limpo e a bicicleta sai da lista.
7. Em «Bilhetes abertos (N), por prazo», veja os bilhetes abertos, do prazo mais próximo para o mais distante. Cada um mostra a bicicleta, a severidade, o hub, o tipo e o estado atual da bicicleta, o prazo, a hora de abertura (hora de Lisboa) e a descrição. Se a bicicleta ainda estiver em uso, o bilhete diz «Entra em manutenção quando a viagem terminar.»; quando a viagem terminar, recarregue a página para ver o estado novo. Os que passaram o prazo têm a etiqueta «Fora do prazo».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Escolha uma bicicleta da lista. | Não escolheu a bicicleta na lista (escrever não chega). Os erros aparecem a vermelho, com um ícone, junto ao campo, e o campo fica com a borda vermelha. | Escolha a bicicleta na lista do campo «Bicicleta». |
| Escolha a severidade. | Nenhuma severidade escolhida. | Escolha uma das três. |
| Descreva a avaria. | A descrição está vazia. | Escreva o que se passa com a bicicleta. |
| Esta bicicleta já tem um bilhete aberto. | Já existe um bilhete aberto para esta bicicleta (regra BR16). | Veja o bilhete na lista «Bilhetes abertos». |
| Esta bicicleta foi abatida e não pode receber bilhetes. | A bicicleta foi abatida entretanto. | Escolha outra bicicleta. |
| Bicicleta não encontrada. | A bicicleta deixou de existir na frota. | Recarregue a página. |
| Não foi possível abrir o bilhete. Tente novamente dentro de momentos. | Falha do servidor. | Tente outra vez daqui a pouco. |
| Não há bilhetes abertos. | Nenhuma bicicleta está em manutenção com bilhete aberto. | Nada a fazer. |
| Não foi possível carregar os bilhetes. / Não foi possível carregar as bicicletas e o contrato. | Falha ao ler os dados. | Escolha «Tentar de novo». |

## Atribuir um bilhete a um técnico

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador | Lista «Bilhetes abertos» da página «Bilhetes de manutenção» (`/painel/bilhetes`) | Sessão de staff com o papel «Operador», um bilhete aberto e pelo menos um técnico ativo |

Origem: US-E10-02 · SCRUM-36.

Cada bilhete aberto pode ter um técnico. O técnico só vê os bilhetes que lhe foram atribuídos, em «Os meus bilhetes» (ver [Técnica](tecnica.md#os-meus-bilhetes)). Só fica guardado o técnico atual: ao reatribuir, o anterior é substituído. O técnico não recebe aviso.

### Passos

1. Na página «Bilhetes de manutenção», em «Bilhetes abertos (N), por prazo», procure o cartão do bilhete. Cada cartão mostra «Técnico: » seguido do nome, ou «Técnico: Sem técnico».
2. Num bilhete sem técnico, abre-se o campo «Técnico», que começa em «Escolher técnico…». Escolha um técnico na lista (os técnicos ativos, por ordem alfabética do nome).
3. Escolha «Atribuir». Aparece, por exemplo, «Bilhete da B-17 atribuído a Nídia Tavares.» O cartão passa a mostrar «Técnico: Nídia Tavares», o campo desaparece e fica o botão «Reatribuir».
4. Para mudar de técnico, escolha «Reatribuir». O campo «Técnico» abre no técnico atual, com os botões «Atribuir» e «Cancelar». Escolha outro técnico e «Atribuir»; ou «Cancelar» para ficar como estava.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Bilhete da B-17 atribuído a Nídia Tavares. | O bilhete foi atribuído (se o nome não estiver disponível, diz só «Bilhete da B-17 atribuído.»). | Nada a fazer. |
| Escolha um técnico. | Escolheu «Atribuir» sem escolher um técnico. O erro aparece a vermelho, junto ao campo, e o campo fica com a borda vermelha. | Escolha um técnico na lista e volte a escolher «Atribuir». |
| Esta conta já não é de um técnico ativo. A lista foi atualizada. | A conta escolhida foi desativada ou deixou de ser técnica (erro 422). | Escolha outro técnico da lista atualizada. |
| Este bilhete já não está aberto. A lista foi atualizada. | O bilhete foi fechado, por exemplo pela técnica (ver [Fechar um bilhete](tecnica.md#fechar-um-bilhete)), ou deixou de existir (erro 404). | Nada a fazer; veja a lista de bilhetes atualizada. |
| Não foi possível atribuir o bilhete. Tente novamente dentro de momentos. | Falha do servidor. | Tente outra vez daqui a pouco. |
| A carregar os técnicos… | A lista de técnicos está a carregar. | Aguarde. |
| Não foi possível carregar os técnicos. | Falha ao ler a lista de técnicos. | Escolha «Tentar de novo». |
| Não há técnicos ativos. Peça à administradora para criar a conta. | Não existe nenhuma conta de técnico ativa, por isso não há campo «Técnico». | Peça à administradora para criar a conta de um técnico (ver [Administradora](administradora.md)). |

## Fecho forçado de uma viagem

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Operador | Atalho «Viagens em curso» do painel (`/painel/viagens`) | Sessão de staff com o papel «Operador» e uma viagem em curso |

Origem: US-E8-03 · SCRUM-46.

O fecho forçado encerra uma viagem que o hóspede abandonou, sem mexer na base de dados. O encargo é calculado até ao instante do fecho, com o tarifário da versão do contrato da reserva (regras BR9 a BR11), e é cobrado da caução como numa devolução normal. A viagem fica sem hub de devolução: a bicicleta continua registada no último hub conhecido até ser recolhida. Se a bicicleta tiver um bilhete de manutenção aberto, passa a «Em manutenção»; se não tiver, passa a «Disponível» (regra BR16). O mesmo acontece quando o hóspede devolve a bicicleta num hub. Só o operador pode fazer o fecho forçado: um hóspede ou um técnico recebe «Acesso negado» (erro 403). O hóspede vê no ecrã da viagem «A viagem foi encerrada pelo operador ao fim de …», com o encargo.

### Passos

1. No painel, escolha «Viagens em curso».
2. Em «Viagens em curso (N)», veja as viagens sem devolução, da mais antiga para a mais recente. Cada cartão mostra a bicicleta, o hub de partida, a hora de início (hora de Lisboa) e há quanto tempo a viagem decorre, por exemplo «em curso há 10 h 00 min».
3. No cartão da viagem abandonada, escolha «Fecho forçado». Aparece a pergunta «Encerrar a viagem da B-17? …», com os botões «Confirmar fecho forçado» e «Cancelar».
4. Escolha «Confirmar fecho forçado». Aparece, por exemplo, «Viagem da B-17 encerrada. Encargo: 56,00 €.» e a viagem sai da lista. Para desistir, escolha «Cancelar».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Viagem da B-17 encerrada. Encargo: 56,00 €. | A viagem ficou encerrada e o encargo foi calculado até ao instante do fecho. | Se a bicicleta precisa de reparação, abra um bilhete (ver [Abrir um bilhete de manutenção](#abrir-um-bilhete-de-manutenção)). |
| Esta viagem já tinha terminado. A lista foi atualizada. | O hóspede devolveu a bicicleta entretanto, ou a viagem já tinha sido encerrada (erro 409). | Nada a fazer; veja a lista atualizada. |
| Não foi possível fazer o fecho forçado. Tente de novo. | Falha do servidor. A viagem continua em curso. | Tente outra vez daqui a pouco. |
| Não há viagens em curso. | Nenhuma viagem está por devolver. | Nada a fazer. |
| Não foi possível carregar as viagens em curso. | Falha ao ler a lista. | Escolha «Tentar de novo». |

### Pela API (alternativa)

| Pedido | Resposta |
| :- | :- |
| `GET /api/trips/in-progress` | 200 com as viagens em curso (`id`, `vehicleCode`, `originHubCode`, `startedAt`, `elapsedSeconds`) |
| `POST /api/trips/{id}/forced-close` | 200 com o encargo (`hubCode` é `null`); 403 para quem não é operador; 404 se a viagem não existe; 409 com `rule` `TRIP_ALREADY_RETURNED` se a viagem já terminou |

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
3. Para abater, escolha «Abater». Aparece «Abater B-12? Esta ação não pode ser desfeita.» com «Confirmar abate» e «Cancelar»; o foco fica em «Cancelar», que não altera nada, tal como a tecla Esc. Depois de confirmar ou cancelar, o foco volta ao botão «Abater» dessa bicicleta; se a bicicleta foi abatida, vai para a mensagem «B-12 abatida.». Enquanto um pedido corre, os botões de todas as linhas ficam desativados.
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

O atalho «Métricas técnicas» do painel (`/painel/metricas`) também está disponível para o operador: ver [Métricas técnicas](gestora.md#métricas-técnicas).
