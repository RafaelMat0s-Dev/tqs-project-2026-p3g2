# language: pt
@REQ_SCRUM-24 @US-E1-02 @E1 @wip
Funcionalidade: Importação de estadias e ocupantes
  Como administradora
  Quero importar as estadias e os ocupantes em JSON
  Para que cada hóspede receba o seu código pessoal sem criar conta

  Cenário: Importação de um ficheiro com 37 estadias
    Dado o ficheiro de estadias "estadias-37.json"
    Quando a Sofia importa o ficheiro
    Então a importação tem o estado 200
    E a importação indica 37 estadias criadas e 0 atualizadas
    E cada ocupante do ficheiro recebe um código pessoal único

  Cenário: Reimportação de uma estadia com outro check-out
    Dado que a Sofia já importou o ficheiro "estadias-37.json"
    E o ficheiro de estadias "estadias-reimportacao.json", com outro check-out na estadia "MAR-2026-0001"
    Quando a Sofia importa o ficheiro
    Então a importação tem o estado 200
    E a importação indica 0 estadias criadas e 4 atualizadas
    E a estadia "MAR-2026-0001" tem o check-out "2026-12-08T11:00:00Z"
    E existe uma só estadia com a referência "MAR-2026-0001"

  Cenário: Ficheiro com uma estadia com o check-out antes do check-in
    Dado o ficheiro de estadias "estadias-checkout-antes-checkin.json"
    Quando a Sofia importa o ficheiro
    Então a importação tem o estado 422
    E o erro indica a estadia "MAR-2026-0003" e o campo "checkOut"
    E nenhuma estadia do ficheiro foi importada

  @BR14
  Cenário: A Marta autoriza o Duarte, de 16 anos, da sua estadia
    Dado a estadia da Marta com o Duarte, de 16 anos
    Quando a Marta regista a autorização do Duarte
    Então a autorização tem o estado 200
    E o Duarte fica autorizado

  @BR14
  Cenário: Um adulto de outra estadia tenta autorizar o Duarte
    Dado a estadia da Marta com o Duarte, de 16 anos
    E o Pedro, adulto de outra estadia
    Quando o Pedro regista a autorização do Duarte
    Então a autorização tem o estado 422
    E a regra violada na autorização é "BR14"
    E o Duarte continua sem autorização
