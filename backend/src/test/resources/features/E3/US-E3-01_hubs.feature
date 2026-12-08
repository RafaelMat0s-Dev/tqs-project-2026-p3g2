# language: pt
@REQ_SCRUM-22 @US-E3-01 @E3 @BR12
Funcionalidade: Hubs e pontos de interesse
  Como operador
  Quero registar hubs e pontos de interesse com a sua localização
  Para que o sistema saiba onde se levantam e devolvem bicicletas

  @TEST_SCRUM-285
  Esquema do Cenário: O número de docas de um hub respeita as fronteiras da BR12
    Dado que o Rui está autenticado como operador
    Quando o Rui cria um hub com <docas> docas
    Então a resposta tem o estado <estado>
    E a regra violada é "<regra>"

    Exemplos:
      | docas | estado | regra   |
      | 3     | 422    | BR12    |
      | 4     | 201    | nenhuma |
      | 40    | 201    | nenhuma |
      | 41    | 422    | BR12    |

  @TEST_SCRUM-284
  Esquema do Cenário: A base de dados também recusa um hub fora do intervalo de docas
    Quando é inserido na base de dados um hub com <docas> docas
    Então a inserção é recusada pela restrição de 4 a 40 docas

    Exemplos:
      | docas |
      | 3     |
      | 41    |

  @TEST_SCRUM-282
  Cenário: O Miradouro da Costa Norte aparece como destino e não como local de devolução
    Dado o Miradouro da Costa Norte registado como ponto de interesse
    E que o Hotel Alvina Mar está registado como hub
    Quando um hóspede autenticado consulta "/api/locations"
    Então a resposta tem o estado 200
    E o local "Miradouro da Costa Norte" é um destino
    E o local "Miradouro da Costa Norte" não é um local de devolução

  @TEST_SCRUM-283
  Cenário: Um hóspede vê os hubs com as docas livres e os pontos de interesse
    Dado que o Hotel Alvina Mar está registado como hub com 12 docas e 5 bicicletas
    E o Miradouro da Costa Norte registado como ponto de interesse
    Quando um hóspede autenticado consulta "/api/locations"
    Então a resposta tem o estado 200
    E o hub "Hotel Alvina Mar" tem 7 docas livres
    E o local "Miradouro da Costa Norte" está na lista

  @TEST_SCRUM-286
  Cenário: A lista de locais não traz dados de outros hóspedes
    Dado que o Hotel Alvina Mar está registado como hub
    Quando um hóspede autenticado consulta "/api/locations"
    Então a resposta tem o estado 200
    E a resposta não contém dados de outros hóspedes
