# Hóspede · durante a viagem (aviso de carga)

Esta secção descreve como o hóspede escolhe o destino ao desbloquear a bicicleta e o aviso que o MarAzul mostra durante a viagem quando a carga deixa de chegar para regressar. É preciso ter a sessão de hóspede iniciada (código pessoal do check-in); sem sessão, o MarAzul leva à página «Entrar».

## Escolher o destino ao desbloquear

1. Na reserva, escolha «Desbloquear agora». Abre a página «Desbloquear bicicleta» (`/reservas/<reserva>/desbloquear`).
2. Em «Para onde vai?», escolha o destino. A lista mostra todas as localizações, exceto o hub onde levanta a bicicleta. Os pontos de interesse sem hub aparecem com «(sem hub)» a seguir ao nome, por exemplo «Miradouro da Costa Norte (sem hub)».
3. Escolha «Desbloquear bicicleta». O destino é obrigatório: sem escolher um, o pedido não é enviado. O botão passa a «A desbloquear…» enquanto o pedido é tratado.
4. Se correr bem, abre o ecrã da viagem (`/viagens/<viagem>`) com o título «Boa viagem!», a hora de início («A sua viagem começou às 15:17.») e o destino («Destino: Miradouro da Costa Norte»). As horas são as de Lisboa.

## O aviso de carga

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

## Mensagens

| Mensagem | Significado | O que fazer |
| :- | :- | :- |
| «Escolha um destino da lista.» | O destino não foi aceite | Escolha um destino em «Para onde vai?» |
| «A sua reserva expirou porque passaram mais de 15 minutos. Faça uma nova reserva.» | A janela de levantamento terminou (BR6) | Faça uma nova reserva |
| «Esta reserva pertence a outro hóspede.» | A reserva não é sua | Abra «As minhas reservas» com o seu código |
| «Não encontrámos esta reserva, ou ela já foi desbloqueada.» | A reserva já não existe ou já tem viagem | Veja «As minhas reservas» |
| «Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos.» | Falha temporária | Tente de novo daí a pouco |
| «Não foi possível carregar os destinos. Tente novamente dentro de momentos.» | A lista de destinos não carregou | Atualize a página |
| «Não foi possível atualizar a viagem. A tentar de novo…» | Falhou uma consulta; o ecrã continua a tentar | Nada a fazer; desaparece quando a ligação voltar |
| «Não encontrámos esta viagem.» | A viagem não existe | Volte a «As minhas reservas» |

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
