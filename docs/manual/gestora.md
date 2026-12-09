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
| Indicadores do serviço | Ainda não existe | Chega com a US-E11-01 |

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
