# language: pt
@REQ_SCRUM-45 @US-E5-02 @E5 @wip
Funcionalidade: Alerta de choque
  Como coordenador de operações
  Quero ser avisado quando uma bicicleta comunica um choque
  Para a retirar de serviço antes de ser usada

  Cenário: Uma leitura com choque da B-17 em São Brás gera um alerta crítico em menos de 5 segundos
    Dado a bicicleta "B-17" está "Disponível" no hub "São Brás"
    E o Rui autenticado como "operador"
    Quando é publicada uma leitura com choque para a bicicleta "B-17"
    Então em menos de 5 segundos a lista de alertas mostra um alerta crítico da bicicleta "B-17" no hub "São Brás"

  Cenário: O Rui confirma o alerta, que sai da lista e fica registado quem o confirmou
    Dado a bicicleta "B-17" está "Disponível" no hub "São Brás"
    E o Rui autenticado como "operador"
    E um alerta aberto da bicicleta "B-17"
    Quando o Rui confirma o alerta
    Então a resposta tem o estado 200
    E o alerta já não aparece na lista de alertas abertos
    E o alerta fica registado como confirmado pelo Rui

  Cenário: Três leituras com choque da mesma bicicleta no mesmo minuto geram um único alerta
    Dado a bicicleta "B-17" está "Disponível" no hub "São Brás"
    E o Rui autenticado como "operador"
    Quando são publicadas 3 leituras com choque para a bicicleta "B-17" no mesmo minuto
    Então em menos de 5 segundos a lista de alertas mostra um alerta crítico da bicicleta "B-17" no hub "São Brás"
    E a lista de alertas tem um único alerta da bicicleta "B-17"

  Cenário: A Nídia não confirma alertas
    Dado a bicicleta "B-17" está "Disponível" no hub "São Brás"
    E a Nídia autenticada como "técnica"
    E um alerta aberto da bicicleta "B-17"
    Quando a Nídia confirma o alerta
    Então a resposta tem o estado 403

  Cenário: A Helena não vê os alertas
    Dado a Helena autenticada como "gestora do cliente"
    Quando consulto "/api/alerts"
    Então a resposta tem o estado 403
