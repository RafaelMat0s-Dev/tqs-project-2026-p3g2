# language: pt
@REQ_SCRUM-31 @US-E8-02 @E8 @wip
Funcionalidade: Devolução e hub alternativo
  Como hóspede
  Quero devolver a bicicleta em qualquer hub com doca livre e ver o encargo
  Para terminar a viagem sem surpresas

  @BR10
  Cenário: A Marta devolve no Hotel Alvina Mar ao fim de 30 min 00 s e paga 2,50 €
    Dado que o Hotel Alvina Mar está registado como hub com 12 docas e 3 bicicletas
    E que a Marta está em viagem há 30 min 00 s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a viagem termina com o encargo de "2,50 €"
    E a bicicleta fica Disponível no hub "Hotel Alvina Mar"

  @BR12
  Cenário: A Praia da Ribeira está cheia e é proposto o hub de São Brás, a 650 m
    Dado que a Praia da Ribeira é um hub sem docas livres
    E que São Brás é um hub com docas livres a 650 m da Praia da Ribeira
    E que o Duarte está em viagem
    Quando o Duarte devolve a bicicleta no hub "Praia da Ribeira"
    Então a resposta tem o estado 422
    E a regra violada é "BR12"
    E é proposto o hub "São Brás" a 650 m

  @BR12
  Cenário: Um hub cheio sem alternativa até 1000 m recusa a devolução e indica o contacto do operador
    Dado que a Praia da Ribeira é um hub sem docas livres
    E que não há outro hub com docas livres até 1000 m da Praia da Ribeira
    E que a Marta está em viagem
    Quando a Marta devolve a bicicleta no hub "Praia da Ribeira"
    Então a resposta tem o estado 422
    E a regra violada é "BR12"
    E não é proposto nenhum hub
    E é indicado o contacto do operador

  @BR12
  Cenário: Duas devoluções ao mesmo tempo no último lugar livre: uma é aceite e a outra é recusada
    Dado que o Hotel Alvina Mar está registado como hub com 4 docas e 3 bicicletas
    E que a Marta e o Pedro estão em viagem
    Quando a Marta e o Pedro devolvem as bicicletas no hub "Hotel Alvina Mar" ao mesmo tempo
    Então uma das devoluções é aceite
    E a outra é recusada com a regra "BR12"
