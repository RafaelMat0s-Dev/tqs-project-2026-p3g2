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
2. No «Painel», o texto é «O contrato acordado e, em breve, os indicadores do serviço.»
3. Em «O que pode fazer», escolha «Contrato» («Verificar os valores acordados.»).
4. Em «Contrato em vigor», leia a versão e a data de entrada em vigor e verifique os grupos «Tarifário», «Sobretaxa», «Prazos de reparação» e «Regras de uso».
5. O atalho «Indicadores» tem a etiqueta «Em breve» (chega com a US-E11-01). O atalho «Métricas técnicas» abre as [métricas técnicas](#métricas-técnicas).

### O que a gestora pode e não pode fazer

| Ação | Disponível? | Como |
| :- | :- | :- |
| Consultar o contrato em vigor | Sim | Painel, «Contrato»; pela API, `GET /api/contract` |
| Consultar versões anteriores do contrato | Só pela API | `GET /api/contract/versions/{n}`; o painel só mostra a versão em vigor |
| Publicar uma nova versão do contrato | Não | Só a administradora ([como](administradora.md#publicar-uma-nova-versão-do-contrato)) |
| Ver o painel da frota ou gerir bicicletas | Não | A API de bicicletas devolve 403; o painel não mostra a frota a este papel |
| Consultar as métricas técnicas | Sim | Painel, «Métricas técnicas»; pela API, `GET /api/metrics/technical` |
| Consultar os indicadores do serviço | Só pela API | `GET /api/metrics/business`; a página ainda não existe (ver [Indicadores do serviço](#indicadores-do-serviço)) |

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
| Gestora do cliente; também a administradora e o operador | Só pela API: `GET /api/metrics/business` (a página ainda não existe) | Sessão de staff ativa com um destes papéis |

Origem: US-E11-01 · SCRUM-42 (utilizações por dia e bilhetes resolvidos no prazo).

### Passos

1. Entre na «Área reservada» como gestora do cliente (ver [Entrar e consultar o contrato](#entrar-e-consultar-o-contrato)).
2. Peça os indicadores de um período, com o primeiro e o último dia, ambos incluídos: `GET /api/metrics/business?from=2026-01-01&to=2026-01-31`. As datas têm o formato `AAAA-MM-DD`.
3. Leia a resposta, que só tem valores agregados:
   - `from`, `to` e `days`: o período pedido e o número de dias que tem (31 para janeiro).
   - `uses`: quantas viagens foram iniciadas no período.
   - `usesPerDay`: as utilizações por dia, com uma casa decimal. É `uses` a dividir por `days`. Por exemplo, 1271 utilizações em 31 dias dão `41.0`.
   - `ticketsClosed` e `ticketsOnTime`: quantos bilhetes de manutenção foram fechados no período e quantos deles dentro do prazo.
   - `ticketsOnTimePercent`: a percentagem de bilhetes resolvidos no prazo, com uma casa decimal. É `ticketsOnTime` a dividir por `ticketsClosed`. Por exemplo, 18 de 19 dão `94.7`. Se não houve bilhetes fechados, vem `null` (sem dados) e não 0 %.

Notas:
- Os dias contam-se no calendário de Lisboa: o dia começa e acaba à meia-noite de Lisboa.
- A resposta nunca traz hóspedes, viagens individuais nem trajetos, só totais.
- Os bilhetes ainda não se podem fechar (chega com a SCRUM-40). Até lá, `ticketsClosed` e `ticketsOnTime` vêm a 0 e `ticketsOnTimePercent` vem `null`.
- O operador e a administradora veem os mesmos números. O técnico e o hóspede não têm acesso.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Estado 400 | Falta `from` ou `to`, ou uma data não está no formato `AAAA-MM-DD`. | Corrija o pedido. |
| Estado 422, regra `PERIOD` | O fim do período é anterior ao início, ou uma data está fora de 2000-01-01 a 2100-12-31. | Corrija as datas, com `from` antes de `to` (ou no mesmo dia). |
| Estado 401 | Sem sessão iniciada. | Entre na «Área reservada». |
| Estado 403 | O perfil não tem acesso (técnico ou hóspede). | Use uma conta de gestora, operador ou administradora. |
