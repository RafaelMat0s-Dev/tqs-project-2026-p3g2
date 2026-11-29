# language: pt
@REQ_SCRUM-41 @US-E4-02 @E4 @BR1
Funcionalidade: Painel da frota
  Como coordenador de operações
  Quero ver a frota num só ecrã
  Para decidir o que carregar e o que reparar primeiro

  @wip
  Cenário: O Rui vê o estado, a bateria e o hub de cada bicicleta
    Dado 60 bicicletas distribuídas por 6 hubs
    E o Rui autenticado como "operador"
    Quando consulto "/api/vehicles"
    Então a resposta tem o estado 200
    E cada uma das 60 bicicletas aparece com o seu estado, a sua bateria e o seu hub

  @wip
  Cenário: O filtro de bateria baixa mostra só a bicicleta abaixo do mínimo da BR1
    Dado que o mínimo de bateria para reservar vem do contrato em vigor
    E bicicletas com 24 % e 25 % de bateria
    E o Rui autenticado como "operador"
    Quando o Rui filtra a frota por bateria baixa
    Então a resposta tem o estado 200
    E das bicicletas com 24 % e 25 % só vê a de 24 %

  @wip
  Cenário: O limiar de bateria baixa do painel é o mínimo do contrato em vigor
    Dado a Nídia autenticada como "técnica"
    Quando consulto "/api/vehicles/low-battery-threshold"
    Então a resposta tem o estado 200
    E o limiar de bateria baixa é o mínimo de bateria do contrato em vigor

  @wip @bloqueado
  Cenário: Os bilhetes abertos aparecem ordenados por prazo e o atrasado fica destacado
    Dado três bilhetes abertos, um deles fora do prazo
    Quando o Rui abre a lista de bilhetes
    Então os bilhetes estão ordenados por prazo
    E o bilhete fora do prazo aparece destacado

  @wip
  Cenário: A Helena não abre o painel da frota
    Dado a Helena autenticada como "gestora do cliente"
    Quando consulto "/api/vehicles"
    Então a resposta tem o estado 403
