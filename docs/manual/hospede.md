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
4. Depois de entrar, volta à página onde estava; se foi pelo botão «Entrar», fica na página inicial, que passa a ser a [home do hóspede](#home-do-hóspede). O topo passa a mostrar um botão com o seu primeiro nome (por exemplo «Marta»), que abre o menu da sua conta com «As minhas reservas», «O meu histórico» e «Sair».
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

## Home do hóspede

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede com sessão iniciada | Página inicial (`/`) | Ter entrado com o código pessoal |

Com a sessão iniciada, a página inicial mostra «Olá, » e o seu primeiro nome, em vez da apresentação pública do serviço (que continua acessível pelas ligações do menu, por exemplo «Como funciona»). Da esquerda para a direita e de cima para baixo:

1. «Procurar bicicletas»: escolha o hub em «Onde está?» e «Ver bicicletas».
2. Um cartão com a sua reserva ativa, se tiver uma. O texto pequeno por cima do título indica o estado:

   | Estado | Detalhe | Botão |
   | :- | :- | :- |
   | «Reserva futura» | Dia e intervalo da reserva | «Abrir reserva» |
   | «Levantamento disponível» | «Levante a bicicleta nos próximos mm:ss, aproximadamente.» (contagem indicativa, calculada com as condições atuais) | «Desbloquear agora» |
   | «Prazo provavelmente terminado» | «Pelas condições atuais o prazo terminou. Pode tentar desbloquear: o sistema confirma.» | «Desbloquear agora» |
   | «Viagem em curso» | «Começou às HH:MM.» | «Voltar à viagem» |

   Sem reserva ativa, o cartão diz «Sem reservas ativas». Se a lista não carregar, aparece «Não foi possível carregar as suas reservas.»
3. «Atalhos»: «As minhas reservas», «O meu histórico» e «Como funciona».
4. O cartão «A minha estadia» (ver [autorização de menores](#a-minha-estadia-e-a-autorização-de-menores)).

## Hóspede · encontrar uma bicicleta

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede com sessão iniciada | Página inicial, secção «Hubs» (`/#hubs`), e depois `/hubs/<hub>/bicicletas` | Ter entrado com o código pessoal |

Origem: US-E6-01 · SCRUM-23 (pesquisa por hub e tipo), subtarefa SCRUM-71; US-E7-01 · SCRUM-34 (pesquisa com destino).

### Passos

1. Com a sessão iniciada, use «Procurar bicicletas» na [home do hóspede](#home-do-hóspede). Sem sessão, escolha «Hubs» no menu do topo.
2. Escolha o hub no campo «Onde está?» e escolha «Ver bicicletas». Em alternativa, escolha o nome do hub na lista «Hubs do Grupo Costa Alvina» (a ligação «Ver as bicicletas disponíveis»).
3. Se ainda não entrou, a aplicação leva-o primeiro a «Entrar» e, depois do código, regressa à pesquisa.
4. Na página «Bicicletas disponíveis», confirme o nome do hub no texto «Hub …».
5. Para ver só um tipo, abra o campo «Tipo de bicicleta» e escolha «Elétrica» ou «De carga». «Todos os tipos» volta a mostrar tudo.
6. Em «Ordenar por», escolha «Mais bateria primeiro» (a ordem inicial), «Menos bateria primeiro» ou «Código». Em caso de empate de bateria, ordena-se pelo código.
7. Leia o total acima da lista («3 bicicletas com carga para reservar») e cada linha: código da bicicleta (por exemplo, `B-17`), tipo, barra de carga e «Bateria … %». Com um destino escolhido, cada linha mostra também «Mínimo para o destino: … %».
8. Em cada linha, «Reservar agora» reserva já a bicicleta e «Reservar para mais tarde» reserva para um dia e hora futuros (ver [Reservar](reservas.md)). Se escolheu um destino, ele acompanha a reserva imediata e fica pré-selecionado no desbloqueio.
9. Para mudar de hub, escolha «Voltar aos hubs».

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

Crie primeiro a reserva (ver [Reservas](reservas.md)). O ecrã de desbloqueio abre-se com «Desbloquear agora» na página inicial ou no detalhe da reserva, com «Desbloquear» em «As minhas reservas», ou pelo endereço da reserva.

### Passos

1. Escolha «Desbloquear agora» ou abra o endereço `/reservas/<id da reserva>/desbloquear`. Sem sessão, a aplicação pede primeiro o código pessoal e depois volta a esta página.
2. Leia a linha «Pelas condições atuais, levante a bicicleta até HH:MM: faltam mm:ss.» A contagem é indicativa: calcula-se com a janela de levantamento do contrato em vigor e atualiza-se sozinha. Se as condições não puderem ser carregadas, a hora não é mostrada.
3. Em «Para onde vai?», confirme o destino. Se o escolheu na pesquisa, já vem selecionado; senão, escolha um da lista (os pontos de interesse têm «(sem hub)»).
4. Escolha «Desbloquear bicicleta». Enquanto decorre, o botão mostra «A desbloquear…».
5. Se correr bem, abre a página da viagem.
6. No fim, devolva a bicicleta num hub no cartão «Devolver a bicicleta» do ecrã da viagem: veja [devolver a bicicleta e terminar a viagem](viagem.md#devolver-a-bicicleta-e-terminar-a-viagem).

A janela de levantamento (regra BR6) abre no início da reserva e fecha no fim do prazo definido no contrato, no campo «Janela de levantamento». Quem decide se pode desbloquear é o sistema, com a janela do contrato em vigor: a contagem é só uma estimativa. Se o relógio indicar que a janela ainda não abriu ou já terminou, o ecrã avisa («Pelas condições atuais…») mas o formulário continua disponível enquanto a reserva estiver ativa. Se a reserva foi cancelada, expirou ou já terminou, o ecrã não mostra o formulário: indica o motivo e a ligação «Ver as minhas reservas».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| O prazo de levantamento desta reserva terminou. Faça uma nova reserva. | Regra BR6: a janela fechou (texto usado quando o sistema não envia o detalhe). | Faça uma nova reserva. |
| Esta reserva só começa a dd/MM às HH:mm. | Regra BR6: a reserva é futura e ainda não pode ser desbloqueada. | Volte à hora indicada. |
| O prazo de levantamento terminou. Faça uma nova reserva. | Regra BR6: o prazo da reserva acabou com o ecrã aberto. | Faça uma nova reserva. |
| A viagem desta reserva já começou. | A reserva já foi desbloqueada. | Abra a viagem. |
| Esta reserva já não pode ser desbloqueada. | A reserva foi cancelada, expirou ou já terminou. | Veja «As minhas reservas». |
| A janela de levantamento abre a dd/MM às HH:mm. Tente novamente a essa hora. | Mensagem do servidor para um pedido feito antes da hora. | Volte à hora indicada. |
| Escolha um destino da lista. | Não escolheu o destino. | Escolha um em «Para onde vai?». |
| O regresso previsto às HH:mm passa a hora-limite das HH:mm. | Regra BR5: com o ponto de interesse escolhido, a bicicleta não volta ao hub antes da hora-limite do contrato. A mensagem vem do servidor. | Escolha um destino mais perto ou um hub, ou volte noutro dia. |
| Esta reserva pertence a outro hóspede. | A reserva não é sua. | Entre com o seu código ou confirme o endereço. |
| Não encontrámos esta reserva, ou ela já foi desbloqueada. | A reserva não existe ou já tem viagem. | Confirme o endereço; se já desbloqueou, a viagem está em curso. |
| O pedido não é válido. Abra de novo a página da sua reserva. | O endereço não tem um identificador válido. | Abra outra vez a ligação da reserva. |
| Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez dentro da janela. |

## A minha estadia e a autorização de menores

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Hóspede adulto (por exemplo, a Marta) | Home do hóspede (`/`), cartão «A minha estadia» | Ter entrado com o código pessoal; ser adulto na estadia |

Origem: US-E1-02 · SCRUM-24 (estadias e ocupantes, regra BR14).

Um menor vê no lugar deste cartão a explicação «Como menor, só pode reservar se um adulto da sua estadia o autorizar e se cumprir a idade mínima do serviço.» Os menores de uma estadia só reservam depois de um adulto da mesma estadia os autorizar, a partir da idade mínima definida no contrato.

### Passos

1. Entre com o código de um adulto, por exemplo `MARTA-2026`.
2. Na home, desça até ao cartão «A minha estadia», que diz «Autorize os menores da estadia a reservar.»
3. Encontre o menor, por exemplo o Duarte (16 anos).
4. Para autorizar, escolha o interruptor ao lado do nome: passa de «Sem autorização» a «Autorizado a reservar».
5. Para retirar a autorização, escolha de novo o interruptor.
6. Enquanto houver um menor por autorizar, o cartão lembra «Ative a autorização para que o menor possa reservar bicicletas.»
7. Um menor abaixo da idade mínima, por exemplo a Inês (12 anos), mostra «Ainda não pode reservar (demasiado jovem)» e não tem interruptor. A idade mínima é a do contrato em vigor, e o motivo exato aparece, vindo do servidor, quando o menor tenta reservar.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Não há menores na sua estadia. | A estadia só tem adultos. | Nada a fazer. |
| Só um adulto desta estadia pode autorizar. | Regra BR14: só um adulto da mesma estadia autoriza, e só menores com a idade mínima. | Peça a um adulto da estadia. |
| Não foi possível alterar a autorização. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez. |

## Hóspede · histórico e encargos

Origem: US-E9-02 · SCRUM-43.

1. Com a sessão iniciada, escolha «O meu histórico» nos atalhos da home ou no menu com o seu nome no topo (ou abra `/historico`).
2. A página lista todas as suas viagens, tanto as terminadas como as que estão em curso, pela mais recente primeiro.
3. Cada cartão mostra o código da bicicleta, o percurso, a duração (`min s`) e o encargo separado em **Desbloqueio**, **Tempo**, **Sobretaxa** e **Total** (ou **Total estimado** nas viagens em curso).
4. Cada cartão indica «Em curso» ou «Terminada». Uma viagem terminada com o pagamento liquidado mostra «Pagamento concluído». Se alguma viagem tiver um encargo pendente (por exemplo, uma cobrança à parte recusada), aparece o aviso «Tem um valor pendente por regularizar», com «Valor em falta: …», no topo da página, e «Encargo pendente: … em falta.» no cartão dessa viagem. «Ver viagem» abre o recibo.
5. Cada hóspede só vê o seu próprio histórico (`GET /api/trips?mine` e `GET /api/charges`). Pedir o histórico de outro hóspede devolve `403`.
