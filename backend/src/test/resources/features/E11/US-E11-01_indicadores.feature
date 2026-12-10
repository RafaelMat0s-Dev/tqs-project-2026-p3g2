# language: pt
@REQ_SCRUM-42 @US-E11-01 @E11
Funcionalidade: Indicadores de negócio
  Como gestora do cliente
  Quero ver as utilizações por dia e os bilhetes resolvidos no prazo
  Para acompanhar o serviço sem ver dados de hóspedes

  @wip
  Cenário: A gestora vê a percentagem de bilhetes resolvidos no prazo
    Dado um mês com 19 bilhetes fechados, 18 no prazo
    E tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/business?from=2026-01-01&to=2026-01-31"
    Então a resposta tem o estado 200
    E o campo "ticketsOnTimePercent" da resposta é "94.7"

  Cenário: A gestora vê 41 utilizações por dia num mês de 31 dias com 1271 viagens
    Dado 1271 viagens iniciadas entre 2026-01-01 e 2026-01-31
    E tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/business?from=2026-01-01&to=2026-01-31"
    Então a resposta tem o estado 200
    E o campo "usesPerDay" da resposta é "41.0"
    E o campo "days" da resposta é "31"
    E o campo "uses" da resposta é "1271"

  Cenário: A resposta só tem valores agregados
    Dado 3 viagens iniciadas entre 2026-01-01 e 2026-01-31
    E tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/business?from=2026-01-01&to=2026-01-31"
    Então a resposta tem o estado 200
    E a resposta só tem as chaves agregadas "from, to, days, uses, usesPerDay, ticketsClosed, ticketsOnTime, ticketsOnTimePercent"

  Cenário: Um técnico não vê os indicadores de negócio
    Dado tenho sessão como técnico
    Quando consulto "/api/metrics/business?from=2026-01-01&to=2026-01-31"
    Então a resposta tem o estado 403

  Cenário: Um intervalo com o fim antes do início é recusado
    Dado tenho sessão como gestora do cliente
    Quando consulto "/api/metrics/business?from=2026-02-01&to=2026-01-31"
    Então a resposta tem o estado 422
