# Hóspede · durante a viagem (aviso de carga e devolução)

Esta secção descreve como o hóspede escolhe o destino ao desbloquear a bicicleta, o aviso que o MarAzul mostra durante a viagem quando a carga deixa de chegar para regressar e como devolve a bicicleta num hub para terminar a viagem. É preciso ter a sessão de hóspede iniciada (código pessoal do check-in); sem sessão, o MarAzul leva à página «Entrar».

## Escolher o destino ao desbloquear

1. Na reserva, escolha «Desbloquear agora». Abre a página «Desbloquear bicicleta» (`/reservas/<reserva>/desbloquear`).
2. Em «Para onde vai?», escolha o destino. A lista mostra todas as localizações, exceto o hub onde levanta a bicicleta. Os pontos de interesse sem hub aparecem com «(sem hub)» a seguir ao nome, por exemplo «Miradouro da Costa Norte (sem hub)».
3. Escolha «Desbloquear bicicleta». O destino é obrigatório: sem escolher um, o pedido não é enviado. O botão passa a «A desbloquear…» enquanto o pedido é tratado.
4. Se correr bem, abre o ecrã da viagem (`/viagens/<viagem>`) com o título «Boa viagem!», a hora de início («A sua viagem começou às 15:17.») e o destino («Destino: Miradouro da Costa Norte»). As horas são as de Lisboa.

## O aviso de carga

Origem: US-E7-03 · SCRUM-47 (aviso de carga em viagem, regra BR4).

O MarAzul acompanha a bateria da bicicleta durante a viagem. Quando a carga deixa de chegar para regressar ao hub de origem, mais a margem de segurança do contrato em vigor (BR4; hoje 15 pontos percentuais), o ecrã da viagem mostra este aviso:

| Texto | Significado |
| :- | :- |
| «Atenção: a carga já não chega para regressar.» | A bateria já não permite voltar ao hub de origem com segurança |
| «A bateria está a 24 % e o regresso ao hub de origem (Hotel Alvina Mar) precisa de 24,3 % (inclui a margem de segurança). Volte agora.» | Indica a carga atual, a carga que o regresso precisa e o hub de origem (os números variam com a viagem) |

- O ecrã consulta a viagem de 2 em 2 segundos, por isso o aviso aparece em poucos segundos, sem recarregar a página.
- O aviso aparece uma só vez: depois de aparecer, fica no ecrã e não volta a ser anunciado a cada consulta.
- O aviso só aparece em destinos sem hub (pontos de interesse). Num destino com hub, a bicicleta pode ser devolvida no destino e o ecrã não mostra aviso.
- Os destinos sem troço de regresso ao hub da bicicleta não criam exigência de carga nem aviso: o ecrã mostra só o início da viagem e o destino.
- Sem aviso, o ecrã mostra só o início da viagem e o destino.

### O que fazer

Quando aparecer o aviso, volte já ao hub de origem indicado no texto, enquanto a bateria ainda chega.

## Devolver a bicicleta e terminar a viagem

Origem: US-E8-02 · SCRUM-31 (devolução e hub alternativo, regras BR10 e BR12).

O ecrã da viagem (`/viagens/<viagem>`) tem, por baixo do início e do destino, o cartão «Devolver a bicicleta».

1. Em «Em que hub vai deixar a bicicleta?», escolha o hub onde está. A lista mostra só os hubs (os pontos de interesse não aceitam devoluções), cada um com as docas livres no momento em que a página abriu, por exemplo «Hotel Alvina Mar (6 docas livres)».
2. Escolha «Devolver a bicicleta». O botão passa a «A devolver…» enquanto o pedido é tratado.
3. Se o hub tiver uma doca livre, a viagem termina e o foco passa para o título: o título passa a «Viagem terminada», aparece «A viagem terminou às HH:MM. Obrigado por usar a MarAzul.» e o cartão «Encargo da viagem» com o hub, a duração, o encargo e o que foi capturado e libertado da caução (veja [encargos e caução](encargos.md)). A bicicleta fica «Disponível» nesse hub.

### O encargo (BR10)

O encargo é o preço de desbloqueio mais o preço de cada minuto iniciado, com os valores do contrato que estava em vigor quando a reserva foi feita. Uma versão do contrato publicada depois não muda o encargo de uma viagem já reservada.

| Linha do cartão | Exemplo com o contrato v1 (1,00 € de desbloqueio e 0,05 € por minuto) |
| :- | :- |
| «Desbloqueio» | 1,00 € |
| «Tempo (30 minutos iniciados)» | 1,50 € |
| «Sobretaxa» | 0,00 € |
| «Total» | 2,50 € |

