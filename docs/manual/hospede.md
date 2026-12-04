# Hóspede

Esta página é para quem está alojado num hotel do Grupo Costa Alvina e quer usar uma bicicleta. Não é preciso criar conta: entra-se com o código pessoal recebido no check-in.

[Voltar ao índice do manual](README.md)

## Entrar com o código pessoal

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede (por exemplo, a Marta) | Botão «Entrar» no topo de qualquer página, ou «Entrar com o código» na secção «Hóspedes» da página inicial (`/login`) | Código pessoal do check-in; estar entre o check-in e 2 horas depois do check-out |

Origem: US-E1-03 · SCRUM-27 (login do hóspede com o código pessoal).

### Passos

1. Abra a aplicação (por exemplo, http://localhost:5173) e escolha «Entrar».
2. Escreva o código no campo «Código pessoal». No ambiente de demonstração, os códigos são `MARTA-2026`, `DUARTE-2026`, `INES-2026` e `PEDRO-2026`.
3. Escolha «Entrar». Enquanto o pedido decorre, o botão mostra «A entrar…».
4. Depois de entrar, volta à página onde estava; se foi pelo botão «Entrar», fica na página inicial. O topo passa a mostrar «Olá, » seguido do seu nome e o botão «Sair».
5. Para terminar a sessão, escolha «Sair» no topo.

A sessão dura no máximo 8 horas e nunca ultrapassa o fim da validade do código (2 horas depois do check-out). Fica guardada só no separador do navegador.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Código incorreto. Confirme o código que recebeu no check-in. | O código não corresponde a nenhum hóspede. | Confirme o código, incluindo letras maiúsculas e hífen, e tente de novo. |
| Este código não é válido neste momento. Vale do check-in até 2 horas depois do check-out. | Regra BR13: ainda não chegou o check-in, ou já passaram mais de 2 horas desde o check-out. | Use o código só dentro da estadia. Fora dela, fale com a receção do hotel. |
| Demasiadas tentativas. Aguarde um minuto e tente novamente. | Houve 5 códigos errados em menos de um minuto a partir do mesmo dispositivo ou rede. | Espere um minuto e escreva o código com atenção. |
| Escreva o seu código pessoal. | O campo está vazio. | Preencha o campo «Código pessoal». |
| A sua sessão terminou. Entre novamente. | A sessão expirou. Aparece em `/login?sessao=terminou`. | Entre outra vez com o mesmo código, se ainda estiver dentro da estadia. |
| Não foi possível entrar. Tente novamente dentro de momentos. | Falha inesperada ou serviço indisponível. | Tente outra vez. Se continuar, avise a receção. |

## Hóspede · encontrar uma bicicleta

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede com sessão iniciada | Página inicial, secção «Hubs» (`/#hubs`), e depois `/hubs/<hub>/bicicletas` | Ter entrado com o código pessoal |

Origem: US-E6-01 · SCRUM-23 (pesquisa por hub e tipo), subtarefa SCRUM-71.

### Passos

1. Na página inicial, escolha «Hubs» no menu do topo, ou escolha «Ver bicicletas» na secção «Hóspedes» depois de entrar.
2. Na secção «Procurar bicicletas», escolha o hub no campo «Onde está?» e escolha «Ver bicicletas». Em alternativa, escolha o nome do hub na lista «Hubs do Grupo Costa Alvina» (a ligação «Ver as bicicletas disponíveis»).
3. Se ainda não entrou, a aplicação leva-o primeiro a «Entrar» e, depois do código, regressa à pesquisa.
4. Na página «Bicicletas disponíveis», confirme o nome do hub no texto «Hub …».
5. Para ver só um tipo, abra o campo «Tipo de bicicleta» e escolha «Elétrica» ou «De carga». «Todos os tipos» volta a mostrar tudo.
6. Leia cada linha da lista: código da bicicleta (por exemplo, `B-17`), tipo, barra de carga e «Bateria … %». As bicicletas com mais bateria aparecem primeiro; em caso de empate, ordena-se pelo código.
7. Para mudar de hub, escolha «Voltar aos hubs».

Os hubs que a interface lista hoje são «Hotel Alvina Mar», «Praia da Ribeira» e «São Brás».

### Porque só aparecem algumas bicicletas

| Condição | Explicação |
| :- | :- |
| Estado «Disponível» | Bicicletas reservadas, em uso, em manutenção, inativas ou abatidas não aparecem. |
| Bateria igual ou superior ao mínimo do contrato | Regra BR1: o mínimo é definido no contrato em vigor (o campo «Bateria mínima para reservar»). Uma bicicleta com bateria exatamente igual ao mínimo aparece; abaixo dele, não. |
| Tipo escolhido | O filtro compara o tipo sem distinguir maiúsculas de minúsculas. |
| Opções do filtro | Só se oferecem os tipos que existem entre as bicicletas disponíveis do hub. |

Uma bicicleta que desapareceu da lista pode ter sido reservada por outra pessoa ou ter descido abaixo do mínimo de bateria. Carregue de novo a página para atualizar.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A procurar bicicletas… | A lista está a carregar. | Aguarde um instante. |
| Não há bicicletas disponíveis neste hub. | Lista vazia: nenhuma bicicleta do hub (ou do tipo escolhido) está disponível com a bateria mínima. | Escolha «Todos os tipos» ou outro hub, ou volte mais tarde. |
| Não foi possível carregar as bicicletas. Tente novamente dentro de momentos. | Falha de rede ou do serviço. | Recarregue a página. Se continuar, avise a receção. |
| Página não encontrada | O endereço está errado. | Escolha «Voltar ao início». |

