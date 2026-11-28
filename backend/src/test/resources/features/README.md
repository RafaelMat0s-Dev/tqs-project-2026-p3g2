# Cenários de aceitação (Cucumber)

Um ficheiro `.feature` por história, numa pasta por épico, em português (`# language: pt`).

```
features/
├── smoke/          cenários @smoke do esqueleto
├── E1/US-E1-01_contas_staff.feature
├── E4/US-E4-01_ciclo_vida_veiculo.feature
└── …
```

## Etiquetas

| Etiqueta | Uso |
| :- | :- |
| `@REQ_SCRUM-<n>` | liga o cenário à história no Xray (chave Jira da história) |
| `@US-Ex-yy` | identificador da história |
| `@Ex` | épico |
| `@BRx` | regra de negócio exercitada (uma por regra) |
| `@wip` | cenário escrito e ainda não implementado: **não corre** no CI |
| `@quarentena` | cenário instável à espera de correção: **não corre** no CI (abrir Bug) |
| `@smoke` | verificação rápida da aplicação |

## Fluxo

1. Quem implementa a história escreve o `.feature` a partir dos critérios do Jira, com `@wip`, antes do código (subtarefa 1 da história).
2. A QA revê os cenários no PR.
3. Quem implementa escreve os passos numa classe em `pt.marazul.cucumber.steps` e reutiliza `ApiSteps`.
4. Tira o `@wip` no mesmo PR da história; o CI corre o cenário e o job `xray` envia o resultado.

Correr só uma história: `mvn verify -Dcucumber.filter.tags="@US-E4-01"`.
