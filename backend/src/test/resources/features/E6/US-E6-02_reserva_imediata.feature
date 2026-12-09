# language: pt
@REQ_SCRUM-28 @US-E6-02 @E6
Funcionalidade: Reserva imediata
  Como hóspede
  Quero reservar de imediato uma bicicleta elegível
  Para a ter garantida enquanto vou ao hub

  @TEST_SCRUM-373 @BR6 @BR9
  Cenário: A Marta reserva a B-17 e a caução fica pré-autorizada
    Dado que a Marta está autenticada como hóspede
    E a bicicleta "B-17" Disponível com 25 % de bateria no hub "Hotel Alvina Mar"
    Quando a Marta reserva a bicicleta "B-17"
    Então a resposta tem o estado 201
    E a caução de 25 € da Marta fica pré-autorizada
    E a bicicleta "B-17" passa a "Reservada"
    E a reserva expira 15 minutos depois do início

  @TEST_SCRUM-376 @BR8
  Cenário: A Marta não pode ter duas reservas ativas
    Dado que a Marta está autenticada como hóspede
    E a bicicleta "B-17" Disponível com 80 % de bateria no hub "Hotel Alvina Mar"
    E a Marta já tem uma reserva confirmada
    Quando a Marta reserva a bicicleta "B-17"
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR8"

  @TEST_SCRUM-372 @BR14
  Esquema do Cenário: A idade mínima para reservar conta-se à data da reserva
    Dado um hóspede com <idade> <autorizacao>
    E a bicicleta "B-17" Disponível com 80 % de bateria no hub "Hotel Alvina Mar"
    Quando esse hóspede reserva a bicicleta "B-17"
    Então a resposta tem o estado <estado>
    E a resposta tem a regra "<regra>"

    Exemplos:
      | idade              | autorizacao                                   | estado | regra |
      | 15 anos e 364 dias | sem autorização de um adulto da mesma estadia | 422    | BR14  |
      | 16 anos            | com autorização de um adulto da mesma estadia | 201    |       |
      | 16 anos            | sem autorização de um adulto da mesma estadia | 422    | BR14  |
      | 18 anos            | sem autorização de um adulto da mesma estadia | 201    |       |

  @TEST_SCRUM-375 @BR9
  Cenário: Um cartão que recusa a pré-autorização não deixa reserva
    Dado que a Marta está autenticada como hóspede
    E a bicicleta "B-17" Disponível com 80 % de bateria no hub "Hotel Alvina Mar"
    Quando a Marta reserva a bicicleta "B-17" com um cartão que recusa a pré-autorização
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR9"
    E a Marta não tem nenhuma reserva registada
    E a bicicleta "B-17" continua "Disponível"

  @TEST_SCRUM-374 @BR7 @SLO5
  Cenário: Vinte hóspedes reservam a B-17 ao mesmo tempo
    Dado a bicicleta "B-17" Disponível com 80 % de bateria no hub "Hotel Alvina Mar"
    E 20 hóspedes com estadia ativa
    Quando os 20 hóspedes reservam a bicicleta "B-17" ao mesmo tempo
    Então exatamente 1 pedido recebe o estado 201
    E os outros 19 pedidos recebem o estado 409 com a regra "BR7"
