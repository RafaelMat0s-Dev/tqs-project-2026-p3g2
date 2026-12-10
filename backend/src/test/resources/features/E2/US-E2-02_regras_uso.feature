# language: pt
@REQ_SCRUM-39 @US-E2-02 @E2 @BR11 @BR12 @BR14 @wip
Funcionalidade: Regras de uso editáveis e versionadas
  Como gestora do cliente
  Quero alterar as regras de uso sem nova instalação
  Para as adaptar à época e à procura

  Cenário: Alterar a duração máxima só se aplica às reservas criadas depois
    Dado a Helena autenticada como "gestora do cliente"
    E que existe uma reserva confirmada com a duração máxima de 240 min
    Quando a Helena muda a duração máxima para 180 min
    Então a resposta tem o estado 201
    E essa reserva mantém os 240 min de duração
    E as reservas criadas depois usam os 180 min de duração

  Cenário: Duração máxima fora do intervalo permitido é recusada com BR11
    Dado a Helena autenticada como "gestora do cliente"
    Quando a Helena muda a duração máxima para 500 min
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR11"

  Cenário: Reduzir a lotação de um hub abaixo das bicicletas estacionadas é recusado com BR12
    Dado a Helena autenticada como "gestora do cliente"
    E um hub com 10 bicicletas estacionadas
    Quando a Helena reduz a lotação desse hub para 8 docas
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "BR12"

  Cenário: O histórico de versões mostra a data, o autor e os valores alterados
    Dado a Helena autenticada como "gestora do cliente"
    E que foram feitas três alterações às regras de uso em novembro
    Quando a Helena consulta o histórico de versões do contrato
    Então a resposta tem o estado 200
    E vê cada versão com a data, o autor e os valores alterados
