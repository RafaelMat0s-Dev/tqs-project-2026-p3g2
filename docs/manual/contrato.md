# Contrato · consultar e publicar versões

Esta página descreve o contrato do MarAzul (`/painel/contrato`): os valores acordados com o Grupo Costa Alvina para tarifário, caução, sobretaxa, prazos de reparação e regras de uso. Os valores vêm sempre do contrato; nenhuma regra os fixa no código.

Origem: US-E2-01 · SCRUM-25 (contrato base) e US-E2-02 · SCRUM-39 (regras de uso editáveis e versionadas).

## Administradora · publicar nova versão do contrato

Só a administradora (Sofia) vê o formulário «Publicar nova versão». Cada publicação cria uma versão nova com número seguinte; as versões anteriores não mudam, e cada reserva guarda a versão do contrato em vigor no momento em que é feita.

### Passos

1. Entre em «Área reservada» com o email profissional e a palavra-passe da conta de administradora.
2. No painel, escolha «Contrato». A página mostra «Contrato em vigor» e, por baixo, o formulário «Publicar nova versão», já preenchido com os valores da versão em vigor.
3. Altere os campos que mudam. O dinheiro escreve-se em euros, com vírgula e até 2 casas decimais (por exemplo `0,08` em «Preço por minuto (€)»).
4. Em «Entra em vigor (hora de Lisboa)» escolha a data e a hora. Não pode estar no passado e tem de ser depois da data da versão anterior.
5. Carregue em «Publicar nova versão».
6. A página mostra «Versão 2 publicada. Entra em vigor a …». Enquanto a data não chega, o título passa a «Nova versão do contrato» e a linha da versão diz «entra em vigor a …».

### Campos do formulário

| Grupo | Campo |
| :- | :- |
| Tarifário | «Desbloqueio (€)», «Preço por minuto (€)», «Caução (€)» |
| Sobretaxa | «Sobretaxa por minuto (€)», «Tolerância da sobretaxa (min)», «Limite da sobretaxa (€)» |
| Prazos de reparação | «Prazo crítico (h de operação)», «Prazo normal (h de operação)», «Prazo planeado (h de operação)» |
| Regras de uso | «Bateria mínima para reservar (%)», «Janela de levantamento (min)», «Idade mínima para reservar (anos)», «Idade adulta (anos)» |
| Entrada em vigor | «Entra em vigor (hora de Lisboa)» |

Os valores que o formulário não mostra (por exemplo o consumo por quilómetro e por metro de subida) seguem sem alteração da versão em vigor para a nova versão.

### Mensagens

| Mensagem | O que significa | O que fazer |
| :- | :- | :- |
| «Corrija os campos assinalados.» | Um ou mais campos não cumprem o formato. O campo fica assinalado com a explicação por baixo | Corrija o campo e publique de novo; nada foi enviado |
| «Indique um valor em euros igual ou superior a 0, com vírgula e até 2 casas decimais.» | O valor em euros tem mais de 2 casas decimais, ponto em vez de vírgula, ou é negativo | Escreva, por exemplo, `0,08` |
| «A data de entrada em vigor não pode estar no passado.» | A data e hora escolhidas já passaram | Escolha uma data a partir de agora |
| «A nova versão do contrato tem de entrar em vigor depois da versão N. (regra BR10)» | A data não é posterior à da versão anterior | Escolha uma data depois da indicada |
| «Foi publicada outra versão entretanto. Recarregue a página para ver o contrato atual e tente de novo. (regra BR10)» | Duas pessoas publicaram ao mesmo tempo; só uma foi aceite | Recarregue a página, confirme o contrato e publique de novo |
| «Sem permissão para publicar. Só a administradora pode publicar uma nova versão do contrato.» | A conta não tem o papel de administradora | Peça à administradora que publique |
| «Os dados enviados não são válidos. Verifique os campos e tente de novo.» | O servidor recusou o formato dos dados | Verifique os campos |
| «Não foi possível publicar a nova versão. Tente novamente dentro de momentos.» | Falha temporária do servidor | Tente de novo; se persistir, avise a equipa técnica |

### Regras aplicadas

| Regra | O que garante |
| :- | :- |
| BR10 | Preços não negativos; a nova versão entra em vigor depois da anterior e nunca no passado; publicações simultâneas dão uma só versão |
| BR1 | A bateria mínima para reservar está entre 0 % e 100 % |
| BR9 | A caução não é negativa |
| BR11 | A sobretaxa por minuto, a tolerância e o limite não são negativos |
| BR15 | Cada prazo de reparação tem pelo menos 1 hora de operação |

## Operador e gestora · consultar o contrato

O operador (Rui), a gestora do cliente (Helena) e o coordenador consultam o contrato, mas não o alteram.

1. Entre em «Área reservada» com o email profissional e a palavra-passe da conta.
2. No painel, escolha «Contrato».
3. A página mostra «Contrato em vigor» e a linha «Versão N, em vigor desde …». Os valores aparecem em quatro grupos: «Tarifário», «Sobretaxa», «Prazos de reparação» e «Regras de uso».
4. Se existir uma versão futura já publicada, a página indica «Versão N, entra em vigor a …».

O formulário «Publicar nova versão» não aparece. Se a conta tentar publicar na mesma por outro meio, o servidor responde 403 e a aplicação mostra «Sem permissão para publicar».

Para alterar apenas as regras de uso («Duração máxima da reserva», idades e «Lotação dos hubs») e consultar o «Histórico de versões», a gestora e a administradora usam `/painel/regras` (`PATCH /api/contract/usage-rules`, `PATCH /api/hubs/{code}/capacity` e `GET /api/contract/versions`; ver [Regras de uso e histórico](gestora.md#regras-de-uso-e-histórico)).

## Quem não tem acesso

| Papel | O que acontece |
| :- | :- |
| Técnica (Nídia) | A página mostra «Sem acesso»; o servidor responde 403 |
| Hóspede e visitante | Não veem o painel da equipa |
