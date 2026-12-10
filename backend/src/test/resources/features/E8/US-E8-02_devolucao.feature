# language: pt
@REQ_SCRUM-31 @US-E8-02 @E8
Funcionalidade: Devolução e hub alternativo
  Como hóspede
  Quero devolver a bicicleta em qualquer hub com doca livre e ver o encargo
  Para terminar a viagem sem surpresas

  @BR10
  Cenário: A Marta devolve no Hotel Alvina Mar ao fim de 30 min 00 s e o encargo é de 2,50 €
    Dado que o hub "Hotel Alvina Mar" tem 12 docas e 3 bicicletas
    E que a Marta está em viagem há 30 min 00 s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a viagem termina com o encargo de "2,50 €"
    E a bicicleta da Marta fica "Disponível" no hub "Hotel Alvina Mar"

  @BR12
  Cenário: A Praia da Ribeira está cheia e é proposto o hub de São Brás, a 650 m
    Dado que o hub "Praia da Ribeira" tem 12 docas e 12 bicicletas
    E que o hub "São Brás" tem 12 docas e 9 bicicletas e fica a 650 m do hub "Praia da Ribeira"
    E que o Duarte está em viagem há 35 min 00 s
    Quando o Duarte devolve a bicicleta no hub "Praia da Ribeira"
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR12"
    E é proposto o hub "São Brás" a 650 m
    E a viagem do Duarte continua em curso

  @BR12
  Cenário: Um hub cheio sem outro hub com docas livres até 1000 m recusa a devolução e indica o contacto do operador
    Dado que o hub "Praia da Ribeira" tem 12 docas e 12 bicicletas
    E que o único outro hub com docas livres fica a 1001 m do hub "Praia da Ribeira"
    E que a Marta está em viagem há 10 min 00 s
    Quando a Marta devolve a bicicleta no hub "Praia da Ribeira"
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR12"
    E não é proposto nenhum hub
    E é indicado o contacto do operador "operacoes@marazul.test"
    E a viagem da Marta continua em curso

  @BR12
  Cenário: Um hub com docas livres a exatamente 1000 m ainda é proposto como alternativa
    Dado que o hub "Praia da Ribeira" tem 12 docas e 12 bicicletas
    E que o único outro hub com docas livres fica a 1000 m do hub "Praia da Ribeira"
    E que a Marta está em viagem há 10 min 00 s
    Quando a Marta devolve a bicicleta no hub "Praia da Ribeira"
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR12"
    E é proposto o hub "Hub do Farol" a 1000 m
    E a viagem da Marta continua em curso

  @BR12
  Cenário: Duas devoluções ao mesmo tempo na única doca livre: uma é aceite e a outra é recusada
    Dado que o hub "Hotel Alvina Mar" tem 4 docas e 3 bicicletas
    E que a Marta e o Pedro estão em viagem há 20 min 00 s
    Quando a Marta e o Pedro devolvem as bicicletas no hub "Hotel Alvina Mar" ao mesmo tempo
    Então uma das devoluções é aceite
    E a outra é recusada com a regra "BR12"
    E o hub "Hotel Alvina Mar" fica com as 4 docas ocupadas

  @BR10
  Cenário: Devolver duas vezes a mesma viagem é recusado e só ocupa uma doca
    Dado que o hub "Hotel Alvina Mar" tem 12 docas e 3 bicicletas
    E que a Marta está em viagem há 30 min 00 s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    E a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 409
    E o hub "Hotel Alvina Mar" fica com as 4 docas ocupadas

  @BR10
  Cenário: Sem sessão de hóspede a devolução é recusada
    Dado que o hub "Hotel Alvina Mar" tem 12 docas e 3 bicicletas
    E que a Marta está em viagem há 10 min 00 s
    Quando um visitante sem sessão devolve a bicicleta da Marta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 401
    E a viagem da Marta continua em curso