A duração conta em segundos inteiros, do desbloqueio à devolução (as frações de segundo não contam), e cada minuto começado conta inteiro, ou seja, arredonda para cima: 30 min 00 s são 30 minutos (2,50 €) e 30 min 01 s já são 31 minutos (2,55 €). Os valores vêm sempre do contrato; os da tabela são os do contrato v1. A sobretaxa (BR11) e a cobrança da caução (BR9) estão em [encargos e caução](encargos.md).

### Quando o hub está cheio (BR12)

Se o hub escolhido não tiver docas livres, a devolução é recusada e a viagem continua. O ecrã mostra uma caixa de alerta:

| Situação | O que o ecrã mostra | O que fazer |
| :- | :- | :- |
| Há outro hub com docas livres até 1000 m | «O hub Praia da Ribeira não tem docas livres. O hub São Brás, a 650 m, tem docas livres.» e o botão «Devolver em São Brás (a 650 m)» | Leve a bicicleta até esse hub e escolha o botão (ou escolha o hub na lista) |
| Não há nenhum hub com docas livres até 1000 m | «O hub … não tem docas livres. Não há outro hub com docas livres perto. Contacte o operador: …» e a ligação de email do operador | Contacte o operador pelo email indicado |

- O hub proposto é o mais próximo com docas livres, em linha reta, até ao raio configurado (1000 m na instalação de referência, `ALTERNATIVE_HUB_RADIUS_METERS`). O contacto do operador também é configurado na instalação (`OPERATOR_CONTACT`).
- Quando duas pessoas devolvem ao mesmo tempo no último lugar livre, só uma devolução é aceite; a outra recebe a recusa com a proposta de outro hub (ou o contacto do operador).
- Na demonstração, São Brás fica a 650 m da Praia da Ribeira.

## Mensagens

| Mensagem | Significado | O que fazer |
| :- | :- | :- |
| «Escolha um destino da lista.» | O destino não foi aceite | Escolha um destino em «Para onde vai?» |
| «O prazo de levantamento desta reserva terminou. Faça uma nova reserva.» (ou o detalhe enviado pelo sistema) | A janela de levantamento terminou (BR6) | Faça uma nova reserva |
| «Esta reserva pertence a outro hóspede.» | A reserva não é sua | Abra «As minhas reservas» com o seu código |
| «Não encontrámos esta reserva, ou ela já foi desbloqueada.» | A reserva já não existe ou já tem viagem | Veja «As minhas reservas» |
| «Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos.» | Falha temporária | Tente de novo daí a pouco |
| «Não foi possível carregar os destinos. Tente novamente dentro de momentos.» | A lista de destinos não carregou | Atualize a página |
| «Não foi possível atualizar a viagem. A tentar de novo…» | Falhou uma consulta; o ecrã continua a tentar | Nada a fazer; desaparece quando a ligação voltar |
| «Não encontrámos esta viagem.» | A viagem não existe | Volte a «As minhas reservas» |
| «O hub … não tem docas livres. O hub …, a … m, tem docas livres.» | O hub está cheio (BR12) e há outro perto | Escolha «Devolver em …» |
| «… Não há outro hub com docas livres perto. Contacte o operador: …» | O hub está cheio e não há outro hub com docas livres até 1000 m (BR12) | Contacte o operador pelo email indicado |
| «Esta viagem já foi terminada. Atualize a página para ver o encargo.» | A viagem já tinha sido devolvida | Atualize a página |
| «Não existe nenhum local com o código ….» | O hub escolhido já não existe | Atualize a página e escolha outro hub |
| «Não foi possível devolver a bicicleta. Verifique a ligação e tente de novo.» | Falha de ligação | Tente de novo |
| «Não foi possível carregar os hubs para a devolução.» e o botão «Tentar de novo» | A lista de hubs não carregou | Escolha «Tentar de novo» |

## Demonstração

Para ver o aviso sem andar de bicicleta, use o simulador de frota (porta 8090) para publicar a bateria da B-03, uma bicicleta do Hotel Alvina Mar. Use uma bicicleta deste hub (B-03, B-09 ou B-15): é o hub com troços para o miradouro, por isso é onde o aviso se vê. A B-17 está em São Brás, que não tem troços, e não mostra aviso.

1. Faça a reserva da B-03, desbloqueie-a e escolha «Miradouro da Costa Norte (sem hub)». O ecrã da viagem abre sem aviso.
2. Publique uma bateria alta, que chega para regressar:

```bash
curl -X POST http://localhost:8090/scenarios \
  -H 'content-type: application/json' \
  -d '{"vehicleId":"B-03","batteryPercentage":80,"locked":false,"hubId":null}'
```

3. Publique agora uma bateria que já não chega (24 %):

```bash
curl -X POST http://localhost:8090/scenarios \
  -H 'content-type: application/json' \
  -d '{"vehicleId":"B-03","batteryPercentage":24,"locked":false,"hubId":null}'
```

4. Em menos de 5 segundos o ecrã mostra «Atenção: a carga já não chega para regressar.» Publicar outra leitura baixa não repete o aviso.
