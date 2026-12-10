# Técnica

Esta página é para o papel «Técnico» (TECHNICIAN), por exemplo a Nídia.

[Voltar ao índice do manual](README.md)

## Entrar e ver o painel

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Técnica | Botão «Área reservada» (`/entrar`) e depois `/painel` | Conta de staff ativa com o papel «Técnico» |

Origem: US-E1-01 · SCRUM-21 (contas de staff com papéis).

### Passos

1. Escolha «Área reservada» no topo. Preencha «Email profissional» e «Palavra-passe» e escolha «Entrar» (mensagens de erro na [página da administradora](administradora.md#entrar-na-área-reservada)).
2. No «Painel», o texto é «A frota de agora e os bilhetes que tem pela frente.»
3. Em «Frota agora», veja as bicicletas por estado e as que estão abaixo do mínimo de bateria do contrato (regra BR1).
4. Em «O que pode fazer», use o atalho «Gestão da frota» para registar bicicletas e as ativar, desativar ou abater (passos em [Operador](operador.md#ciclo-de-vida-das-bicicletas)). O atalho «Os meus bilhetes» abre a página dos bilhetes que lhe foram atribuídos (ver [Os meus bilhetes](#os-meus-bilhetes)).
5. Para o painel completo da frota, veja [Painel da frota](painel-frota.md).

### O que a técnica pode e não pode fazer

| Ação | Disponível? | Como |
| :- | :- | :- |
| Ver a frota | Sim | Painel; ver [Painel da frota](painel-frota.md) |
| Gerir o ciclo de vida das bicicletas (registar, ativar, desativar, abater) | Sim | Atalho «Gestão da frota» no painel (`/painel/frota/gestao`); ver [Operador](operador.md#ciclo-de-vida-das-bicicletas): a mesma página serve os dois papéis |
| Registar hubs e pontos de interesse | Sim, só pela API | Ver [Operador](operador.md#hubs-e-pontos-de-interesse): os mesmos pedidos servem os dois papéis |
| Consultar o contrato | Não | A página dá «Sem acesso»; a API devolve 403 |
| Contas de staff e importação de estadias | Não | Só a administradora |
| Fechar bilhetes de manutenção | Sim | Só os que lhe foram atribuídos; ver [Fechar um bilhete](#fechar-um-bilhete) |
| Abrir bilhetes de manutenção | Não | Só o operador (ver [Operador](operador.md#abrir-um-bilhete-de-manutenção)) |
| «Os meus bilhetes» | Sim | Ver [Os meus bilhetes](#os-meus-bilhetes); só vê os bilhetes que lhe foram atribuídos |

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar a frota… | A frota está a carregar. | Aguarde. |
| Não foi possível carregar a frota. | Falha ao ler a frota. | Recarregue a página. |
| Sem acesso: O seu perfil não tem acesso a esta página. | Tentou abrir uma página de outro papel, como o contrato. | Escolha «Voltar ao painel». |

## Os meus bilhetes

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Técnica | Atalho «Os meus bilhetes» do painel (`/painel/meus-bilhetes`) | Sessão de staff com o papel «Técnico» e bilhetes atribuídos pelo operador |

Origem: US-E10-02 · SCRUM-36.

A técnica só vê os bilhetes que o operador lhe atribuiu; os bilhetes dos outros técnicos e os que ainda não têm técnico não aparecem. A atribuição faz-se do lado do operador (ver [Atribuir um bilhete a um técnico](operador.md#atribuir-um-bilhete-a-um-técnico)); depois de fazer o trabalho, é a técnica quem fecha o bilhete (ver [Fechar um bilhete](#fechar-um-bilhete)).

### Passos

1. No painel, em «O que pode fazer», escolha «Os meus bilhetes». A página tem o título «Os meus bilhetes» e o texto «Atribuídos pelo operador, do prazo mais curto para o mais longo.»
2. Em «Bilhetes atribuídos (N)», veja os seus bilhetes abertos, do prazo mais curto para o mais longo.
3. Cada bilhete mostra o código da bicicleta, a severidade, o hub e o tipo da bicicleta, o prazo («Prazo: » com dia e hora de Lisboa) e a descrição da avaria. Os que passaram o prazo têm a etiqueta «Fora do prazo».
4. Cada bilhete tem o botão «Fechar bilhete» (ver [Fechar um bilhete](#fechar-um-bilhete)).
5. Para voltar, escolha «Voltar ao painel».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar os bilhetes… | Os bilhetes estão a carregar. | Aguarde. |
| Não tem bilhetes atribuídos. | O operador ainda não lhe atribuiu nenhum bilhete aberto. | Nada a fazer; volte mais tarde. |
| Não foi possível carregar os bilhetes. | Falha ao ler os bilhetes. | Escolha «Tentar de novo». |

## Fechar um bilhete

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Técnica | Cartão do bilhete em «Os meus bilhetes» (`/painel/meus-bilhetes`) | Sessão de staff com o papel «Técnico» e um bilhete aberto atribuído a si |

Origem: US-E10-03 · SCRUM-40.

Quando acaba o trabalho no terreno, a técnica fecha o bilhete e escreve o que fez. O bilhete sai da lista e a bicicleta volta a poder ser usada.

### Passos

1. Em «Os meus bilhetes», no cartão do bilhete, escolha «Fechar bilhete».
2. Abre-se, dentro do cartão, a caixa «O que fez?» (dica «Até 500 caracteres.»), com os botões «Confirmar fecho» e «Cancelar». Só pode ter um formulário aberto de cada vez. Enquanto um bilhete está a ser fechado, os botões «Fechar bilhete» dos outros cartões ficam desativados até chegar a resposta.
3. Descreva o trabalho feito e escolha «Confirmar fecho». Aparece no topo da lista, por exemplo, «Bilhete da B-17 fechado no prazo.» (ou «Bilhete da B-17 fechado fora do prazo.») e o cartão sai da lista.
4. Para desistir, escolha «Cancelar»: o formulário fecha e o texto escrito é apagado.

### A regra do prazo

O bilhete fecha «no prazo» se for fechado até ao prazo, inclusive. Com o prazo às 12h00, fechar às 10h15 ou às 12h00 conta como «no prazo»; fechar às 12h01 conta como «fora do prazo». O bilhete fecha-se sempre, mesmo fora do prazo. O indicador «Bilhetes resolvidos no prazo» da gestora conta estes bilhetes fechados (ver [Gestora](gestora.md#indicadores-do-serviço)).

### O que acontece à bicicleta

| Estado da bicicleta ao fechar | O que acontece |
| :- | :- |
| «Em manutenção» | Passa a «Disponível». |
| «Em uso» (o bilhete foi aberto durante uma viagem) | Continua «Em uso» e passa a «Disponível» quando a viagem terminar. |
| Abatida entretanto | Fica como estava. |

### Mensagens

| Mensagem | Quando aparece | O que fazer |
| :- | :- | :- |
| Bilhete da B-17 fechado no prazo. | Fechou o bilhete até ao prazo. Aparece no topo da lista e o cartão sai. | Nada a fazer. |
| Bilhete da B-17 fechado fora do prazo. | Fechou o bilhete depois do prazo. Aparece no topo da lista e o cartão sai. | Nada a fazer. |
| Descreva o que fez. | A caixa «O que fez?» está vazia ou só tem espaços; também aparece se o servidor recusar o texto. O erro aparece a vermelho, junto ao campo. | Escreva o que fez e volte a escolher «Confirmar fecho». |
| Este bilhete já não lhe está atribuído ou já foi fechado. A lista foi atualizada. | O bilhete foi fechado entretanto ou passou a outro técnico (erro 404). Aparece no topo da lista. | Nada a fazer; veja a lista atualizada. |
| Não foi possível fechar o bilhete. Tente novamente dentro de momentos. | Falha do servidor. Aparece no cartão e o texto escrito mantém-se. Num caso raro, também aparece se a bicicleta mudou de estado ao mesmo tempo. | Escolha «Confirmar fecho» outra vez daqui a pouco. |

Pela API: `POST /api/tickets/{id}/close` com `{ "resolution": "…" }`, só para o papel «Técnico». Responde 200 (bilhete fechado), 400 (texto vazio ou demasiado longo), 403 (outro papel), 404 (bilhete que não é seu ou já fechado) e 409 (estado da bicicleta mudou ao mesmo tempo).
