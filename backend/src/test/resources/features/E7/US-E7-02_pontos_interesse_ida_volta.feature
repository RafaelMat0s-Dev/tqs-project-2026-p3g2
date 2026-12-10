# language: pt
@REQ_SCRUM-38 @US-E7-02 @E7 @BR4 @BR5 @wip
Funcionalidade: Pontos de interesse com ida e volta, e hora-limite
  Como hóspede
  Quero ir a um ponto sem hub e ter a certeza de que consigo voltar a tempo
  Para aproveitar o passeio sem riscos

  Contexto:
    Dado que a Marta está autenticada como hóspede

  Esquema do Cenário: O Miradouro da Costa Norte exige 58,2 pp para ir e voltar
    Dado o hub "Hotel Alvina Mar" tem uma bicicleta Disponível de <bateria> %
    Quando a Marta pesquisa as bicicletas do hub "Hotel Alvina Mar" com destino "Miradouro da Costa Norte"
    Então a resposta tem o estado 200
    E a bicicleta de <bateria> % <resultado> na lista

    Exemplos:
      | bateria | resultado    |
      | 58      | não aparece  |
      | 59      | aparece      |

  Esquema do Cenário: O desbloqueio para o miradouro respeita a hora-limite das 18h00
    Dado a hora-limite de regresso é às 18h00
    E uma reserva da Marta para o "Miradouro da Costa Norte" com 50 minutos de ida e volta
    Quando a Marta desbloqueia a bicicleta às <hora>
    Então a resposta tem o estado <estado>

    Exemplos:
      | hora  | estado |
      | 17h10 | 201    |
      | 17h11 | 422    |

  Cenário: O desbloqueio depois da hora-limite é recusado com a regra BR5
    Dado a hora-limite de regresso é às 18h00
    E uma reserva da Marta para o "Miradouro da Costa Norte" com 50 minutos de ida e volta
    Quando a Marta desbloqueia a bicicleta às 17h11
    Então a resposta tem o estado 422
    E a regra violada é "BR5"

  Cenário: Uma reserva feita depois de a Helena mudar a hora-limite usa a nova hora
    Dado a Helena muda a hora-limite de regresso para as 19h00
    E uma reserva da Marta, feita depois da alteração, para o "Miradouro da Costa Norte" com 50 minutos de ida e volta
    Quando a Marta desbloqueia a bicicleta às 18h05
    Então a resposta tem o estado 201
