# Hóspede · encargos e caução

Origem: US-E9-01 · SCRUM-35 (cobrança da viagem, regras BR9, BR10 e BR11).

[Voltar ao índice do manual](README.md) · [Hóspede](hospede.md) · [Durante a viagem](viagem.md)

Quando reserva uma bicicleta, a MarAzul pré-autoriza uma caução no seu cartão. Quando devolve a bicicleta, o encargo da viagem é cobrado dessa caução e o resto é libertado. Todos os valores vêm do contrato em vigor quando a reserva foi feita; os exemplos desta página usam o contrato v1.

## O que aparece no fim da viagem

Depois de «Devolver a bicicleta», o cartão «Encargo da viagem» mostra duas listas.

| Linha | O que é | Exemplo: 30 min 00 s | Exemplo: 10 horas |
| :- | :- | :- | :- |
| «Desbloqueio» | Preço fixo de cada viagem | 1,00 € | 1,00 € |
| «Tempo (N minutos iniciados)» | Cada minuto começado conta inteiro | 1,50 € | 30,00 € |
| «Sobretaxa» ou «Sobretaxa (N minutos além da duração máxima)» | Só quando a viagem passa da duração máxima e da tolerância (BR11) | 0,00 € | 25,00 € |
| «Total» | Soma das linhas anteriores | 2,50 € | 56,00 € |
| «Caução pré-autorizada» | Valor reservado no cartão quando fez a reserva (BR9) | 25,00 € | 25,00 € |
| «Capturado da caução» | Parte da caução que paga o encargo, nunca mais do que a caução | 2,50 € | 25,00 € |
| «Caução libertada» | O que volta a ficar disponível no cartão | 22,50 € | 0,00 € |
| «Cobrado à parte» | O que passa da caução, cobrado ao mesmo cartão | — | 31,00 € |
| «Pendente» | O que passa da caução e cuja cobrança foi recusada | — | 31,00 € (só se a cobrança for recusada) |

## Como se calcula

1. Tempo: conta cada minuto iniciado. 30 min 00 s são 30 minutos (2,50 €); 30 min 01 s já são 31 minutos (2,55 €).
2. Sobretaxa (BR11): começa depois da duração máxima da reserva mais a tolerância. Com a duração máxima de 240 min e 5 min de tolerância do contrato v1:

| Duração da viagem | Sobretaxa | Total |
| :- | :- | :- |
| 245 min | 0,00 € | 13,25 € |
| 246 min | 0,10 € | 13,40 € |
| 600 min | 25,00 € (limite) | 56,00 € |

3. Caução (BR9): o total é capturado da caução até ao valor dela. Se o total for menor, o resto da caução é libertado. Se for maior, a diferença é cobrada à parte.

A duração máxima, a tolerância, os preços e o limite são os da versão do contrato registada na reserva. Uma versão publicada depois, mesmo com uma duração máxima menor, não muda o encargo de uma viagem já reservada.

## Quando a cobrança à parte é recusada

A devolução fica sempre registada: a bicicleta fica «Disponível» no hub e a viagem termina. O cartão mostra a linha «Pendente» e a mensagem:

«A cobrança à parte de 31,00 € foi recusada. A devolução ficou registada e o valor fica pendente no seu histórico de encargos.»

O valor pendente fica no histórico de encargos do hóspede (pedido `GET /api/charges`, só com a sessão do próprio hóspede). O ecrã do histórico chega com a US-E9-02.

## Mensagens

| Mensagem | Significado | O que fazer |
| :- | :- | :- |
| «A liquidação da caução ainda não está disponível. Volte a abrir esta página dentro de momentos; se a mensagem continuar, contacte o operador.» | A devolução foi aceite, mas a liquidação da caução não terminou (por exemplo, o serviço de pagamentos falhou) | Volte a abrir a página daí a pouco; se continuar, contacte o operador |
| «A cobrança à parte de … foi recusada. …» | O cartão recusou a cobrança do valor que passa da caução | O valor fica pendente; nada mais a fazer agora |

## Para programadores e QA

| Pedido | Quem | Resposta |
| :- | :- | :- |
| `POST /api/trips/{id}/return` | Hóspede dono da viagem | Encargo com `surchargeMinutes`, `surchargeCents`, `chargeCents` e `settlement` (`depositCents`, `capturedCents`, `releasedCents`, `extraCents`, `status`: `CAPTURED`, `CHARGED` ou `PENDING`) |
| `GET /api/trips/{id}` | Hóspede dono da viagem | O mesmo em `tripReturn` |
| `GET /api/charges` | Hóspede com sessão (401 sem sessão, 403 para a equipa) | `charges` (mais recente primeiro) e `pendingCents` |

- No pagamento simulado, uma reserva feita com o meio de pagamento `tok_chargeCustomerFail` pré-autoriza a caução, mas a cobrança à parte é recusada. `tok_chargeDeclined` continua a recusar a pré-autorização.
- A liquidação corre depois de a devolução ficar gravada; uma falha no pagamento nunca desfaz a devolução e a mesma viagem nunca é cobrada duas vezes.
