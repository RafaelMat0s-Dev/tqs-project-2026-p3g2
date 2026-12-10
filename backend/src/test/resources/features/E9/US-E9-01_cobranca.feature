# language: pt
@REQ_SCRUM-35 @US-E9-01 @E9
Funcionalidade: Cobrança da viagem
  Como hóspede
  Quero que o encargo seja calculado e cobrado da caução no fim da viagem
  Para pagar só o que usei

  Contexto:
    Dado que a versão 1 do contrato tem desbloqueio de "1,00 €", "0,05 €" por minuto iniciado e caução de "25,00 €"
    E que a versão 1 do contrato tem duração máxima de 240 min e sobretaxa de "0,10 €" por minuto após 5 min de tolerância, com limite de "25,00 €"
    E que o hub "Hotel Alvina Mar" tem 30 docas e 3 bicicletas

  @BR9 @BR10
  Esquema do Cenário: O encargo conta cada minuto iniciado, é capturado da caução e o resto da caução é libertado
    Dado que a Marta está em viagem há <minutos> min <segundos> s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a viagem termina com o encargo de "<encargo>"
    E são capturados "<encargo>" da caução da Marta
    E são libertados "<libertado>" da caução da Marta
    E não é cobrado nada à parte à Marta

    Exemplos:
      | minutos | segundos | encargo | libertado |
      | 30      | 00       | 2,50 €  | 22,50 €   |
      | 30      | 01       | 2,55 €  | 22,45 €   |

  @BR11
  Esquema do Cenário: A sobretaxa começa depois da tolerância e para no limite
    Dado que a Marta está em viagem há <minutos> min 00 s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a sobretaxa da viagem é de "<sobretaxa>"
    E a viagem termina com o encargo de "<encargo>"

    Exemplos:
      | minutos | sobretaxa | encargo |
      | 245     | 0,00 €    | 13,25 € |
      | 246     | 0,10 €    | 13,40 € |
      | 494     | 24,90 €   | 50,60 € |
      | 495     | 25,00 €   | 50,75 € |
      | 496     | 25,00 €   | 50,80 € |
      | 600     | 25,00 €   | 56,00 € |

  @BR9 @BR10 @BR11
  Cenário: Um encargo de 56,00 € captura os 25,00 € da caução e cobra 31,00 € à parte
    Dado que o Duarte está em viagem há 600 min 00 s
    Quando o Duarte devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a viagem termina com o encargo de "56,00 €"
    E são capturados "25,00 €" da caução do Duarte
    E são libertados "0,00 €" da caução do Duarte
    E são cobrados "31,00 €" à parte ao Duarte
    E o Duarte não tem nada pendente no histórico de encargos

  @BR9
  Cenário: A cobrança à parte é recusada, a devolução é aceite e os 31,00 € ficam pendentes
    Dado que o cartão do Duarte recusa as cobranças à parte
    E que o Duarte está em viagem há 600 min 00 s
    Quando o Duarte devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a bicicleta do Duarte fica "Disponível" no hub "Hotel Alvina Mar"
    E são capturados "25,00 €" da caução do Duarte
    E ficam pendentes "31,00 €" no histórico de encargos do Duarte

  @BR9
  Cenário: Com o serviço de pagamentos em baixo a devolução é aceite e a liquidação é tentada de novo sem cobrar duas vezes
    Dado que o serviço de pagamentos está em baixo
    E que o Duarte está em viagem há 600 min 00 s
    Quando o Duarte devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a bicicleta do Duarte fica "Disponível" no hub "Hotel Alvina Mar"
    E a liquidação da caução do Duarte fica a ser tentada de novo
    Quando o serviço de pagamentos volta e a liquidação é tentada de novo
    Então a viagem do Duarte fica com "25,00 €" capturados da caução e "31,00 €" cobrados à parte, uma só vez
    E o Duarte não tem nada pendente no histórico de encargos

  @BR9 @BR10
  Cenário: Devolver duas vezes a mesma viagem é recusado e a caução só é capturada uma vez
    Dado que a Marta está em viagem há 30 min 00 s
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    E a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 409
    E a caução da Marta foi capturada uma só vez por "2,50 €"

  @BR9
  Cenário: Sem sessão de hóspede o histórico de encargos é recusado
    Quando um visitante sem sessão consulta o histórico de encargos
    Então a resposta tem o estado 401
