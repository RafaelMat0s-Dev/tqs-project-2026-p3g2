# Manual de utilização do MarAzul

O MarAzul é a plataforma de bicicletas elétricas partilhadas que a MarAzul Mobility presta ao Grupo Costa Alvina. Este manual diz a cada pessoa o que pode fazer na aplicação, com passos e mensagens reais do ecrã.

Origem: SCRUM-338, com a secção do hóspede a vir da SCRUM-71 (história SCRUM-23). Atualizado na SCRUM-258.

## Para quem é

| Se é… | Comece por |
| :- | :- |
| Hóspede de um hotel do grupo | [Hóspede](hospede.md), [Reservas](reservas.md), [Viagem](viagem.md) e [Encargos](encargos.md) |
| Administradora (Sofia) | [Administradora](administradora.md) |
| Operador (Rui) | [Operador](operador.md) e [Painel da frota](painel-frota.md) |
| Técnica (Nídia) | [Técnica](tecnica.md) e [Painel da frota](painel-frota.md) |
| Gestora do cliente (Helena) | [Gestora do cliente](gestora.md) |
| Programador ou QA | [Para programadores](programadores.md) |
| Qualquer pessoa, para conhecer a página pública | [Página inicial](pagina-inicial.md) |
| Qualquer pessoa, para perceber porque uma ação foi recusada | [Regras de negócio BR1 a BR16](regras.md) |

## Como entrar na aplicação

1. Instale o Docker e, na raiz do repositório, corra `docker compose up --build`.
2. Abra http://localhost:5173. A página inicial é pública.
3. Hóspede: escolha «Entrar» no topo e escreva o código pessoal do check-in. No ambiente de demonstração: `MARTA-2026`, `DUARTE-2026`, `INES-2026` e `PEDRO-2026`.
4. Equipa: escolha «Área reservada» no topo e entre com o email profissional e a palavra-passe da conta. As contas são criadas pela administradora.
5. Para ver a API documentada, abra http://localhost:5173/swagger-ui/index.html.

## Papel e páginas

| Papel (API) | Nome na aplicação | Páginas e funções |
| :- | :- | :- |
| Hóspede (sem papel de staff) | Hóspede | `/` (home do hóspede, com cartão «A minha estadia»), `/login`, `/hubs/<hub>/bicicletas` (pesquisa, filtros e ordenação), `/hubs/<hub>/bicicletas/<bicicleta>/reservar` e `…/reservar-mais-tarde`, `/reservas`, `/reservas/<id>`, `/reservas/<id>/desbloquear`, `/viagens/<id>` (aviso de carga, devolução e encargo), `/historico` (viagens e encargos) |
| `ADMINISTRATOR` | Administradora | `/entrar`, `/painel`, `/painel/contas`, `/painel/contrato`, `/painel/regras`, `/painel/metricas`, `/painel/indicadores`, `/admin/estadias`; publicar uma nova versão do contrato em `/painel/contrato` |
| `COORDINATOR` | Operador | `/entrar`, `/painel`, `/painel/frota`, `/painel/frota/gestao`, `/painel/viagens` (fecho forçado), `/painel/bilhetes` (abrir e atribuir bilhetes; API `PUT /api/tickets/{id}/assignee` e `GET /api/tickets/technicians`, `GET /api/tickets` só do operador), `/painel/contrato`, `/painel/metricas`, `/painel/indicadores`; hubs, pontos de interesse e troços pela API |
| `TECHNICIAN` | Técnico | `/entrar`, `/painel`, `/painel/frota`, `/painel/frota/gestao`, `/painel/meus-bilhetes` (API `GET /api/tickets/mine`); hubs e pontos de interesse pela API; sem acesso ao contrato |
| `CLIENT_MANAGER` | Gestora do cliente | `/entrar`, `/painel`, `/painel/contrato`, `/painel/regras`, `/painel/indicadores`, `/painel/metricas`; sem acesso à frota |

## O que ainda não tem ecrã

Estas funções existem na API e ainda não têm página. Estão descritas nas secções de cada papel, com o pedido e o papel exigido.

