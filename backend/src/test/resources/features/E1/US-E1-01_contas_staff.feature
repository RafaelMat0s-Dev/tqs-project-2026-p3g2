# language: pt
@REQ_SCRUM-21 @US-E1-01 @E1
Funcionalidade: Contas de staff com papéis
  Como administradora
  Quero criar contas de staff com um papel
  Para que cada pessoa aceda só ao que o seu trabalho precisa

  @TEST_SCRUM-296
  Cenário: A Sofia cria a conta da Nídia com o papel técnico
    Dado que a Sofia está autenticada como administradora
    Quando envio para "/api/auth/staff" o pedido:
      """
      {"email":"nidia@marazul.test","displayName":"Nídia Tavares","password":"palavra-passe-da-nidia","role":"TECHNICIAN"}
      """
    Então a resposta tem o estado 201
    E o campo "role" da resposta é "TECHNICIAN"
    E o campo "displayName" da resposta é "Nídia Tavares"

  @TEST_SCRUM-295
  Cenário: A Nídia entra com a conta criada pela Sofia
    Dado que a Sofia criou a conta da Nídia com o papel técnico
    Quando a Nídia entra com o email "nidia@marazul.test" e a palavra-passe certa
    Então a resposta tem o estado 200
    E o campo "role" da resposta é "TECHNICIAN"

  @TEST_SCRUM-291 @wip @bloqueado
  Cenário: A Nídia só vê os bilhetes atribuídos a si
    Dado que a Sofia criou a conta da Nídia com o papel técnico
    E um bilhete atribuído à Nídia e outro atribuído a outro técnico
    Quando a Nídia consulta os seus bilhetes
    Então a resposta tem o estado 200
    E só vê os bilhetes atribuídos a si

  @TEST_SCRUM-294
  Cenário: Uma conta com o papel técnico não altera o contrato
    Dado uma conta com o papel técnico autenticada
    Quando envio um PUT para "/api/contract" com o pedido:
      """
      {
        "effectiveFrom": "2030-01-01T00:00:00Z",
        "unlockFeeCents": 100,
        "perMinuteCents": 5,
        "depositCents": 2500,
        "surchargePerMinuteCents": 10,
        "surchargeToleranceMinutes": 5,
        "surchargeCapCents": 2500,
        "slaCriticalHours": 4,
        "slaNormalHours": 24,
        "slaPlannedHours": 72,
        "minimumBatteryPercentage": 25,
        "pickupWindowMinutes": 15,
        "minimumAge": 16,
        "adultAge": 18
      }
      """
    Então a resposta tem o estado 403

  @TEST_SCRUM-298
  Esquema do Cenário: Só a administradora cria contas de staff
    Dado uma conta com o papel <papel> autenticada
    Quando envio para "/api/auth/staff" o pedido:
      """
      {"email":"nidia@marazul.test","displayName":"Nídia Tavares","password":"palavra-passe-da-nidia","role":"TECHNICIAN"}
      """
    Então a resposta tem o estado 403
    E não fica nenhuma conta com o email "nidia@marazul.test"

    Exemplos:
      | papel              |
      | coordenador        |
      | técnico            |
      | gestora do cliente |

  @TEST_SCRUM-292
  Cenário: Sem autenticação a criação de contas é recusada
    Dado que ninguém está autenticado
    Quando envio para "/api/auth/staff" o pedido:
      """
      {"email":"nidia@marazul.test","displayName":"Nídia Tavares","password":"palavra-passe-da-nidia","role":"TECHNICIAN"}
      """
    Então a resposta tem o estado 401
    E não fica nenhuma conta com o email "nidia@marazul.test"

  @TEST_SCRUM-299
  Cenário: Um email já registado não cria uma segunda conta
    Dado que a Sofia está autenticada como administradora
    E que já existe uma conta com o email "nidia@marazul.test"
    Quando envio para "/api/auth/staff" o pedido:
      """
      {"email":"nidia@marazul.test","displayName":"Nídia Tavares","password":"outra-palavra-passe","role":"COORDINATOR"}
      """
    Então a resposta tem o estado 409
    E continua a existir uma só conta com o email "nidia@marazul.test"

  @TEST_SCRUM-297
  Cenário: Uma conta desativada não entra com a palavra-passe certa
    Dado que existe a conta desativada da Nídia com o email "nidia@marazul.test"
    Quando a Nídia entra com o email "nidia@marazul.test" e a palavra-passe certa
    Então a resposta tem o estado 401

  @TEST_SCRUM-293
  Cenário: A sessão fica num cookie HttpOnly, Secure e SameSite Strict
    Dado que existe a conta ativa da Nídia com o email "nidia@marazul.test"
    Quando a Nídia entra com o email "nidia@marazul.test" e a palavra-passe certa
    Então a resposta tem o estado 200
    E o cookie de sessão é HttpOnly, Secure e SameSite "Strict"
