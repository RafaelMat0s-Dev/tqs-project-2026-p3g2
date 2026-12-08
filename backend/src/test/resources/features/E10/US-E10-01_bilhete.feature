# language: pt
@REQ_SCRUM-33 @US-E10-01 @E10
Funcionalidade: Abrir bilhete de manutenção
  Como coordenador de operações
  Quero abrir um bilhete com a severidade da avaria
  Para que a bicicleta saia de serviço e a reparação tenha prazo

  Contexto:
    Dado estou autenticado como coordenador

  @TEST_SCRUM-362 @BR15 @wip
  Esquema do Cenário: O prazo de um bilhete crítico conta só as horas de operação
    Dado a bicicleta "B-17" disponível
    Quando o Rui abre um bilhete "crítico" para a "B-17" às "<abertura>"
    Então a resposta tem o estado 201
    E o prazo do bilhete termina às "<prazo>" do dia seguinte

    Exemplos:
      | abertura | prazo |
      | 19h00    | 11h00 |
      | 22h00    | 12h00 |

  # Fica @wip até o #41 (caução) estar na main: a reserva e a caução chegam na fase 2 deste PR.
  @TEST_SCRUM-363 @BR16 @wip
  Cenário: Um bilhete cancela a reserva confirmada e liberta a caução
    Dado a "B-17" com uma reserva confirmada da Marta para as 9h00
    Quando o Rui abre um bilhete "normal" para a "B-17" às "7h40"
    Então a reserva da Marta é cancelada
    E a caução da Marta é libertada
    E o estado da bicicleta "B-17" é "Manutenção"

  @TEST_SCRUM-364 @BR16 @wip
  Cenário: Uma bicicleta em uso só entra em manutenção quando a viagem termina
    Dado a bicicleta "B-17" em uso
    Quando o Rui abre um bilhete "crítico" para a "B-17" às "10h00"
    Então o estado da bicicleta "B-17" é "Em uso"
    Quando a viagem da "B-17" termina
    Então o estado da bicicleta "B-17" é "Manutenção"

  @TEST_SCRUM-365 @BR15 @wip
  Cenário: A lista mostra os bilhetes por prazo e destaca o que está fora do prazo
    Dado o Rui abriu um bilhete "planeado" para a "B-21" às "8h00"
    E o Rui abriu um bilhete "crítico" para a "B-22" às "8h00"
    E o Rui abriu um bilhete "normal" para a "B-23" às "9h00"
    Quando o Rui consulta a lista de bilhetes às "13h00"
    Então os bilhetes aparecem pela ordem "B-22, B-23, B-21"
    E só o bilhete da "B-22" aparece fora do prazo

  @TEST_SCRUM-366 @BR16 @wip
  Cenário: Não se abre um segundo bilhete para a mesma bicicleta
    Dado o Rui abriu um bilhete "normal" para a "B-17" às "10h00"
    Quando o Rui abre um bilhete "crítico" para a "B-17" às "10h30"
    Então a resposta tem o estado 409
