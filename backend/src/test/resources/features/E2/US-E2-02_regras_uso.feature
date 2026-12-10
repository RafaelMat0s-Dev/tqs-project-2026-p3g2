# language: pt
@REQ_SCRUM-39 @US-E2-02 @E2
Funcionalidade: Regras de uso editáveis e versionadas
  Como gestora do cliente
  Quero alterar as regras de uso sem nova instalação
  Para as adaptar à época e à procura

  @BR11
  Cenário: Alterar a duração máxima só se aplica às reservas criadas depois
    Dado a Helena autenticada como "gestora do cliente"
    E que existe uma reserva confirmada com a duração máxima de 240 min
    Quando a Helena muda a duração máxima para 180 min
    Então a resposta tem o estado 201
    E essa reserva mantém os 240 min de duração
    E as reservas criadas depois usam os 180 min de duração

  @BR11
  Esquema do Cenário: A duração máxima da reserva respeita as fronteiras da BR11
    Dado a Helena autenticada como "gestora do cliente"
    Quando a Helena muda a duração máxima para <duracao> min
    Então a resposta tem o estado <estado>
    E a regra violada é "<regra>"

    Exemplos:
      | duracao | estado | regra   |
      | 29      | 422    | BR11    |
      | 30      | 201    | nenhuma |
      | 480     | 201    | nenhuma |
      | 481     | 422    | BR11    |
      | 500     | 422    | BR11    |

  @BR14
  Esquema do Cenário: As idades mínima e adulta respeitam as fronteiras da BR14
    Dado a Helena autenticada como "gestora do cliente"
    Quando a Helena define a idade mínima para <minima> anos e a idade adulta para <adulta> anos
    Então a resposta tem o estado <estado>
    E a regra violada é "<regra>"

    Exemplos:
      | minima | adulta | estado | regra   |
      | 16     | 18     | 201    | nenhuma |
      | 18     | 18     | 201    | nenhuma |
      | 18     | 17     | 422    | BR14    |

  @BR12
  Esquema do Cenário: A lotação de um hub não pode descer abaixo das bicicletas estacionadas
    Dado a Helena autenticada como "gestora do cliente"
    E um hub com 10 bicicletas estacionadas
    Quando a Helena reduz a lotação desse hub para <docas> docas
    Então a resposta tem o estado <estado>
    E a regra violada é "<regra>"

    Exemplos:
      | docas | estado | regra   |
      | 10    | 200    | nenhuma |
      | 9     | 422    | BR12    |
      | 8     | 422    | BR12    |

  @BR11 @BR14
  Cenário: O histórico de versões mostra a data, o autor e os valores alterados
    Dado a Helena autenticada como "gestora do cliente"
    E que a Helena registou as seguintes alterações às regras de uso:
      | data                 | duracaoMaxima | idadeMinima | idadeAdulta |
      | 2026-11-05T10:00:00Z | 180           | 16          | 18          |
      | 2026-11-12T10:00:00Z | 180           | 15          | 18          |
      | 2026-11-20T10:00:00Z | 210           | 15          | 19          |
    Quando a Helena consulta o histórico de versões do contrato
    Então a resposta tem o estado 200
    E o histórico mostra as seguintes versões publicadas pela Helena:
      | data                 | campo              | anterior | novo |
      | 2026-11-05T10:00:00Z | maxDurationMinutes | 240      | 180  |
      | 2026-11-12T10:00:00Z | minimumAge         | 16       | 15   |
      | 2026-11-20T10:00:00Z | maxDurationMinutes | 180      | 210  |
      | 2026-11-20T10:00:00Z | adultAge           | 18       | 19   |

  Cenário: Quem não é gestora do cliente recebe 403 ao tentar alterar as regras ou a lotação
    Dado um hub com 10 bicicletas estacionadas
    E o Rui autenticado como "operador"
    Quando o Rui tenta mudar a duração máxima para 180 min
    Então a resposta tem o estado 403
    Quando o Rui tenta reduzir a lotação desse hub para 10 docas
    Então a resposta tem o estado 403
