# language: pt
@REQ_SCRUM-47 @US-E7-03 @E7 @BR4
Funcionalidade: Aviso de carga em viagem
  Como hóspede
  Quero ser avisada se a carga deixar de chegar para o regresso
  Para decidir voltar a tempo

  Contexto:
    Dado que a rede tem o Hotel Alvina Mar, a Praia da Ribeira e o Miradouro da Costa Norte com os seus troços
    E que a Marta está autenticada como hóspede

  Cenário: Uma leitura de 24 % a caminho do miradouro mostra o aviso em menos de 5 segundos
    Dado uma viagem da Marta do Hotel Alvina Mar para o Miradouro da Costa Norte
    Quando a bicicleta envia uma leitura de 24 % de bateria
    Então o aviso de carga aparece em menos de 5 segundos
    E a carga exigida para o regresso é de 24,3 %

  Cenário: Com 25 % não há aviso
    Dado uma viagem da Marta do Hotel Alvina Mar para o Miradouro da Costa Norte
    Quando a bicicleta envia uma leitura de 25 % de bateria
    Então a viagem não tem aviso de carga

  Cenário: O aviso não se repete com leituras de 20 % e de 18 %
    Dado uma viagem da Marta do Hotel Alvina Mar para o Miradouro da Costa Norte
    E a bicicleta enviou uma leitura de 24 % de bateria
    Quando a bicicleta envia uma leitura de 20 % de bateria
    E a bicicleta envia uma leitura de 18 % de bateria
    Então a viagem tem um só aviso de carga, o da leitura de 24 %

  Cenário: Numa viagem para a Praia da Ribeira, que tem hub, uma leitura de 5 % não dá aviso
    Dado uma viagem da Marta do Hotel Alvina Mar para a Praia da Ribeira
    Quando a bicicleta envia uma leitura de 5 % de bateria
    Então a viagem não tem aviso de carga

  Cenário: Uma leitura de 5 % com a bicicleta trancada não dá aviso
    Dado uma viagem da Marta do Hotel Alvina Mar para o Miradouro da Costa Norte
    Quando a bicicleta trancada envia uma leitura de 5 % de bateria
    Então a viagem não tem aviso de carga

  Cenário: Numa viagem sem destino não há aviso de regresso
    Dado uma viagem da Marta do Hotel Alvina Mar sem destino
    Quando a bicicleta envia uma leitura de 5 % de bateria
    Então a viagem não tem aviso de carga

  Cenário: O Pedro não vê a viagem da Marta (404)
    Dado uma viagem da Marta do Hotel Alvina Mar para o Miradouro da Costa Norte
    E que o Pedro está autenticado como hóspede
    Quando o Pedro consulta a viagem da Marta
    Então a resposta tem o estado 404
