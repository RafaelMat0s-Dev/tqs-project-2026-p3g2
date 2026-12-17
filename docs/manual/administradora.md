# Administradora

Esta página é para o papel «Administradora» (ADMINISTRATOR), por exemplo a Sofia. Cobre as contas do staff, a importação de estadias e o contrato.

[Voltar ao índice do manual](README.md)

## Entrar na área reservada

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Administradora | Botão «Área reservada» no topo (`/entrar`) | Conta de staff ativa com o papel «Administradora» |

Origem: US-E1-01 · SCRUM-21 (contas de staff com papéis).

### Passos

1. Escolha «Área reservada» no topo, ou «Entrar na área da equipa» na secção «Equipa e hotel» da página inicial.
2. Preencha «Email profissional» e «Palavra-passe» e escolha «Entrar». O botão mostra «A entrar…» enquanto decorre.
3. Chega ao «Painel» com o título «Olá, » seguido do seu primeiro nome. A base da navegação lateral mostra o seu nome e o papel «Administradora».
4. Em «O que pode fazer» tem os atalhos «Contas de staff» e «Contrato»; a navegação lateral lista também «Importar estadias» (grupo «Administração»).
5. Para sair, escolha «Sair» na base da navegação lateral.

Os pedidos de alteração de dados (criar conta, importar, publicar contrato) só funcionam com a sessão ativa; se a sessão acabar, volte a entrar.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Email ou palavra-passe errados, ou a conta está desativada. | Credenciais inválidas, ou a conta foi desativada. | Confirme os dados. Se a conta foi desativada, peça a outra administradora. |
| Indique um email válido e a palavra-passe. | Falta o email ou a palavra-passe. | Preencha os dois campos. |
| Sem acesso: O seu perfil não tem acesso a esta página. | O seu papel não permite a página. | Escolha «Voltar ao painel». |
| Não foi possível entrar. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez. |

## Criar e desativar contas do staff

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Administradora | Painel, atalho «Contas de staff» (`/painel/contas`) | Sessão de staff como «Administradora» |

Origem: US-E1-01 · SCRUM-21.

### Passos para criar uma conta

1. No painel, escolha «Contas de staff».
2. Na secção «Nova conta», preencha «Nome» e «Email».
3. Em «Papel», escolha «Administradora», «Operador», «Técnico» ou «Gestora do cliente».
4. Em «Palavra-passe inicial», escreva pelo menos 12 caracteres e comunique-a à pessoa por um canal seguro, fora do manual.
5. Escolha «Criar conta». Aparece «Conta de <nome> criada.» e a pessoa entra na tabela «Contas existentes».

### Passos para desativar uma conta

1. Na tabela «Contas existentes», procure a pessoa (colunas Nome, Email, Papel, Estado).
2. Escolha «Desativar» na linha dela. Aparece «Conta de <nome> desativada.» e o estado passa de «Ativa» a «Desativada».
3. Não existe botão «Desativar» na sua própria linha, nem em contas já desativadas.
4. Para voltar a «Painel», escolha «Voltar ao painel».

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Já existe uma conta com esse email. | O email já está registado. | Use outro email. |
| Os dados da conta não são válidos. (ou a explicação enviada pelo servidor) | Falta um campo ou a palavra-passe tem menos de 12 caracteres. | Corrija o campo indicado. |
| Não foi possível criar a conta. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez. |
| Não foi possível desativar a conta de <nome>. | Falha ao desativar. | Tente outra vez; se persistir, avise a equipa técnica. |
| Não foi possível carregar as contas. | A lista não carregou. | Recarregue a página. |

## Importar estadias

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Administradora | `/admin/estadias` (navegação lateral, grupo «Administração», «Importar estadias») | Sessão de staff como «Administradora»; ficheiro JSON de estadias |

Origem: US-E1-02 · SCRUM-24 (importação de estadias e ocupantes; regra BR14 para menores).

A página só está disponível para a administradora. Um operador, uma técnica ou uma gestora do cliente que abra `/admin/estadias` vê «Sem acesso» e não tem o formulário; sem sessão de staff, ou com sessão de hóspede, é levado à entrada («Área reservada»).

### Formato do ficheiro

| Campo | Significado |
| :- | :- |
| `stays` | Lista de estadias, no máximo 500 |
| `externalRef` | Referência da estadia no sistema do hotel, até 64 caracteres |
| `checkIn`, `checkOut` | Datas com hora e fuso, por exemplo `2026-12-04T15:00:00+00:00` |
| `occupants` | Ocupantes da estadia, no máximo 20 |
| `ref`, `name`, `birthDate` | Referência (até 64 caracteres), nome (até 200) e data de nascimento (`AAAA-MM-DD`) de cada ocupante |
| `resetCode` | Opcional. Com `true`, gera um novo código para um ocupante já importado |

### Passos

