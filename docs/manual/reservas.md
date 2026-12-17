# Hóspede · reservar agora, reservar para mais tarde e cancelar

Esta secção descreve como o hóspede reserva uma bicicleta para levantar já ou para um dia e uma hora futuros, e como vê e cancela as suas reservas. É preciso ter a sessão de hóspede iniciada (código pessoal do check-in); sem sessão, o MarAzul leva à página «Entrar».

Origem: US-E6-02 · SCRUM-28 (reserva imediata) e US-E6-03 · SCRUM-32 (reserva para um período e cancelamento).

## Reservar agora

Serve para levantar a bicicleta logo a seguir (reserva imediata).

1. Entre com o código pessoal e escolha o hub na página inicial. Abre a lista «Bicicletas disponíveis».
2. Na bicicleta que quer, escolha «Reservar agora». Abre a página «Reservar a B-17», com a bicicleta (tipo e bateria), o «Hub de levantamento», o «Destino» (se o escolheu na pesquisa) e o «Prazo de levantamento». Se recarregar a página ou a abrir por uma ligação guardada, aparece «A carregar a bicicleta…» e depois a mesma página.
3. A página mostra a caução e o prazo para levantar a bicicleta, por exemplo «A caução de 25,00 € é pré-autorizada e libertada se não levantar a bicicleta em 15 minutos.» Os valores são os do contrato em vigor.
4. Escolha «Confirmar reserva». Se mudar de ideias, escolha «Voltar» para regressar à lista.
5. Se correr bem, abre a página «B-17 reservada», com «Pelas condições atuais, levante a bicicleta até 14:45», o contador «Faltam cerca de mm:ss», o hub, o destino escolhido e «Caução de 25,00 € pré-autorizada». Escolha «Desbloquear agora» para levantar a bicicleta; o destino já vem selecionado.

A página da reserva (`/reservas/<reserva>`) mostra sempre o estado atual:

| Estado | O que mostra |
| :- | :- |
| Reserva futura | «Reserva futura: começa a dd/MM às HH:mm.», «Pelas condições atuais, levante a bicicleta até HH:mm», «Ver as minhas reservas» e «Tentar desbloquear» |
| Levantamento aberto | «Pelas condições atuais, levante a bicicleta até HH:mm», o contador e «Desbloquear agora» |
| Prazo estimado terminado | «Pelas condições atuais, o prazo de levantamento terminou às HH:mm. Pode tentar desbloquear: o sistema confirma.», «Tentar desbloquear» e «Procurar outra bicicleta» |
| Em curso | Título «B-17 em viagem», «A viagem desta reserva já começou.» e «Ver a viagem» |
| Terminada | Título «Viagem com a B-17 concluída», «A viagem desta reserva já terminou.», o «Valor inicial» da caução (a liquidação consta do recibo) e «Ver o recibo» (ou «Ver o histórico» se a viagem não for encontrada) |
| Cancelada ou expirada | Título «Reserva da B-17 cancelada» ou «Reserva da B-17 expirada», «Esta reserva foi cancelada.» ou «Esta reserva expirou sem levantamento.», o «Valor inicial» da caução e «Procurar outra bicicleta» |

Se não levantar a bicicleta dentro do prazo, a reserva expira e a caução é libertada.

## Reservar para mais tarde

1. Entre com o código pessoal e escolha o hub na página inicial. Abre a lista «Bicicletas disponíveis».
2. Na bicicleta que quer, escolha «Reservar para mais tarde». Abre a página com o mesmo título (`/hubs/<hub>/bicicletas/<bicicleta>/reservar-mais-tarde`). O botão «Reservar agora» da lista faz a reserva imediata.
3. Em «Dia», escolha o dia (não pode ser anterior a hoje). Em «Hora», escolha a hora. As horas são as de Lisboa.
4. Escolha «Confirmar reserva». O botão passa a «A reservar…» enquanto o pedido é tratado. O pagamento da caução é simulado: a página indica «Pagamento da caução simulado (cartão de demonstração)».
5. Se correr bem, aparece «Reserva confirmada.» com o intervalo («A bicicleta B-17 fica reservada das 10:00 às 14:00 de 05/12.») e o valor da caução («Caução de 25,00 € pré-autorizada.»). Escolha «Ver as minhas reservas» para a ver na lista.

## As minhas reservas

Com a sessão iniciada, escolha «As minhas reservas» nos atalhos da home, ou no menu com o seu nome no topo (`/reservas`). A lista mostra, por reserva, a bicicleta, o hub, o período reservado («Reservada das 10:00 às 14:00 de 05/12»), o início do levantamento («Levantamento a partir das …») e o estado. A ligação «Ver detalhe» abre a reserva (`/reservas/<reserva>`). A página tem um relógio vivo: quando o prazo da reserva acaba com a página aberta, «Cancelar reserva» desaparece sem recarregar. «Desbloquear» mantém-se enquanto a reserva estiver ativa: o sistema decide.

