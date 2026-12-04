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
5. O atalho «Indicadores» tem a etiqueta «Em breve» (chega com a US-E11-01).

### O que a gestora pode e não pode fazer

| Ação | Disponível? | Como |
| :- | :- | :- |
| Consultar o contrato em vigor | Sim | Painel, «Contrato»; pela API, `GET /api/contract` |
| Consultar versões anteriores do contrato | Só pela API | `GET /api/contract/versions/{n}`; o painel só mostra a versão em vigor |
| Publicar uma nova versão do contrato | Não | Só a administradora ([como](administradora.md#publicar-uma-nova-versão-do-contrato)) |
| Ver o painel da frota ou gerir bicicletas | Não | A API de bicicletas devolve 403; o painel não mostra a frota a este papel |
| Indicadores do serviço | Ainda não existe | Chega com a US-E11-01 |

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar o contrato… | O contrato está a carregar. | Aguarde. |
| Não foi possível carregar o contrato. | Falha ao ler o contrato. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Tentou abrir uma página de outro papel, como «Contas de staff». | Escolha «Voltar ao painel». |
