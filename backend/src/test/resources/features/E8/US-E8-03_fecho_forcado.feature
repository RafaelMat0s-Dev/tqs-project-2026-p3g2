# language: pt
@REQ_SCRUM-46 @US-E8-03 @E8 @wip
Funcionalidade: Fecho forçado e manutenção no fim da viagem
  Como coordenador de operações
  Quero fechar viagens abandonadas
  Para libertar a bicicleta e cobrar o que é devido sem mexer na base de dados

  Contexto:
    Dado que a versão 1 do contrato tem desbloqueio de "1,00 €", "0,05 €" por minuto iniciado e caução de "25,00 €"
    E que a versão 1 do contrato tem duração máxima de 240 min e sobretaxa de "0,10 €" por minuto após 5 min de tolerância, com limite de "25,00 €"
    E que o hub "Hotel Alvina Mar" tem 30 docas e 3 bicicletas

  @BR9 @BR10 @BR11
  Esquema do Cenário: O Rui fecha uma viagem abandonada e o encargo conta até ao instante do fecho
    Dado que a Marta está em viagem há <minutos> min <segundos> s
    Quando o Rui faz o fecho forçado da viagem da Marta
    Então a resposta tem o estado 200
    E a viagem da Marta fica "Encerrada"
    E a viagem termina com o encargo de "<encargo>"

    Exemplos:
      | minutos | segundos | encargo |
      | 600     | 00       | 56,00 € |
      | 30      | 01       | 2,55 €  |

  @BR16
  Cenário: Uma bicicleta com um bilhete aberto passa a Manutenção quando a viagem termina
    Dado que a Marta está em viagem há 30 min 00 s
    E que a bicicleta da Marta tem um bilhete aberto
    Quando a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Então a resposta tem o estado 200
    E a bicicleta da Marta fica "Manutenção" no hub "Hotel Alvina Mar"

  @BR16
  Cenário: Uma bicicleta com um bilhete aberto passa a Manutenção depois do fecho forçado
    Dado que a Marta está em viagem há 600 min 00 s
    E que a bicicleta da Marta tem um bilhete aberto
    Quando o Rui faz o fecho forçado da viagem da Marta
    Então a resposta tem o estado 200
    E a bicicleta da Marta fica "Manutenção"

  @BR16
  Cenário: Sem bilhete aberto a bicicleta fica Disponível depois do fecho forçado
    Dado que a Marta está em viagem há 600 min 00 s
    Quando o Rui faz o fecho forçado da viagem da Marta
    Então a resposta tem o estado 200
    E a bicicleta da Marta fica "Disponível"

  Cenário: Fechar à força uma viagem que já terminou é recusado
    Dado que a Marta está em viagem há 30 min 00 s
    E a Marta devolve a bicicleta no hub "Hotel Alvina Mar"
    Quando o Rui faz o fecho forçado da viagem da Marta
    Então a resposta tem o estado 409

  Cenário: A Marta não pode fazer o fecho forçado da sua viagem
    Dado que a Marta está em viagem há 10 min 00 s
    Quando a Marta tenta fazer o fecho forçado da sua viagem
    Então a resposta tem o estado 403
    E a viagem da Marta continua em curso
