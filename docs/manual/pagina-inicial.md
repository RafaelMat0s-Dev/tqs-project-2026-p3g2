# Todos · página inicial e navegação

Esta secção descreve a página inicial pública do MarAzul (`/`) e a navegação que acompanha todas as páginas. Não é preciso ter sessão iniciada para a ver.

## O que há na página inicial

A página abre com o título «Pedale sem pensar na bateria.» e dois atalhos: «Encontrar bicicleta» e «Ver como funciona». Segue-se uma faixa com os números do serviço («O MarAzul em números») e as secções, de cima para baixo:

| Secção | Para que serve |
| :- | :- |
| «Só vê as bicicletas que lá chegam. E que voltam.» | Explica o motor de autonomia: só aparecem as bicicletas com carga para ir e, se o destino não tiver hub, para voltar |
| «Da receção ao destino em menos de um minuto.» | Os quatro passos: entrar com o código, escolher o destino, reservar e desbloquear, devolver e ver o encargo |
| «Escolha onde está.» | Escolha do hub e cartões dos hubs |
| «Paga o que usou. Linha a linha.» | Exemplo do resumo da viagem: desbloqueio, tempo, sobretaxa e caução |
| «Uma operação que se vê.» | O que cada papel da equipa encontra: Operação, Manutenção, Gestão do hotel, Administração |
| «Entre na sua área.» | Entradas para hóspedes e para a equipa e estado do serviço |

No fim de todas as páginas há um rodapé com as mesmas ligações.

## Menu global

A barra no topo acompanha todas as páginas.

| Elemento | O que faz |
| :- | :- |
| «MarAzul» | Volta à página inicial |
| «Autonomia», «Como funciona», «Hubs», «Para hotéis» | Levam à secção correspondente da página inicial, também a partir de outras páginas |
| «Entrar» | Entrada do hóspede com o código pessoal. Com sessão iniciada dá lugar a um botão com o primeiro nome do hóspede, que abre o menu da conta: «As minhas reservas», «O meu histórico» e «Sair». O menu fecha com Esc, com um clique fora dele ou ao escolher uma opção |
| «Área reservada» | Entrada da equipa (`/entrar`). Com sessão de staff abre o painel (`/painel`) |

Com sessão de staff, as páginas da área da equipa (`/painel…` e `/admin/estadias`) deixam de mostrar esta barra e passam a ter a navegação lateral descrita em [Navegação da equipa](#navegação-da-equipa).

### Teclado e foco

O botão «Menu» (telemóvel) e o botão com o nome do hóspede abrem e fecham com Enter ou espaço. Com um deles aberto, a tecla Esc fecha-o e devolve o foco ao botão que o abriu. O menu da conta fecha também com um clique fora dele ou ao escolher uma opção. Abrir um menu fecha o outro.

## Como o hóspede começa

1. Na secção «Escolha onde está.», escolha o hotel em «Onde está?» e carregue em «Ver bicicletas», ou abra um dos cartões dos hubs (por exemplo «Hotel Alvina Mar»).
2. Sem sessão, a aplicação leva à página «Entrar». Escreva o «Código pessoal» recebido no check-in e carregue em «Entrar».
3. Depois de entrar, abre «Bicicletas disponíveis» do hub escolhido, onde pode filtrar por tipo.

Com sessão iniciada, a página inicial (`/`) passa a ser a [home do hóspede](hospede.md#home-do-hóspede), com o título «Olá, » e o nome. Se o código estiver errado, a página mostra uma mensagem de erro a pedir para confirmar o código do check-in. «Sair» termina a sessão.

## Como o staff entra

1. Carregue em «Área reservada» no menu, ou em «Entrar na área da equipa» na secção «Entre na sua área.».
2. Preencha «Email profissional» e «Palavra-passe» e carregue em «Entrar».
3. Abre o painel com os indicadores e os atalhos do seu papel, e a navegação lateral com as páginas a que o papel dá acesso. Se o email ou a palavra-passe estiverem errados, ou a conta estiver desativada, aparece um erro e o painel não abre. Se a sessão terminar, é levado de novo à entrada com o aviso «A sua sessão terminou. Entre novamente.».

## Estado do serviço

No fim da secção «Entre na sua área.», a linha «Estado do serviço» mostra um de três estados:

| Estado | Significado |
| :- | :- |
| «API a verificar» | A verificação está em curso |
| «API disponível» | O serviço responde |
| «API indisponível» | O serviço não respondeu ou não está saudável; tente mais tarde |

## Utilização em telemóvel

A página adapta-se a ecrãs de 360 px de largura, sem deslocamento horizontal. Abaixo dos 834 px as secções ficam atrás do botão «Menu»: carregue para abrir (o botão passa a «Fechar») e escolha uma secção; o menu fecha sozinho. «Entrar» e «Área reservada» ficam sempre visíveis na barra. A navegação «Principal» pode ser percorrida com o teclado (Tab e Enter).

## Navegação da equipa

Com sessão de staff, o painel e as páginas de gestão mostram uma navegação lateral («Área da equipa») em vez da barra global.

| Elemento | O que faz |
| :- | :- |
| «MarAzul» | Volta ao «Painel» |
| «Painel» | Página de entrada do papel, com indicadores e atalhos |
| Grupos «Operação», «Gestão» e «Administração» | Listam só as páginas permitidas ao papel (por exemplo, «Frota», «Gestão da frota», «Viagens em curso», «Bilhetes de manutenção», «Os meus bilhetes», «Indicadores», «Métricas técnicas», «Contrato», «Regras de uso», «Contas de staff», «Importar estadias»). A página em que está fica assinalada |
| Nome, papel e «Sair» | Na base da navegação; «Sair» termina a sessão e volta à página inicial |

Em telemóvel, a navegação fica atrás do botão «Menu» (passa a «Fechar menu»); Esc fecha-a e devolve o foco ao botão. Uma pessoa sem o papel necessário que abra uma página da equipa por endereço vê «Sem acesso» (sessão de staff) ou é levada à entrada (sem sessão ou com sessão de hóspede).
