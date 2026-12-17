# Operador e técnica · painel da frota

Este painel mostra a frota num só ecrã, para decidir o que carregar e o que reparar primeiro (US-E4-02, regra BR1) e avisa quando uma bicicleta comunica um choque (US-E5-02).

Origem: US-E4-02 · SCRUM-41 (painel da frota) e US-E5-02 · SCRUM-45 (alertas de choque).

## Como entrar

1. Abra a aplicação e escolha **Área reservada** na barra de topo (endereço `/entrar`).
2. Entre com o seu email e a sua palavra-passe de operador (coordenadora ou coordenador) ou de técnica ou técnico.
3. Na navegação lateral (grupo **Operação**), escolha **Frota** (endereço `/painel/frota`). Em telemóvel, abra primeiro o botão **Menu**. O **Painel** tem também o atalho e o resumo «Frota agora».

## O que mostra

| Zona | Conteúdo |
| --- | --- |
| Resumo | Número de bicicletas por estado (Disponíveis, Reservadas, Em uso, Em manutenção, Inativas, Abatidas) e quantas estão em **Abaixo de N %**. |
| Tabela **Bicicletas da frota** | Código, Tipo, Estado, Bateria, Hub e Última leitura de cada bicicleta. |
| Bateria | Barra e percentagem; a bicicleta abaixo do mínimo mostra o selo **Baixa**; sem telemetria mostra **Sem leitura**. |
| Contador | «X de Y bicicletas», conforme os filtros ativos. |

## Filtros

| Filtro | Efeito |
| --- | --- |
| **Código** | Mostra só as bicicletas cujo código contém o texto escrito (por exemplo, «B-09»). |
| **Ordenar por** | **Código**, **Bateria (mais baixa primeiro)** (as bicicletas **Sem leitura** ficam primeiro) ou **Estado**. |
| **Estado** | Mostra só as bicicletas nesse estado (**Todos** remove o filtro). |
| **Hub** | Mostra só as bicicletas desse hub (**Todos** remove o filtro). |
| **Bateria baixa (abaixo de N %)** | Mostra só as bicicletas com bateria abaixo do mínimo para reservar do contrato em vigor (BR1). Com 24 % e 25 % e mínimo de 25 %, só a de 24 % aparece. |
| **Limpar filtros** | Volta a mostrar toda a frota. |

O valor N não é fixo: acompanha o contrato em vigor, por isso muda quando o contrato muda.
Os filtros combinam-se: por exemplo, bateria baixa e um hub à escolha.
Sem resultados, aparece «Nenhuma bicicleta corresponde aos filtros.»; sem bicicletas registadas, «Ainda não há bicicletas registadas na frota.»

## Mensagens

| Mensagem | Quando aparece | O que fazer |
| --- | --- | --- |
| A carregar a frota… | Enquanto os dados chegam. | Aguardar. |
| Não foi possível carregar a frota. | Falha de rede ou do servidor. | Escolher **Tentar de novo**. |
| Sem acesso: «O seu perfil não tem acesso ao painel da frota.» | O servidor respondeu 403. | Escolher **Voltar ao painel**. |

## Alertas de choque

Quando uma bicicleta comunica um choque, aparece no **topo do painel**, acima do resumo, uma faixa vermelha por cada alerta aberto, com os mais recentes primeiro. Por cima das faixas, uma linha diz quantos alertas estão por confirmar («3 alertas de choque por confirmar»). Se for um só, diz «1 alerta de choque por confirmar»:

> **Choque · B-17 · São Brás** · há 5 s

A faixa mostra o código da bicicleta, o nome do hub e, ao lado, há quanto tempo o choque foi detetado: «há N s» abaixo de 60 segundos, «há N min» abaixo de 60 minutos e «há N h» a partir daí. O aviso chega em poucos segundos e o painel atualiza-se sozinho a cada 3 segundos; não é preciso recarregar a página. Sem alertas abertos, a faixa não aparece.

- **No máximo 3 faixas.** Para a tabela da frota continuar à vista, o painel mostra só os 3 alertas mais recentes. Se houver mais, aparece o botão **Ver todos os alertas (N)**, que mostra a lista completa; escolha **Mostrar menos** para voltar às 3 faixas. Os leitores de ecrã anunciam só o alerta mais recente. O limite de 3 é só de apresentação: os outros alertas continuam abertos e contados na linha do total.
- **Um alerta por bicicleta.** Enquanto um alerta estiver aberto, novos choques da mesma bicicleta não criam outro. Depois de confirmado, um novo choque abre um alerta novo.
- **Quem vê e quem confirma.** O operador vê a faixa e o botão **Confirmar** (para os leitores de ecrã, «Confirmar alerta da B-17»). A técnica ou o técnico vê a faixa, mas não tem o botão. A administradora e a gestora do cliente não têm acesso aos alertas.
- **Confirmar.** Escolha **Confirmar**: o botão fica desativado enquanto o pedido decorre, a faixa desaparece e fica registado o email de quem confirmou e a hora. O alerta confirmado não volta a aparecer.
- **O aviso não retira a bicicleta de serviço.** Para a retirar, o operador abre um bilhete de manutenção (ver [Abrir um bilhete de manutenção](operador.md#abrir-um-bilhete-de-manutenção)).

### Mensagens dos alertas

| Mensagem | Quando aparece | O que fazer |
| --- | --- | --- |
| Não foi possível obter os alertas. | Falha de rede ou do servidor ao pedir a lista. | Escolher **Tentar de novo**; o painel também volta a tentar sozinho. |
| Sessão expirada ou sem permissão para ver os alertas. | O servidor respondeu 401 ou 403. | Entrar de novo em **Área reservada**; se continuar, falar com a administradora. |
| Este alerta já foi confirmado. | Outra pessoa confirmou o mesmo alerta primeiro (409). | Nada: a lista atualiza-se e o alerta sai. |
| Não tem permissão para confirmar alertas. | O seu perfil não pode confirmar (403). | Pedir ao operador que confirme. |
| Não foi possível confirmar o alerta. | Falha de rede ou do servidor ao confirmar. | Escolher **Confirmar** outra vez. |

## Quem tem acesso

| Perfil | Painel da frota | Ver alertas de choque | Confirmar alertas |
| --- | --- | --- | --- |
| Coordenadora ou coordenador (operador) | Sim | Sim | Sim |
| Técnica ou técnico | Sim | Sim | Não (403) |
| Administradora | Não (403) | Não (403) | Não (403) |
| Gestora do cliente | Não (403) | Não (403) | Não (403) |

Os bilhetes de manutenção têm uma página própria, «Bilhetes de manutenção» (ver [Abrir um bilhete de manutenção](operador.md#abrir-um-bilhete-de-manutenção)), e não fazem parte deste painel.
