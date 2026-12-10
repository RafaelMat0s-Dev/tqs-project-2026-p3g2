# language: pt
@REQ_SCRUM-32 @US-E6-03 @E6
Funcionalidade: Reserva para um período e cancelamento
  Como hóspede
  Quero reservar uma bicicleta para mais tarde e poder cancelar
  Para organizar o dia com antecedência

  @TEST_SCRUM-396 @BR7
  Cenário: Uma reserva das 10h00 ocupa a B-17 até às 14h00 sem incluir as 14h00
    Dado que o Pedro está autenticado como hóspede
    E a bicicleta "B-17" com uma reserva da Marta para amanhã às 10h00 e duração máxima de 240 minutos
    Quando o Pedro reserva a bicicleta "B-17" para amanhã às 13h59
    Então a resposta tem o estado 409
    E o campo "rule" da resposta é "BR7"

  @TEST_SCRUM-391 @BR7
  Cenário: Outro hóspede reserva a B-17 para as 14h00 e a reserva é criada
    Dado que o Pedro está autenticado como hóspede
    E a bicicleta "B-17" com uma reserva da Marta para amanhã às 10h00 e duração máxima de 240 minutos
    Quando o Pedro reserva a bicicleta "B-17" para amanhã às 14h00
    Então a resposta tem o estado 201

  @TEST_SCRUM-392 @BR13
  Cenário: A reserva para depois da tolerância do check-out é recusada
    Dado que a Marta está autenticada como hóspede
    E que a estadia da Marta termina amanhã às 11h00
    Quando a Marta reserva a bicicleta "B-17" para amanhã às 13h30
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR13"

  @TEST_SCRUM-395 @BR13
  Cenário: No limite da tolerância do check-out a reserva é aceite
    Dado que a Marta está autenticada como hóspede
    E que a estadia da Marta termina amanhã às 11h00
    Quando a Marta reserva a bicicleta "B-17" para amanhã às 13h00
    Então a resposta tem o estado 201

  @TEST_SCRUM-398 @BR13
  Cenário: Um minuto depois da tolerância do check-out a reserva é recusada
    Dado que a Marta está autenticada como hóspede
    E que a estadia da Marta termina amanhã às 11h00
    Quando a Marta reserva a bicicleta "B-17" para amanhã às 13h01
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR13"

  @TEST_SCRUM-399 @BR9
  Cenário: A Marta cancela uma reserva confirmada que ainda não começou
    Dado que a Marta está autenticada como hóspede
    E que a Marta tem uma reserva confirmada da bicicleta "B-17" que ainda não começou
    Quando a Marta cancela a reserva
    Então a resposta tem o estado 200
    E o campo "status" da resposta é "CANCELLED"
    E a caução da reserva fica libertada

  @TEST_SCRUM-393
  Cenário: A Marta cancela dentro da janela de levantamento, antes de desbloquear
    Dado que a Marta está autenticada como hóspede
    E que a Marta tem uma reserva da bicicleta "B-17" com a janela de levantamento aberta
    Quando a Marta cancela a reserva
    Então a resposta tem o estado 200
    E o campo "status" da resposta é "CANCELLED"
    E a caução da reserva fica libertada

  @TEST_SCRUM-397
  Cenário: Depois de a viagem começar a Marta já não pode cancelar
    Dado que a Marta está autenticada como hóspede
    E que a Marta tem uma reserva da bicicleta "B-17" com a janela de levantamento aberta
    E que a Marta já desbloqueou a bicicleta
    Quando a Marta cancela a reserva
    Então a resposta tem o estado 409
    E o campo "rule" da resposta é "RESERVATION_LIFECYCLE"

  @TEST_SCRUM-394
  Cenário: A Marta não pode cancelar a reserva do Pedro
    Dado que a Marta está autenticada como hóspede
    E que o Pedro tem uma reserva confirmada da bicicleta "B-17"
    Quando a Marta cancela a reserva do Pedro
    Então a resposta tem o estado 403
