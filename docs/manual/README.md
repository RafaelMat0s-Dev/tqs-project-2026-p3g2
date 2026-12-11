# Manual de utilização do MarAzul

O MarAzul é a plataforma de bicicletas elétricas partilhadas que a MarAzul Mobility presta ao Grupo Costa Alvina. Este manual diz a cada pessoa o que pode fazer na aplicação, com passos e mensagens reais do ecrã.

Origem: SCRUM-338, com a secção do hóspede a vir da SCRUM-71 (história SCRUM-23).

## Para quem é

| Se é… | Comece por |
| :- | :- |
| Hóspede de um hotel do grupo | [Hóspede](hospede.md) |
| Administradora (Sofia) | [Administradora](administradora.md) |
| Operador (Rui) | [Operador](operador.md) e [Painel da frota](painel-frota.md) |
| Técnica (Nídia) | [Técnica](tecnica.md) e [Painel da frota](painel-frota.md) |
| Gestora do cliente (Helena) | [Gestora do cliente](gestora.md) |
| Programador ou QA | [Para programadores](programadores.md) |
| Qualquer pessoa, para conhecer a página pública | [Página inicial](pagina-inicial.md) |

## Como entrar na aplicação

1. Instale o Docker e, na raiz do repositório, corra `docker compose up --build`.
2. Abra http://localhost:5173. A página inicial é pública.
3. Hóspede: escolha «Entrar» no topo e escreva o código pessoal do check-in. No ambiente de demonstração: `MARTA-2026`, `DUARTE-2026`, `INES-2026` e `PEDRO-2026`.
4. Equipa: escolha «Área reservada» no topo e entre com o email profissional e a palavra-passe da conta. As contas são criadas pela administradora.
5. Para ver a API documentada, abra http://localhost:5173/swagger-ui/index.html.

## Papel e páginas

| Papel (API) | Nome na aplicação | Páginas e funções |
| :- | :- | :- |
| Hóspede (sem papel de staff) | Hóspede | `/login`, `/hubs/<hub>/bicicletas`, `/reservas`, `/reservas/<id>/desbloquear`, `/viagens/<id>` (aviso de carga, devolução e encargo), `/historico` (viagens e encargos), cartão «A minha estadia» na página inicial |
| `ADMINISTRATOR` | Administradora | `/painel`, `/painel/contas`, `/painel/contrato`, `/painel/regras`, `/painel/metricas`, `/painel/indicadores`, `/admin/estadias`; publicar contrato pela API |
| `COORDINATOR` | Operador | `/painel`, `/painel/frota`, `/painel/frota/gestao`, `/painel/bilhetes` (abrir e atribuir bilhetes; API `PUT /api/tickets/{id}/assignee` e `GET /api/tickets/technicians`, `GET /api/tickets` só do operador), `/painel/contrato`, `/painel/metricas`, `/painel/indicadores`; hubs, pontos de interesse e troços pela API |
| `TECHNICIAN` | Técnico | `/painel`, `/painel/frota/gestao`, `/painel/meus-bilhetes` (API `GET /api/tickets/mine`); hubs e pontos de interesse pela API; sem acesso ao contrato |
| `CLIENT_MANAGER` | Gestora do cliente | `/painel`, `/painel/contrato`, `/painel/regras`, `/painel/indicadores`, `/painel/metricas`; sem acesso à frota |

## O que ainda não tem ecrã

Estas funções existem na API e ainda não têm página. Estão descritas nas secções de cada papel, com o pedido e o papel exigido.

