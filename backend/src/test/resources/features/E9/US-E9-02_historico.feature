# language: pt
@REQ_SCRUM-43 @US-E9-02 @E9 @wip
Funcionalidade: Histórico do hóspede
  Como hóspede
  Quero ver as minhas viagens e o que paguei em cada uma
  Para perceber os encargos e saber se tenho algo em falta

  Contexto:
    Dado que a versão 1 do contrato tem desbloqueio de "1,00 €", "0,05 €" por minuto iniciado e caução de "25,00 €"
    E que a versão 1 do contrato tem duração máxima de 240 min e sobretaxa de "0,10 €" por minuto após 5 min de tolerância, com limite de "25,00 €"
    E que o hub "Hotel Alvina Mar" tem 30 docas e 3 bicicletas

  @BR10 @BR11
  Cenário: O histórico mostra as viagens terminadas e a em curso, com a duração e o encargo separado
    Dado que a Marta fez estas viagens a partir do hub "Hotel Alvina Mar", pela ordem da tabela:
      | duração      | estado    |
      | 30 min 00 s  | terminada |
      | 246 min 00 s | terminada |
      | 15 min 00 s  | em curso  |
    Quando a Marta abre o seu histórico
    Então a resposta tem o estado 200
    E o histórico mostra, da viagem mais recente para a mais antiga:
      | duração      | estado    | desbloqueio | tempo   | sobretaxa | total   |
      | 15 min 00 s  | em curso  | 1,00 €      | 0,75 €  | 0,00 €    | 1,75 €  |
      | 246 min 00 s | terminada | 1,00 €      | 12,30 € | 0,10 €    | 13,40 € |
      | 30 min 00 s  | terminada | 1,00 €      | 1,50 €  | 0,00 €    | 2,50 €  |
    E o histórico não destaca nenhum encargo pendente

  @BR9
  Cenário: Um encargo pendente aparece destacado com o valor em falta
    Dado que o cartão da Marta recusa as cobranças à parte
    E que a Marta fez estas viagens a partir do hub "Hotel Alvina Mar", pela ordem da tabela:
      | duração      | estado    |
      | 600 min 00 s | terminada |
    Quando a Marta abre o seu histórico
    Então a resposta tem o estado 200
    E a viagem de 600 min 00 s tem o encargo total de "56,00 €"
    E o histórico destaca a viagem de 600 min 00 s com "31,00 €" em falta

  @BR9
  Cenário: Uma viagem paga só pela caução não fica pendente
    Dado que a Marta fez estas viagens a partir do hub "Hotel Alvina Mar", pela ordem da tabela:
      | duração     | estado    |
      | 30 min 00 s | terminada |
    Quando a Marta abre o seu histórico
    Então a resposta tem o estado 200
    E o histórico não destaca nenhum encargo pendente

  Esquema do Cenário: A Marta não vê o histórico do Pedro
    Dado que a Marta e o Pedro estão autenticados como hóspedes
    Quando a Marta pede <o que pede> do Pedro
    Então a resposta tem o estado 403

    Exemplos:
      | o que pede              |
      | o histórico de viagens  |
      | o histórico de encargos |
