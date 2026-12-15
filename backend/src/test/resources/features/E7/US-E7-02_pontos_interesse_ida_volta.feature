# language: pt
@REQ_SCRUM-38 @US-E7-02 @E7 @BR4 @BR5
Funcionalidade: Pontos de interesse com ida e volta, e hora-limite
  Como hóspede
  Quero ir a um ponto sem hub e ter a certeza de que consigo voltar a tempo
  Para aproveitar o passeio sem riscos

  Contexto:
    Dado o hub "Hotel Alvina Mar"
    E o ponto de interesse "Miradouro da Costa Norte", sem hub de devolução, a 6,2 km, com 410 m de subida e 0 m de descida
    E que a Marta está autenticada como hóspede

  @BR4
  Esquema do Cenário: O Miradouro exige 33,9 + 9,3 + 15 = 58,2 pp para ir e voltar
    Dado uma bicicleta disponível no hub com <bateria> % de bateria
    Quando a Marta procura veículos para o "Miradouro da Costa Norte"
    Então a bicicleta <resultado> na lista de veículos elegíveis

    Exemplos:
      | bateria | resultado  |
      | 58      | não consta |
      | 59      | consta     |

  @BR5 @TEST_SCRUM-459
  Esquema do Cenário: Com a hora-limite das 18h00 e 50 minutos de ida e volta, o desbloqueio às <hora> é <decisão>
    Dado a hora-limite de regresso é às 18h00
    E uma reserva da Marta para o "Miradouro da Costa Norte"
    Quando a Marta desbloqueia a bicicleta às <hora>
    Então a resposta tem o estado <estado>

    Exemplos:
      | hora  | decisão  | estado |
      | 17h10 | aceite   | 201    |
      | 17h11 | recusado | 422    |

  @BR5
  Cenário: O desbloqueio recusado pela hora-limite indica a regra BR5
    Dado a hora-limite de regresso é às 18h00
    E uma reserva da Marta para o "Miradouro da Costa Norte"
    Quando a Marta desbloqueia a bicicleta às 17h20
    Então a resposta tem o estado 422
    E a regra violada é "BR5"

  @BR5 @TEST_SCRUM-457
  Cenário: Uma reserva feita depois de a Helena mudar a hora-limite usa a nova hora
    Dado a hora-limite de regresso é às 18h00
    E a Helena muda a hora-limite de regresso para as 19h00
    E uma reserva da Marta para o "Miradouro da Costa Norte", feita depois da alteração
    Quando a Marta desbloqueia a bicicleta às 18h05
    Então a resposta tem o estado 201

  @BR5 @TEST_SCRUM-461
  Cenário: Uma reserva feita antes de a Helena mudar a hora-limite mantém a hora antiga
    Dado a hora-limite de regresso é às 18h00
    E uma reserva da Marta para o "Miradouro da Costa Norte", feita antes da alteração
    E a Helena muda a hora-limite de regresso para as 19h00
    Quando a Marta desbloqueia a bicicleta às 18h05
    Então a resposta tem o estado 422
    E a regra violada é "BR5"
