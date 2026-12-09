# language: pt
@REQ_SCRUM-44 @US-E12-01 @E12
Funcionalidade: Feed GBFS v3.0 público
  Como programador de uma aplicação de turismo
  Quero ler o estado da rede num formato aberto
  Para mostrar os hubs e a disponibilidade na minha aplicação

  @TEST_SCRUM-387
  Cenário: A descoberta do feed é pública e lista o sistema, os hubs e o seu estado
    Quando consulto "/gbfs/v3/gbfs.json"
    Então a resposta tem o estado 200
    E o feed anuncia "system_information", "station_information" e "station_status"

  @TEST_SCRUM-389
  Cenário: Um hub com 12 docas e 9 bicicletas estacionadas tem 3 docas livres
    Dado um hub do feed com 12 docas e 9 bicicletas estacionadas
    Quando consulto "/gbfs/v3/station_status.json"
    Então a resposta tem o estado 200
    E esse hub tem 3 docas livres no feed

  @TEST_SCRUM-388
  Cenário: Cada feed é válido segundo o esquema oficial GBFS v3.0
    Dado um hub do feed com 12 docas e 9 bicicletas estacionadas
    Quando leio todos os feeds anunciados
    Então cada feed é válido segundo o esquema oficial

  @TEST_SCRUM-386
  Cenário: O feed não tem dados de hóspedes nem preços
    Dado que a Marta está autenticada como hóspede
    E um hub do feed com 12 docas e 9 bicicletas estacionadas
    Quando leio todos os feeds anunciados
    Então nenhum feed contém dados de hóspedes nem preços
    E os feeds só têm os campos da rede
