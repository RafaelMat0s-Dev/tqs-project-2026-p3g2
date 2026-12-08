# Operador e técnica · painel da frota

Este painel mostra a frota num só ecrã, para decidir o que carregar e o que reparar primeiro (US-E4-02, regra BR1).

## Como entrar

1. Abra a aplicação e escolha **Área reservada** na barra de topo (endereço `/entrar`).
2. Entre com o seu email e a sua palavra-passe de operador (coordenadora ou coordenador) ou de técnica ou técnico.
3. No **Painel**, escolha o atalho **Frota** (endereço `/painel/frota`).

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

## Quem tem acesso

| Perfil | Painel da frota |
| --- | --- |
| Coordenadora ou coordenador (operador) | Sim |
| Técnica ou técnico | Sim |
| Administradora | Não (403) |
| Gestora do cliente | Não (403) |

Os bilhetes de manutenção por prazo chegam com a US-E10-01 e ainda não fazem parte deste painel.