| Função | Papel exigido | Onde está descrita |
| :- | :- | :- |
| Publicar versão do contrato (`PUT /api/contract`) | Administradora | [Administradora](administradora.md#publicar-uma-nova-versão-do-contrato) |
| Registar hubs e pontos de interesse e consultar a rede (`/api/hubs`, `/api/points-of-interest`, `/api/locations`) | Operador ou Técnico (registar); staff e hóspede com sessão (consultar) | [Operador](operador.md#hubs-e-pontos-de-interesse), [Hóspede](hospede.md#hóspede--encontrar-uma-bicicleta) |
| Registar e consultar troços (`/api/segments`) | Operador ou Administradora (registar) | [Operador](operador.md#troços-distância-e-desnível) |
| Criar reservas (`/api/bookings`) | Provisório: ainda sem autenticação definitiva (muda com a US-E6-02) | [Hóspede](hospede.md#desbloquear-uma-reserva) |

## Histórias documentadas

| História | Jira | Onde |
| :- | :- | :- |
| US-E1-01 Contas de staff | SCRUM-21 | [Administradora](administradora.md) |
| US-E1-02 Estadias | SCRUM-24 | [Administradora](administradora.md#importar-estadias), [Hóspede](hospede.md#a-minha-estadia-e-a-autorização-de-menores) |
| US-E1-03 Login do hóspede | SCRUM-27 | [Hóspede](hospede.md#entrar-com-o-código-pessoal) |
| US-E2-01 Contrato | SCRUM-25 | [Administradora](administradora.md#consultar-o-contrato), [Gestora](gestora.md) |
| US-E2-02 Regras de uso e histórico | SCRUM-39 | [Gestora](gestora.md#regras-de-uso-e-histórico), [Contrato](contrato.md) |
| US-E3-01 Hubs e pontos de interesse | SCRUM-22 | [Operador](operador.md#hubs-e-pontos-de-interesse), [Técnica](tecnica.md#o-que-a-técnica-pode-e-não-pode-fazer), [Hóspede](hospede.md#hóspede--encontrar-uma-bicicleta) |
| US-E3-02 Troços | SCRUM-26 | [Operador](operador.md#troços-distância-e-desnível) |
| US-E4-01 Ciclo de vida da bicicleta | SCRUM-20 e SCRUM-337 (interface) | [Operador](operador.md#ciclo-de-vida-das-bicicletas), [Técnica](tecnica.md) |
| US-E5-02 Alerta de choque | SCRUM-45 | [Painel da frota](painel-frota.md#alertas-de-choque) |
| US-E6-01 Pesquisa por hub e tipo | SCRUM-23 (subtarefa SCRUM-71) | [Hóspede](hospede.md#hóspede--encontrar-uma-bicicleta) |
| US-E7-02 Pontos de interesse com ida e volta, e hora-limite | SCRUM-38 | [Hóspede](hospede.md#destino-sem-hub-ida-e-volta) |
| US-E8-01 Desbloqueio | SCRUM-30 | [Hóspede](hospede.md#desbloquear-uma-reserva) |
| US-E9-02 Histórico do hóspede | SCRUM-43 | [Hóspede](hospede.md#hóspede--histórico-e-encargos), [Encargos](encargos.md) |
| US-E10-01 Abrir bilhete de manutenção | SCRUM-33 | [Operador](operador.md#abrir-um-bilhete-de-manutenção) |
| US-E10-02 Atribuir bilhete a um técnico | SCRUM-36 | [Operador](operador.md#atribuir-um-bilhete-a-um-técnico), [Técnica](tecnica.md#os-meus-bilhetes) |
| US-E10-03 Fechar bilhete no terreno | SCRUM-40 | [Técnica](tecnica.md#fechar-um-bilhete) |
| US-E11-01 Indicadores de negócio | SCRUM-42 e SCRUM-184 | [Gestora](gestora.md#indicadores-do-serviço) |
| US-E11-02 Métricas técnicas | SCRUM-37 | [Gestora](gestora.md#métricas-técnicas) |

## Glossário

| Termo | Significado |
| :- | :- |
| Hub | Local onde as bicicletas ficam guardadas, por exemplo «Hotel Alvina Mar», «Praia da Ribeira» ou «São Brás» |
| Ponto de interesse | Destino de passeio sem docas, por exemplo o «Miradouro da Costa Norte»: a bicicleta não pode ficar lá e tem de voltar a um hub |
| Caução | Valor de garantia definido no contrato (regra BR9). A pré-autorização e a libertação ainda não estão implementadas; chegam com a US-E6-02 e a US-E9-01 |
| Hora-limite de regresso | Hora do contrato até à qual a bicicleta tem de voltar de um ponto de interesse; vale a da versão do contrato em que a reserva foi feita (regra BR5) |
| Janela de levantamento | Tempo, a contar do início da reserva, em que o hóspede pode desbloquear a bicicleta; o valor está no contrato (regra BR6) |
| BR1 | Só se reserva uma bicicleta «Disponível» com a bateria igual ou superior ao mínimo do contrato |
| BR4 | Para um ponto de interesse sem hub, a carga tem de chegar para a ida, o regresso e a margem do contrato |
| BR5 | Para um ponto de interesse sem hub, o desbloqueio é recusado se o regresso previsto passar a hora-limite do contrato |
| BR13 | O código do hóspede vale do check-in até 2 horas depois do check-out |
| BR14 | Um menor só reserva com a autorização de um adulto da mesma estadia e acima da idade mínima do contrato |
| BR10 | Uma nova versão do contrato não pode entrar em vigor no passado |