1. Com a sessão de administradora iniciada, escolha «Importar estadias» no painel (ou abra `/admin/estadias`).
2. Em «Ficheiro de estadias (JSON)», escolha o ficheiro.
3. Escolha «Importar». O botão mostra «A importar…».
4. Leia o resultado: «N estadias criadas, N atualizadas, N ocupantes removidos».
5. Na secção «Códigos gerados», guarde os códigos já: aparece o aviso «Guarde estes códigos agora: não voltam a aparecer.»
6. Use «Copiar todos» (copia estadia, ocupante e código), «Imprimir» ou «Copiar» em cada linha. Os códigos são entregues ao hóspede no check-in.
7. Para os códigos de demonstração (Marta, Duarte, Inês, Pedro) não é preciso importar nada: o perfil `demo` carrega-os ao arrancar (ver [Para programadores](programadores.md)).

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| Escolha um ficheiro JSON. | Não escolheu ficheiro. | Escolha o ficheiro. |
| O ficheiro não é um JSON válido. | O conteúdo não se lê como JSON. | Corrija o ficheiro. |
| Entre como administrador para importar estadias. | Não há sessão de staff. | Entre em «Área reservada». |
| Precisa do papel de administrador para importar estadias. | O seu papel não permite importar (403). | Peça a uma administradora. |
| Pedido inválido. | O JSON não cumpre o formato (400). A lista abaixo indica a estadia, a referência e o campo. | Corrija cada linha da lista. |
| Importação recusada. Nada foi gravado. | Regra de negócio violada (422); a importação é tudo ou nada. | Corrija as linhas indicadas e importe de novo. |
| Conflito com outra importação. Tente novamente. | Outra importação decorreu em simultâneo (409). | Repita a importação. |
| Não foi possível importar. Tente novamente dentro de momentos. | Falha inesperada. | Tente outra vez. |

## Consultar o contrato

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Administradora (também operador e gestora do cliente) | Painel, atalho «Contrato» (`/painel/contrato`) | Sessão de staff com um destes três papéis |

Origem: US-E2-01 · SCRUM-25 (contrato base).

### Passos

1. No painel, escolha «Contrato».
2. Leia «Versão N, em vigor desde <data>.»
3. Consulte os quatro grupos: «Tarifário» (desbloqueio, preço por minuto, caução), «Sobretaxa» (por minuto, tolerância, limite), «Prazos de reparação» (crítico, alto, normal, em horas de operação) e «Regras de uso» (bateria mínima para reservar, janela de levantamento).
4. Os valores vêm sempre do contrato em vigor; este manual não os repete.

Esta página só lê. A técnica não vê o contrato (recebe «Sem acesso»).

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| A carregar o contrato… | Está a carregar. | Aguarde. |
| Não foi possível carregar o contrato. | Falha ao ler o contrato. | Recarregue a página. |

O atalho «Métricas técnicas» do painel (`/painel/metricas`) também está disponível para a administradora: ver [Métricas técnicas](gestora.md#métricas-técnicas).

## Publicar uma nova versão do contrato

Só a administradora pode publicar. Em `/painel/contrato`, o formulário «Publicar nova versão» tem os passos, os campos e as mensagens descritos em [Contrato](contrato.md#administradora--publicar-nova-versão-do-contrato).

| Quem | Onde | Pré-requisitos |
| :- | :- | :- |
| Administradora | Formulário «Publicar nova versão» em `/painel/contrato`, ou `PUT /api/contract` no [Swagger](http://localhost:5173/swagger-ui/index.html) | Sessão de staff como «Administradora»; pela API, também o cabeçalho CSRF do pedido |

Origem: US-E2-01 · SCRUM-25.

### Pela API (alternativa)

1. No Swagger, inicie sessão com `POST /api/auth/login` (email e palavra-passe da sua conta).
2. Peça `GET /api/auth/csrf` e use o nome do cabeçalho e o valor devolvidos em todos os pedidos que alteram dados.
3. Abra `PUT /api/contract` e preencha todos os campos de valores: `unlockFeeCents`, `perMinuteCents`, `depositCents`, `surchargePerMinuteCents`, `surchargeToleranceMinutes`, `surchargeCapCents`, `slaCriticalHours`, `slaHighHours`, `slaNormalHours`, `minimumBatteryPercentage`, `pickupWindowMinutes`, `minimumAge`, `adultAge`, `consumptionHundredthsPerKm`, `consumptionHundredthsPerClimbMeter`. O dinheiro é em cêntimos inteiros.
4. Opcional: indique `effectiveFrom` (data e hora em UTC). Sem ele, a versão entra em vigor de imediato.
5. Envie. A resposta 201 traz a nova versão. A anterior mantém-se no histórico (`GET /api/contract/versions/{número}`).

Os valores numéricos vêm do contrato acordado com o cliente e não se inventam.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| 422, regra BR10: A nova versão do contrato não pode entrar em vigor no passado… | `effectiveFrom` é anterior ao momento da publicação. | Use a data de agora ou uma data futura. |
| 422, regra BR10: A nova versão do contrato tem de entrar em vigor depois da versão N. | A data não é posterior à da versão anterior. | Escolha uma data posterior. |
| 422, regras BR10, BR1, BR6 ou BR14 com a explicação | Um valor é inválido (por exemplo, preço negativo, bateria fora de 0 a 100, janela abaixo de 1 minuto, idade adulta inferior à mínima). | Corrija o campo indicado. |
| 409, regra BR10: Outra versão do contrato foi publicada entretanto; volte a tentar. | Outra publicação ocorreu ao mesmo tempo. | Leia o contrato atual e publique de novo. |
| 403 | O papel não é «Administradora». | Entre com uma conta de administradora. |