| Função | Papel exigido | Onde está descrita |
| :- | :- | :- |
| Registar hubs e pontos de interesse e consultar a rede (`/api/hubs`, `/api/points-of-interest`, `/api/locations`) | Operador ou Técnico (registar); staff e hóspede com sessão (consultar) | [Operador](operador.md#hubs-e-pontos-de-interesse), [Hóspede](hospede.md#hóspede--encontrar-uma-bicicleta) |
| Registar e consultar troços (`/api/segments`) | Operador ou Administradora (registar) | [Operador](operador.md#troços-distância-e-desnível) |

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
| US-E4-02 Painel da frota | SCRUM-41 | [Painel da frota](painel-frota.md) |
| US-E5-01 Simulador e adaptador MQTT | SCRUM-29 | [Para programadores](programadores.md#simulador-de-telemetria) |
| US-E5-02 Alerta de choque | SCRUM-45 | [Painel da frota](painel-frota.md#alertas-de-choque) |
| US-E6-01 Pesquisa por hub e tipo | SCRUM-23 (subtarefa SCRUM-71) | [Hóspede](hospede.md#hóspede--encontrar-uma-bicicleta) |
| US-E6-02 Reserva imediata | SCRUM-28 | [Reservas](reservas.md#reservar-agora) |
| US-E6-03 Reserva para um período e cancelamento | SCRUM-32 | [Reservas](reservas.md#reservar-para-mais-tarde) |
| US-E7-01 Elegibilidade para destinos com hub | SCRUM-34 | [Hóspede](hospede.md#pesquisar-com-destino) |
| US-E7-02 Pontos de interesse com ida e volta, e hora-limite | SCRUM-38 | [Hóspede](hospede.md#destino-sem-hub-ida-e-volta) |
| US-E7-03 Aviso de carga em viagem | SCRUM-47 | [Viagem](viagem.md#o-aviso-de-carga) |
| US-E8-01 Desbloqueio | SCRUM-30 | [Hóspede](hospede.md#desbloquear-uma-reserva) |
| US-E8-02 Devolução e hub alternativo | SCRUM-31 | [Viagem](viagem.md#devolver-a-bicicleta-e-terminar-a-viagem) |
| US-E8-03 Fecho forçado de uma viagem | SCRUM-46 | [Operador](operador.md#fecho-forçado-de-uma-viagem) |
| US-E9-01 Cobrança da viagem | SCRUM-35 | [Encargos](encargos.md) |
| US-E9-02 Histórico do hóspede | SCRUM-43 | [Hóspede](hospede.md#hóspede--histórico-e-encargos), [Encargos](encargos.md) |
| US-E10-01 Abrir bilhete de manutenção | SCRUM-33 | [Operador](operador.md#abrir-um-bilhete-de-manutenção) |
| US-E10-02 Atribuir bilhete a um técnico | SCRUM-36 | [Operador](operador.md#atribuir-um-bilhete-a-um-técnico), [Técnica](tecnica.md#os-meus-bilhetes) |
| US-E10-03 Fechar bilhete no terreno | SCRUM-40 | [Técnica](tecnica.md#fechar-um-bilhete) |
| US-E11-01 Indicadores de negócio | SCRUM-42 e SCRUM-184 | [Gestora](gestora.md#indicadores-do-serviço) |
| US-E11-02 Métricas técnicas | SCRUM-37 | [Gestora](gestora.md#métricas-técnicas) |
| US-E12-01 Feed GBFS público | SCRUM-44 | [Para programadores](programadores.md#feed-gbfs-público) |

## Glossário

| Termo | Significado |
| :- | :- |
| Hub | Local onde as bicicletas ficam guardadas, por exemplo «Hotel Alvina Mar», «Praia da Ribeira» ou «São Brás» |
| Ponto de interesse | Destino de passeio sem docas, por exemplo o «Miradouro da Costa Norte»: a bicicleta não pode ficar lá e tem de voltar a um hub |
| Caução | Valor de garantia definido no contrato, pré-autorizado na reserva; no fim da viagem o encargo é capturado da caução e o resto é libertado (regra BR9, ver [Encargos](encargos.md)) |
| Hora-limite de regresso | Hora do contrato até à qual a bicicleta tem de voltar de um ponto de interesse; vale a da versão do contrato em que a reserva foi feita (regra BR5) |
| Janela de levantamento | Tempo, a contar do início da reserva, em que o hóspede pode desbloquear a bicicleta; o valor está no contrato (regra BR6) |

As regras de negócio BR1 a BR16, com as mensagens e o que fazer, estão em [Regras de negócio](regras.md).
