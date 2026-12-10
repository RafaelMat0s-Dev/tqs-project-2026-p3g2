# Gestora do cliente

Esta página é para o papel «Gestora do cliente» (CLIENT_MANAGER), por exemplo a Helena, que acompanha o serviço em nome do Grupo Costa Alvina.

[Voltar ao índice do manual](README.md)

## Entrar e consultar o contrato

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Gestora do cliente | Botão «Área reservada» (`/entrar`), `/painel` e `/painel/contrato` | Conta de staff ativa com o papel «Gestora do cliente» |

Origem: US-E2-01 · SCRUM-25 (contrato base) e US-E1-01 · SCRUM-21 (contas de staff com papéis).

### Passos

1. Escolha «Área reservada» no topo. Preencha «Email profissional» e «Palavra-passe» e escolha «Entrar» (mensagens de erro na [página da administradora](administradora.md#entrar-na-área-reservada)).
2. No «Painel», o texto é «O contrato acordado e os indicadores do serviço.»
3. Em «O que pode fazer», escolha «Contrato» («Verificar os valores acordados.»).
4. Em «Contrato em vigor», leia a versão e a data de entrada em vigor e verifique os grupos «Tarifário», «Sobretaxa», «Prazos de reparação» e «Regras de uso».
5. O atalho «Regras de uso» abre as [regras de uso e histórico](#regras-de-uso-e-histórico). O atalho «Indicadores» abre os [indicadores do serviço](#indicadores-do-serviço). O atalho «Métricas técnicas» abre as [métricas técnicas](#métricas-técnicas).

### O que a gestora pode e não pode fazer

| Ação | Disponível? | Como |
| :- | :- | :- |
| Consultar o contrato em vigor | Sim | Painel, «Contrato»; pela API, `GET /api/contract` |
| Editar regras de uso e lotação dos hubs | Sim | Painel, «Regras de uso» (`/painel/regras`); pela API, `PATCH /api/contract/usage-rules` e `PATCH /api/hubs/{code}/capacity` |
| Consultar o histórico de versões do contrato | Sim | Painel, «Regras de uso» (`/painel/regras`); pela API, `GET /api/contract/versions` e `GET /api/contract/versions/{n}` |
| Publicar uma nova versão do contrato (tarifário e prazos) | Não | Só a administradora ([como](administradora.md#publicar-uma-nova-versão-do-contrato)) |
| Ver o painel da frota ou gerir bicicletas | Não | A API de bicicletas devolve 403; o painel não mostra a frota a este papel |
| Consultar as métricas técnicas | Sim | Painel, «Métricas técnicas»; pela API, `GET /api/metrics/technical` |
| Consultar os indicadores do serviço | Sim | Painel, «Indicadores» (`/painel/indicadores`); pela API, `GET /api/metrics/business` (ver [Indicadores do serviço](#indicadores-do-serviço)) |

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar o contrato… | O contrato está a carregar. | Aguarde. |
| Não foi possível carregar o contrato. | Falha ao ler o contrato. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Tentou abrir uma página de outro papel, como «Contas de staff». | Escolha «Voltar ao painel». |

## Métricas técnicas

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Gestora do cliente; também a administradora e o operador | Atalho «Métricas técnicas» do «Painel» (`/painel/metricas`) | Conta de staff ativa com um destes papéis |

Origem: US-E11-02 · SCRUM-37 (métricas técnicas: latência, 5xx e atraso da telemetria).

### Passos

1. No «Painel», escolha «Métricas técnicas» («Latência, erros 5xx e atraso da telemetria.»).
2. Leia os três cartões, que resumem as últimas 24 horas:
   - «Latência (p95)»: 95 % dos pedidos à API (`/api/`) responderam neste tempo ou menos, em milissegundos.
   - «Respostas 5xx»: a percentagem de pedidos à API (`/api/`) que terminaram com um erro do servidor. Limite: 1 % (SLO3).
   - «Atraso da telemetria (p95)»: conta as leituras das bicicletas, não os pedidos à API. É o tempo, em segundos, entre uma leitura sair da bicicleta e chegar ao sistema. Limite: 5 s (SLO4).
3. Um cartão acima do limite fica destacado a vermelho e mostra «Acima de 1 %» ou «Acima de 5 s».
4. Para ver valores novos, recarregue a página. Os números são recalculados a cada minuto.

Notas:
- Logo depois de o sistema arrancar, os cartões mostram «Sem dados nas últimas 24 h» durante cerca de um minuto.
- As 24 horas ficam só em memória: se o servidor reiniciar, a contagem recomeça.
- O p95 é arredondado para cima pelos intervalos da medição, por isso pode aparecer um pouco acima do real, mas nunca abaixo do real até 30 s, que é o último intervalo da medição; acima disso mostra 30 s.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar as métricas… | As métricas estão a carregar. | Aguarde. |
| Sem dados nas últimas 24 h | Ainda não houve pedidos ou leituras na janela, por exemplo logo depois de o sistema arrancar. | Aguarde um minuto e recarregue a página. |
| Acima de 1 % / Acima de 5 s | O valor ultrapassa o limite do SLO. | Avise a equipa técnica. |
| Não foi possível carregar as métricas. | Falha ao ler as métricas. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Um técnico tentou abrir `/painel/metricas`. | Escolha «Voltar ao painel». |

## Indicadores do serviço

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Gestora do cliente; também a administradora e o operador | Atalho «Indicadores» do «Painel» (`/painel/indicadores`); pela API, `GET /api/metrics/business` | Sessão de staff ativa com um destes papéis |

Origem: US-E11-01 · SCRUM-42 e SCRUM-184 (utilizações por dia e bilhetes resolvidos no prazo).

### Passos

1. Entre na «Área reservada» como gestora do cliente (ver [Entrar e consultar o contrato](#entrar-e-consultar-o-contrato)) e escolha «Indicadores» no «Painel» («Utilizações por dia e bilhetes resolvidos no prazo por período.»).
2. Ao abrir, a página mostra os indicadores do mês atual (de dia 1 até hoje).
3. Para mudar de período, escolha «Início» e «Fim» (ambos incluídos) e carregue em «Consultar», ou use um dos atalhos «Este mês», «Mês anterior» ou «Últimos 30 dias».
4. Leia os dois cartões, que só mostram totais agregados:
   - «Utilizações por dia»: média diária do período até uma casa decimal, seguida do total de utilizações e do número de dias (por exemplo, `1 271 utilizações em 31 dias` dá `41`).
   - «Bilhetes resolvidos no prazo»: percentagem de bilhetes fechados dentro do prazo (por exemplo, `18 de 19 bilhetes fechados no prazo` dá `94,7 %`), ou «Sem bilhetes fechados no período» quando ainda não há bilhetes fechados nesse intervalo.
5. Pela API, pode pedir diretamente `GET /api/metrics/business?from=2026-01-01&to=2026-01-31` (`AAAA-MM-DD`).

Notas:
- Os dias contam-se no calendário de Lisboa: o dia começa e acaba à meia-noite de Lisboa.
- A página e a resposta nunca trazem hóspedes, viagens individuais nem trajetos, só totais.
- O fecho de bilhetes chega com a SCRUM-40. Enquanto não houver bilhetes fechados no período, o cartão mostra «Sem bilhetes fechados no período» (na API, `ticketsClosed` e `ticketsOnTime` vêm a 0 e `ticketsOnTimePercent` vem `null`).
- O operador e a administradora veem os mesmos números. O técnico e o hóspede não têm acesso.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar os indicadores… | Os indicadores estão a carregar. | Aguarde. |
| Sem bilhetes fechados no período | Ainda não foram fechados bilhetes de manutenção no intervalo escolhido. | Escolha outro período ou aguarde pelo fecho de bilhetes. |
| Indique a data de início e a data de fim. | Falta preencher «Início» ou «Fim». | Preencha ambas as datas e volte a tentar. |
| Escolha datas entre 2000-01-01 e 2100-12-31. | Uma das datas está fora do intervalo permitido. | Corrija as datas para o intervalo 2000-01-01 a 2100-12-31. |
| A data de fim não pode ser anterior à data de início. | O fim do período é anterior ao início (ou regra `PERIOD` pela API). | Corrija as datas, com «Início» antes ou igual a «Fim». |
| Não foi possível carregar os indicadores. | Falha ao ler os indicadores. | Recarregue a página ou tente novamente. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Um técnico tentou abrir `/painel/indicadores`. | Escolha «Voltar ao painel». |
| API: estados 400, 401, 403 ou 422 (regra `PERIOD`) | Pedido direto a `GET /api/metrics/business` com datas em falta/formato inválido (400), sem sessão (401), papel sem acesso (403) ou intervalo inválido (422). | Corrija os parâmetros `from` e `to` (`AAAA-MM-DD`) ou autentique-se com um papel autorizado. |

## Regras de uso e histórico

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Gestora do cliente; também a administradora | Atalho «Regras de uso» do «Painel» (`/painel/regras`) | Sessão de staff ativa com um destes papéis |

Origem: US-E2-02 · SCRUM-39 (regras de uso editáveis, lotação dos hubs e histórico de versões).

### Passos

1. No «Painel», escolha «Regras de uso» («Editar duração máxima, idades, lotação dos hubs e consultar o histórico.»).
2. Em «Regras de uso», ajuste «Duração máxima da reserva (min)» (entre `30` e `480`, regra BR11), «Idade mínima para reservar (anos)» e «Idade adulta (anos)» (regra BR14), «Hora-limite de regresso (HH:mm)» e «Velocidade de ida e volta (km/h)» (entre `1` e `100`, regra BR5), e carregue em «Guardar regras». A nova versão aplica-se apenas às reservas criadas depois.
3. Em «Lotação dos hubs», veja quantas bicicletas estão estacionadas e quantas docas livres tem cada hub, ajuste «Lotação (docas)» (entre `4` e `40`, regra BR12) e carregue em «Guardar». Não é possível reduzir a lotação abaixo do número de bicicletas estacionadas nesse hub.
4. Em «Histórico de versões», consulte cada versão publicada com a data e hora de publicação, o autor e os campos alterados face à versão anterior.
5. Pela API, estão disponíveis `PATCH /api/contract/usage-rules`, `PATCH /api/hubs/{code}/capacity` e `GET /api/contract/versions`.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Versão N publicada. Só se aplica às reservas criadas depois. | As novas regras ficaram gravadas numa nova versão do contrato. | As reservas já confirmadas mantêm as regras com que foram criadas. |
| A duração máxima da reserva tem de estar entre 30 e 480 minutos (regra BR11). | O valor está fora do intervalo permitido. | Indique um valor inteiro entre `30` e `480`. |
| A idade adulta não pode ser inferior à idade mínima para reservar (regra BR14). | A idade adulta é inferior à idade mínima. | Ajuste uma das idades. |
| Indique a hora-limite de regresso no formato HH:MM (regra BR5). | A hora-limite de regresso está num formato inválido. | Indique a hora no formato `HH:MM`, por exemplo `18:00`. |
| A velocidade de ida e volta tem de estar entre 1 e 100 km/h (regra BR5). | A velocidade de ida e volta está fora do intervalo permitido. | Indique um valor inteiro entre `1` e `100`. |
| Um hub tem de ter entre 4 e 40 docas (regra BR12). | A lotação do hub está fora do intervalo permitido. | Indique entre `4` e `40` docas. |
| A lotação não pode ser inferior às N bicicletas estacionadas neste hub. (regra BR12) | Existem `N` bicicletas estacionadas no hub. | Escolha uma lotação igual ou superior a `N`. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Um operador ou técnico tentou abrir `/painel/regras`. | Escolha «Voltar ao painel». |
