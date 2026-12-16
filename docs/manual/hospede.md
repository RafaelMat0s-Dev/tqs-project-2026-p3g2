# Hóspede

Esta página é para quem está alojado num hotel do Grupo Costa Alvina e quer usar uma bicicleta. Não é preciso criar conta: entra-se com o código pessoal recebido no check-in.

[Voltar ao índice do manual](README.md)

Outras páginas para o hóspede: [reservar agora, reservar para mais tarde e cancelar](reservas.md), [durante a viagem (aviso de carga e devolução)](viagem.md) e [encargos e caução](encargos.md).

## Entrar com o código pessoal

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede (por exemplo, a Marta) | Botão «Entrar» no topo de qualquer página, ou «Entrar com o código» na secção «Hóspedes» da página inicial (`/login`) | Código pessoal do check-in; estar entre o check-in e 2 horas depois do check-out |

Origem: US-E1-03 · SCRUM-27 (login do hóspede com o código pessoal).

### Passos

1. Abra a aplicação (por exemplo, http://localhost:5173) e escolha «Entrar».
2. Escreva o código no campo «Código pessoal». No ambiente de demonstração, os códigos são `MARTA-2026`, `DUARTE-2026`, `INES-2026` e `PEDRO-2026`.
3. Escolha «Entrar». Enquanto o pedido decorre, o botão mostra «A entrar…».
4. Depois de entrar, volta à página onde estava; se foi pelo botão «Entrar», fica na página inicial. O topo passa a mostrar um botão com o seu primeiro nome (por exemplo «Marta»), que abre o menu da sua conta com «As minhas reservas», «O meu histórico» e «Sair».
5. Para terminar a sessão, abra o menu com o seu nome no topo e escolha «Sair».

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

Origem: US-E6-01 · SCRUM-23 (pesquisa por hub e tipo), subtarefa SCRUM-71; US-E7-01 · SCRUM-34 (pesquisa com destino).

### Passos

1. Na página inicial, escolha «Hubs» no menu do topo, ou escolha «Ver bicicletas» na secção «Hóspedes» depois de entrar.
2. Na secção «Procurar bicicletas», escolha o hub no campo «Onde está?» e escolha «Ver bicicletas». Em alternativa, escolha o nome do hub na lista «Hubs do Grupo Costa Alvina» (a ligação «Ver as bicicletas disponíveis»).
3. Se ainda não entrou, a aplicação leva-o primeiro a «Entrar» e, depois do código, regressa à pesquisa.
4. Na página «Bicicletas disponíveis», confirme o nome do hub no texto «Hub …».
5. Para ver só um tipo, abra o campo «Tipo de bicicleta» e escolha «Elétrica» ou «De carga». «Todos os tipos» volta a mostrar tudo.
6. Leia cada linha da lista: código da bicicleta (por exemplo, `B-17`), tipo, barra de carga e «Bateria … %». As bicicletas com mais bateria aparecem primeiro; em caso de empate, ordena-se pelo código.
7. Para mudar de hub, escolha «Voltar aos hubs».

### Pesquisar com destino

1. Na página «Bicicletas disponíveis», abra o campo «Destino» e escolha o hub para onde vai (para um ponto de interesse, veja [Destino sem hub](#destino-sem-hub-ida-e-volta)). «Sem destino» volta à pesquisa normal.
2. Leia o aviso acima da lista: «Até … gasta … pp; precisa de pelo menos … % de carga.» (pp são pontos percentuais da bateria).
3. A lista passa a mostrar só as bicicletas com essa carga ou mais. Por exemplo, para a Praia da Ribeira com um consumo de 14,1 pp, uma bicicleta com 29 % não aparece e uma com 30 % aparece.

A carga exigida é o consumo estimado a partir da distância e da subida do percurso (regra BR2) mais a margem definida no contrato (regra BR3). O mínimo para reservar (regra BR1) continua a aplicar-se.

### Destino sem hub: ida e volta

Um ponto de interesse, como o «Miradouro da Costa Norte», não tem docas: a bicicleta tem de voltar ao hub onde foi levantada. Por isso, a carga exigida conta a ida, o regresso e a margem do contrato (regra BR4).

| Percurso desde o «Hotel Alvina Mar» | Ida | Regresso | Margem | Carga exigida |
| :- | :- | :- | :- | :- |
| «Miradouro da Costa Norte» (6,2 km, 410 m de subida) | 33,9 pp | 9,3 pp | 15 pp | 58,2 pp: uma bicicleta com 58 % não aparece e uma com 59 % aparece |

O regresso é mais barato porque é a descer, e a descida não recupera carga. Se a rede não tiver o troço de regresso até ao hub, a lista fica vazia, porque não é possível garantir que a bicicleta volta.

#### Hora-limite de regresso

Ao desbloquear uma bicicleta para um ponto de interesse, a aplicação calcula quanto tempo demora a ida e volta à velocidade do contrato, arredondado para cima ao minuto. Se o regresso previsto passar a hora-limite do contrato, o desbloqueio é recusado (regra BR5). Os destinos com hub não têm hora-limite.

| Percurso desde o «Hotel Alvina Mar» | Ida e volta a 15 km/h | Hora-limite | Desbloqueio |
| :- | :- | :- | :- |
| «Miradouro da Costa Norte» (6,2 km para cada lado) | 50 minutos | 18h00 | Às 17h10 é aceite (regressa às 18h00); às 17h11 é recusado |

A hora-limite e a velocidade são as da versão do contrato em vigor quando a reserva foi feita. Se mudarem depois, a reserva já feita continua com os valores antigos; só as reservas novas usam os valores novos.

#### Passos

1. Na página «Bicicletas disponíveis», abra o campo «Destino». Os pontos de interesse aparecem depois dos hubs, com «(sem hub)» a seguir ao nome, por exemplo «Miradouro da Costa Norte (sem hub)».
2. Escolha o ponto de interesse.
3. Leia o aviso acima da lista: «Até Miradouro da Costa Norte e volta gasta 43,2 pp; precisa de pelo menos 59 % de carga. O destino não tem hub, por isso a carga inclui o regresso.»
4. A lista passa a mostrar só as bicicletas com essa carga ou mais.

Se a lista de locais não carregar, o campo «Destino» mostra só os hubs.

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Até … e volta gasta … pp; precisa de pelo menos … % de carga. O destino não tem hub, por isso a carga inclui o regresso. | O destino é um ponto de interesse: conta a ida, o regresso e a margem (regra BR4). | Escolha uma bicicleta da lista. |
| Nenhuma bicicleta tem carga suficiente para este destino. | Nenhuma bicicleta do hub chega para ir e voltar. | Escolha outro destino ou volte mais tarde. |
| Não há percurso conhecido até este destino. | Falta o troço de ida ou de regresso entre o hub e o ponto de interesse. | Escolha outro destino ou pergunte na receção. |

Origem: US-E7-02 · SCRUM-38.

Os hubs que a interface lista hoje são «Hotel Alvina Mar», «Praia da Ribeira» e «São Brás».

A rede completa, com os hubs e os pontos de interesse registados pelo operador, já está na API em `GET /api/locations`, com o mesmo token do código pessoal. Para cada hub mostra as docas livres (`freeDocks`), ou seja, quantas bicicletas ainda pode lá devolver. Os pontos de interesse, como o «Miradouro da Costa Norte», são destinos de passeio: não têm docas e não aceitam devoluções (`acceptsReturns` a `false`). Ainda não há ecrã para esta lista. Origem: US-E3-01 · SCRUM-22.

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
| Não há percurso conhecido até este destino. | A rede ainda não tem o troço entre o hub e o destino, por isso não é possível garantir a carga e a lista fica vazia. | Escolha outro destino ou «Sem destino», ou pergunte na receção. |
| Nenhuma bicicleta tem carga suficiente para este destino. | Há percurso, mas nenhuma bicicleta do hub tem a carga exigida. | Escolha outro destino ou volte mais tarde. |
| Não foi possível carregar as bicicletas. Tente novamente dentro de momentos. | Falha de rede ou do serviço. | Recarregue a página. Se continuar, avise a receção. |
| Página não encontrada | O endereço está errado. | Escolha «Voltar ao início». |

## Desbloquear uma reserva

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede com sessão iniciada | `/reservas/<id da reserva>/desbloquear` | Ter uma reserva sua e estar dentro da janela de levantamento |

Origem: US-E8-01 · SCRUM-30 (desbloqueio na janela de levantamento).

A criação de reservas ainda não tem ecrã: a reserva é feita pela API (`/api/bookings`, ver o [Swagger](http://localhost:5173/swagger-ui/index.html)). O ecrã de desbloqueio abre-se pelo endereço da reserva.

### Passos

1. Abra o endereço `/reservas/<id da reserva>/desbloquear`. Sem sessão, a aplicação pede primeiro o código pessoal e depois volta a esta página.
2. Leia o texto «Tem 15 minutos a partir do início da reserva para desbloquear a bicicleta.»
3. Escolha «Desbloquear bicicleta». Enquanto decorre, o botão mostra «A desbloquear…».
4. Se correr bem, aparece «Boa viagem!» e «A sua viagem começou às HH:MM.» (hora de Lisboa).
5. No fim, devolva a bicicleta num hub no cartão «Devolver a bicicleta» do mesmo ecrã: veja [devolver a bicicleta e terminar a viagem](viagem.md#devolver-a-bicicleta-e-terminar-a-viagem).

A janela de levantamento (regra BR6) abre no início da reserva e fecha no fim do prazo definido no contrato. O texto do ecrã indica 15 minutos; o valor que conta é o do contrato em vigor, no campo «Janela de levantamento».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A sua reserva expirou porque passaram mais de 15 minutos. Faça uma nova reserva. | Regra BR6: a janela fechou. O número de minutos vem do contrato. | Faça uma nova reserva. |
| A janela de levantamento abre a dd/MM às HH:mm. Tente novamente a essa hora. | Regra BR6: ainda é cedo. A mensagem vem do servidor e aparece tal como é enviada. | Volte à hora indicada. |
| O regresso previsto às HH:mm passa a hora-limite das HH:mm. | Regra BR5: com o ponto de interesse escolhido, a bicicleta não volta ao hub antes da hora-limite do contrato. A mensagem vem do servidor. | Escolha um destino mais perto ou um hub, ou volte noutro dia. |
| Esta reserva pertence a outro hóspede. | A reserva não é sua. | Entre com o seu código ou confirme o endereço. |
| Não encontrámos esta reserva, ou ela já foi desbloqueada. | A reserva não existe ou já tem viagem. | Confirme o endereço; se já desbloqueou, a viagem está em curso. |
| O pedido não é válido. Abra de novo a página da sua reserva. | O endereço não tem um identificador válido. | Abra outra vez a ligação da reserva. |
| Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez dentro da janela. |

## A minha estadia e a autorização de menores

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede adulto (por exemplo, a Marta) | Página inicial, secção «Hóspedes», cartão «A minha estadia» | Ter entrado com o código pessoal; ser adulto na estadia |

Origem: US-E1-02 · SCRUM-24 (estadias e ocupantes, regra BR14).

Quem não é adulto não vê este cartão. Os menores de uma estadia só reservam depois de um adulto da mesma estadia os autorizar, a partir da idade mínima definida no contrato.

### Passos

1. Entre com o código de um adulto, por exemplo `MARTA-2026`.
2. Na página inicial, escolha «Hóspedes» no rodapé para chegar à secção «Hóspedes».
3. No cartão «A minha estadia», encontre o menor, por exemplo o Duarte (16 anos).
4. Para autorizar, escolha o interruptor ao lado do nome: passa de «Sem autorização» a «Autorizado a reservar».
5. Para retirar a autorização, escolha de novo o interruptor.
6. Um menor abaixo da idade mínima, por exemplo a Inês (12 anos), mostra «Ainda não pode reservar (menos de 16 anos)» e não tem interruptor.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Não há menores na sua estadia. | A estadia só tem adultos. | Nada a fazer. |
| Só um adulto desta estadia pode autorizar. | Regra BR14: só um adulto da mesma estadia autoriza, e só menores com a idade mínima. | Peça a um adulto da estadia. |
| Não foi possível alterar a autorização. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez. |

## Hóspede · histórico e encargos

Origem: US-E9-02 · SCRUM-43.

1. Com a sessão iniciada, abra o menu com o seu nome no topo e escolha «O meu histórico» (ou abra `/historico`).
2. A página lista todas as suas viagens, tanto as terminadas como as que estão em curso, pela mais recente primeiro.
3. Cada cartão mostra o código da bicicleta, o percurso, a duração (`min s`) e o encargo separado em **Desbloqueio**, **Tempo**, **Sobretaxa** e **Total** (ou **Total estimado** nas viagens em curso).
4. Se alguma viagem tiver um encargo pendente (por exemplo, uma cobrança à parte recusada), aparece um aviso destacado no topo da página e no cartão dessa viagem com o valor em falta.
5. Cada hóspede só vê o seu próprio histórico (`GET /api/trips?mine` e `GET /api/charges`). Pedir o histórico de outro hóspede devolve `403`.