| Estado | Significado | O que pode fazer |
| :- | :- | :- |
| Reserva futura | A bicicleta está guardada para si; o levantamento ainda não abriu | «Cancelar reserva» |
| Levantamento disponível · faltam cerca de mm:ss | Já pode levantar a bicicleta (contagem indicativa) | «Desbloquear» ou «Cancelar reserva» |
| Prazo de levantamento provavelmente terminado | Pelas condições atuais o prazo acabou; o sistema confirma ao tentar | «Desbloquear» (se o sistema recusar, faça uma nova reserva) |
| Em curso | A viagem já começou | Nada a fazer aqui |

Se não tiver reservas, a página diz «Ainda não tem reservas.»

### Cancelar uma reserva

1. Numa reserva confirmada que ainda não levantou, antes do início ou durante a janela de levantamento, escolha «Cancelar reserva». Vale também para as reservas imediatas.
2. Aparece a pergunta «Cancelar a reserva da B-17?». Escolha «Sim, cancelar» para cancelar ou «Não» (ou a tecla Escape) para a manter.
3. Depois de cancelar aparece «Reserva cancelada. A caução foi libertada.» e a reserva sai da lista.

## Regras que se aplicam

| Regra | O que significa |
| :- | :- |
| BR7 | Cada reserva ocupa a bicicleta durante a duração máxima do contrato em vigor (240 minutos no contrato atual). O fim do intervalo não conta: outra reserva pode começar à hora a que esta termina |
| BR8 | Só pode ter uma reserva ativa de cada vez. Para fazer outra, cancele a atual |
| BR9 | A reserva só se confirma se a caução for pré-autorizada. Quando é recusada, a reserva não é feita |
| BR13 | O código pessoal só vale durante a estadia; fora dela a reserva é recusada e a mensagem explica porquê |

## Mensagens

| Mensagem | Significado | O que fazer |
| :- | :- | :- |
| «Esta bicicleta já está reservada nesse período. Escolha outra hora ou outra bicicleta.» | Outra reserva ocupa a bicicleta nessa hora (BR7) | Mude a hora ou volte à lista e escolha outra bicicleta |
| «Já tem uma reserva ativa. Cancele-a antes de fazer outra.» | Já tem uma reserva (BR8) | Cancele-a em «As minhas reservas» |
| «A pré-autorização da caução foi recusada.» | O pagamento da caução não passou (BR9) | Tente novamente; se persistir, fale com a receção |
| «Esta bicicleta deixou de estar disponível para reserva.» | A bicicleta já não cumpre as condições (BR1) | Volte à lista e escolha outra |
| «Esta bicicleta já não está disponível para reservar (BR1).» | Na reserva imediata, a bicicleta deixou de cumprir as condições | Volte à lista com «Voltar» e escolha outra |
| «Esta bicicleta já não está disponível para reservar.» | Abriu a página «Reservar bicicleta» por uma ligação ou recarregou-a e a bicicleta já não está na lista do hub | Escolha «Ver bicicletas disponíveis» e escolha outra |
| «Não foi possível carregar a bicicleta. Tente novamente dentro de momentos.» | Falha de rede ou do serviço ao abrir a página por uma ligação ou ao recarregá-la | Recarregue a página. Se continuar, escolha «Ver bicicletas disponíveis» |
| «Outra pessoa acabou de reservar esta bicicleta (BR7).» | Na reserva imediata, alguém reservou a bicicleta antes | Volte à lista e escolha outra |
| «Já tem uma reserva ou viagem ativa (BR8).» | Na reserva imediata, já tem uma reserva ou uma viagem em curso | Cancele a reserva ou termine a viagem |
| «O cartão recusou a pré-autorização da caução (BR9).» | Na reserva imediata, o pagamento da caução não passou | Tente novamente; se persistir, fale com a receção |
| «Não foi possível carregar as condições da reserva.» | A página não conseguiu obter a caução e o prazo | Volte à lista e tente de novo |
| «Não foi possível reservar. Tente novamente.» | Falha temporária na reserva imediata | Tente de novo daí a pouco |
| «Não foi possível carregar a reserva. Tente novamente dentro de momentos.» | Falha temporária ao abrir a página da reserva | Atualize a página |
| «Escolha um dia e uma hora no futuro.» | Falta o dia ou a hora, ou a hora já passou | Preencha «Dia» e «Hora» com um momento futuro |
| Mensagem do servidor sobre o código ou a estadia (BR13, BR14) | O código não vale nesse momento ou a reserva não cabe na estadia | Escolha outro momento, dentro da estadia, ou fale com a receção |
| «Não foi possível reservar. Tente novamente dentro de momentos.» | Falha temporária | Tente de novo daí a pouco |
| «Esta reserva pertence a outro hóspede.» | Tentou cancelar uma reserva que não é sua | Abra «As minhas reservas» com o seu código |
| «Não encontrámos esta reserva.» | A reserva já não existe | Atualize a página «As minhas reservas» |
| «Esta reserva já não pode ser cancelada: a viagem já começou ou o prazo terminou.» | Depois de desbloquear a bicicleta, ou passado o prazo de levantamento, já não há nada a cancelar | Atualize a página «As minhas reservas» |
| «Não foi possível cancelar a reserva. Tente novamente dentro de momentos.» | Falha temporária | Tente de novo daí a pouco |
