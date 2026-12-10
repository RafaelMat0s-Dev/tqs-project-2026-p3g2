# language: pt
@REQ_SCRUM-36 @US-E10-02 @E10
Funcionalidade: Atribuir bilhete a um técnico
  Como coordenador de operações
  Quero atribuir cada bilhete a um técnico
  Para que todos saibam quem trata de cada avaria

  Contexto:
    Dado estou autenticado como coordenador
    E que a Sofia criou a conta da Nídia com o papel técnico

  @TEST_SCRUM-453
  Cenário: O bilhete atribuído à Nídia aparece na lista dela, ordenada por prazo
    Dado o Rui abriu um bilhete "normal" para a "B-03" às "9h00"
    E o Rui abriu um bilhete "crítico" para a "B-17" às "9h30"
    Quando o Rui atribui o bilhete da "B-03" à Nídia
    Então a resposta tem o estado 200
    Quando o Rui atribui o bilhete da "B-17" à Nídia
    E a Nídia consulta os seus bilhetes
    Então a resposta tem o estado 200
    E os bilhetes aparecem pela ordem "B-17, B-03"

  @TEST_SCRUM-454
  Cenário: Atribuir um bilhete a uma conta de gestora do cliente é recusado
    Dado o Rui abriu um bilhete "normal" para a "B-03" às "9h00"
    E existe uma conta ativa com o papel gestora do cliente
    Quando o Rui atribui o bilhete da "B-03" à gestora do cliente
    Então a resposta tem o estado 422
    E o campo "rule" da resposta é "ASSIGNEE_NOT_TECHNICIAN"

  @TEST_SCRUM-452
  Cenário: A Nídia não pode atribuir bilhetes
    Dado o Rui abriu um bilhete "normal" para a "B-03" às "9h00"
    E existe outro técnico ativo
    Quando a Nídia tenta atribuir o bilhete da "B-03" ao outro técnico
    Então a resposta tem o estado 403

  @TEST_SCRUM-291
  Cenário: A Nídia só vê os bilhetes atribuídos a si
    Dado um bilhete atribuído à Nídia e outro atribuído a outro técnico
    Quando a Nídia consulta os seus bilhetes
    Então a resposta tem o estado 200
    E só vê os bilhetes atribuídos a si
