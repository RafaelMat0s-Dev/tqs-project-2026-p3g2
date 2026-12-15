# language: pt
@REQ_SCRUM-40 @US-E10-03 @E10
Funcionalidade: Fechar bilhete no terreno
  Como técnica
  Quero fechar o bilhete no telemóvel com a descrição do que fiz
  Para devolver a bicicleta ao serviço sem voltar ao escritório

  Contexto:
    Dado estou autenticado como coordenador
    E que a Sofia criou a conta da Nídia com o papel técnico
    E o Rui abriu um bilhete "crítico" para a "B-17" às "7h42"
    E o Rui atribui o bilhete da "B-17" à Nídia

  @BR15 @TEST_SCRUM-465
  Esquema do Cenário: A Nídia fecha às <hora> um bilhete com prazo às 12h00
    Quando a Nídia fecha o bilhete da "B-17" às "<hora>" com a descrição "substituído o travão traseiro"
    Então a resposta tem o estado 200
    E o bilhete fica fechado <resultado>
    E o estado da bicicleta "B-17" é "Disponível"

    Exemplos:
      | hora  | resultado     |
      | 10h15 | no prazo      |
      | 12h00 | no prazo      |
      | 12h01 | fora do prazo |

  @TEST_SCRUM-464
  Cenário: Fechar o bilhete sem descrição é recusado
    Quando a Nídia fecha o bilhete da "B-17" às "10h15" com a descrição ""
    Então a resposta tem o estado 400
    E o bilhete da "B-17" continua aberto
