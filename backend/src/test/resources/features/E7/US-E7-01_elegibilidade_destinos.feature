# language: pt
@REQ_SCRUM-34 @US-E7-01 @E7 @BR2 @BR3
Funcionalidade: Elegibilidade das bicicletas para destinos com hub
  Como hóspede
  Quero ver só as bicicletas com carga para chegar ao meu destino
  Para não ficar sem bateria pelo caminho

  Contexto:
    Dado que o Duarte está autenticado como hóspede
    E que o Hotel Alvina Mar e a Praia da Ribeira estão registados como locais

  Cenário: Com 14,1 pp até à Praia da Ribeira, 29 % não chega e 30 % chega
    Dado o troço do "Hotel Alvina Mar" para a "Praia da Ribeira" com 7000 m de distância, 60 m de subida e 10 m de descida
    E o hub "Hotel Alvina Mar" com bicicletas Disponíveis de 29 % e de 30 %
    Quando o Duarte pesquisa as bicicletas do hub "Hotel Alvina Mar" com destino "Praia da Ribeira"
    Então a resposta tem o estado 200
    E só vê a bicicleta de 30 %

  Cenário: Um destino sem troço dá uma lista vazia e indica que não há percurso conhecido
    Dado o hub "Hotel Alvina Mar" com uma bicicleta Disponível com 100 % de bateria
    Quando o Duarte pesquisa as bicicletas do hub "Hotel Alvina Mar" com destino "São Brás"
    Então a resposta tem o estado 200
    E a lista tem 0 bicicletas
    Quando o Duarte consulta o percurso do hub "Hotel Alvina Mar" para o destino "São Brás"
    Então a resposta tem o estado 200
    E o campo "known" da resposta é "false"

  Cenário: Um troço que consome 14,06 pp fica em 14,1 pp
    Dado o troço do "Hotel Alvina Mar" para a "Praia da Ribeira" com 7053 m de distância, 58 m de subida e 0 m de descida
    Quando o Duarte consulta o percurso do hub "Hotel Alvina Mar" para o destino "Praia da Ribeira"
    Então a resposta tem o estado 200
    E o consumo do percurso é de 14,1 pp
