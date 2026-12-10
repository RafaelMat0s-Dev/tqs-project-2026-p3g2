# language: pt
@REQ_SCRUM-37 @US-E11-02 @E11 @SLO3 @SLO4
Funcionalidade: Métricas técnicas
  Como gestora do cliente
  Quero ver a latência, a taxa de erros e o atraso da telemetria
  Para saber se o sistema cumpre os SLO

  @TEST_SCRUM-379
  Cenário: A gestora vê o p95 da latência, a percentagem de 5xx e o atraso da telemetria
    Dado as métricas do último dia com 200 respostas de "/api", das quais 1 com erro 5xx
    E latências das respostas com p95 de 300 milissegundos
    E um atraso de telemetria de 2 segundos
    E tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/technical"
    Então a resposta tem o estado 200
    E o campo "latencyP95Millis" da resposta é "300"
    E o campo "requests" da resposta é "200"
    E o campo "serverErrorPercent" da resposta é "0.5"
    E o campo "telemetryDelayP95Seconds" da resposta é "2"

  @TEST_SCRUM-378
  Esquema do Cenário: O atraso da telemetria é assinalado só quando passa 5 segundos
    Dado um atraso de telemetria de <atraso> segundos
    E tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/technical"
    Então a resposta tem o estado 200
    E o campo "telemetryDelayAboveLimit" da resposta é "<assinalado>"

    Exemplos:
      | atraso | assinalado |
      | 5      | false      |
      | 6      | true       |

  @TEST_SCRUM-381
  Cenário: Um técnico não vê as métricas técnicas
    Dado tenho sessão como técnico
    Quando consulto "/api/metrics/technical"
    Então a resposta tem o estado 403

  @TEST_SCRUM-380
  Cenário: Sem sessão as métricas técnicas pedem autenticação
    Dado não estou autenticado
    Quando consulto "/api/metrics/technical"
    Então a resposta tem o estado 401
