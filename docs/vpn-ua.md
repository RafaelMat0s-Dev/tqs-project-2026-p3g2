# VPN da UA e acesso à VM do projeto

Precisas da VPN para abrir a aplicação implantada (http://deti-tqs-14.ua.pt) fora da rede da UA e para entrar na VM por SSH. Dentro da UA (eduroam, laboratórios) não precisas de nada disto. Como funciona o deploy: [deploy.md](deploy.md).

## 1. Instalar e ligar a VPN

1. Descarrega o instalador do agente da Check Point (`cshell_install.sh`) e corre-o:
   ```bash
   sudo bash cshell_install.sh
   ```
2. No Firefox, abre https://go.ua.pt, entra com o utilizador universal da UA e carrega em **Connect**.
   - Quando o Firefox perguntar se o go.ua.pt pode aceder a outras aplicações neste dispositivo, marca **«Memorizar a minha escolha»** e carrega em **Permitir**.
   - Na primeira vez, aceita a instalação do SSL Network Extender. Pede a tua password do Linux.
3. **Deixa o separador do go.ua.pt aberto.** Se o fechares, ou se fechares o Firefox, a VPN desliga-se ao fim de poucos segundos.
4. Confirma que a VPN ligou:
   ```bash
   ip -brief addr | grep tunsnx
   ```
   Se aparecer uma linha `tunsnx`, estás ligado.
5. Para desligar, carrega em **Disconnect** no go.ua.pt. Se o `tunsnx` continuar a aparecer, corre `snx -d`.

## 2. Problemas no Ubuntu 24.04

### O Connect não faz nada, ou o aviso do Firefox repete-se sem parar

Vê o registo do agente:
```bash
tail -20 /var/log/cshell/cshell.elg
```
Se aparecer `InvalidKeyException: Unable to decode key`, o agente está a correr com um Java demasiado recente (o 21 do Ubuntu 24.04). Põe-no a usar o Java 11, sem mudar o Java do sistema:
```bash
sudo apt install openjdk-11-jre
pkill -f CShell.jar
PATH=/usr/lib/jvm/java-11-openjdk-amd64/bin:$PATH /usr/bin/cshell/launcher
```
Para o agente arrancar sempre com o Java 11, edita `~/.config/autostart/cshell.desktop` e muda a linha `Exec=` para:
```
Exec=env PATH=/usr/lib/jvm/java-11-openjdk-amd64/bin:/usr/local/bin:/usr/bin:/bin /usr/bin/cshell/launcher
```

### O Connect deixou de funcionar depois de fechares o Firefox

O agente fica preso no estado da ligação anterior. No registo aparece `Skipping following cmd for secondary connect` e o `tunsnx` não é criado. Reinicia o agente e volta a carregar em **Connect** no go.ua.pt:
```bash
pkill -f CShell.jar
PATH=/usr/lib/jvm/java-11-openjdk-amd64/bin:$PATH /usr/bin/cshell/launcher
```

Se o SNX não instalar por faltarem bibliotecas:
```bash
sudo apt install libpam0g:i386 libstdc++5:i386
```

### A VPN não liga, ou liga e o tráfego não passa

A VPN usa endereços 172.18.x.x. Se tiveres uma rede Docker nessa gama, há conflito. Procura-a:
```bash
ip -brief addr | grep "172.18."
```
Se aparecer uma `br-…`, descobre que rede Docker é (`docker network ls`) e apaga-a com `docker network rm <nome>`, se não estiver a ser usada.

### Com a VPN ligada, o `docker build` falha («Network is unreachable» ou o download fica parado)

A VPN da UA leva todo o tráfego do computador. O computador continua a chegar à internet, mas os contentores Docker deixam de chegar. Desliga a VPN enquanto fazes builds ou sobes a stack no teu computador; só precisas dela para a VM.

### O `ssh` e o `curl` chegam à VM, mas o Firefox diz «Servidor não encontrado»

O Firefox não está a usar os servidores de nomes da UA. Faz as duas coisas:

1. No Firefox, abre `about:preferences#privacy`, vai a **DNS sobre HTTPS → Gerir exceções** e acrescenta `ua.pt`.
2. Ensina o Ubuntu a perguntar os nomes `.ua.pt` pela VPN. Corre isto uma vez e fica automático em cada ligação:
   ```bash
   sudo tee /etc/udev/rules.d/99-vpn-ua-dns.rules > /dev/null <<'EOF'
   ACTION=="add", SUBSYSTEM=="net", KERNEL=="tunsnx", RUN+="/bin/sh -c 'sleep 2; /usr/bin/resolvectl dns tunsnx 192.168.227.20 192.168.227.21; /usr/bin/resolvectl domain tunsnx ~ua.pt'"
   EOF
   sudo udevadm control --reload
   ```
   Depois desliga e volta a ligar a VPN. Para confirmar, corre `resolvectl domain tunsnx`; deve aparecer `~ua.pt`.

   Se não quiseres a regra automática, corre isto de cada vez que ligares a VPN:
   ```bash
   sudo resolvectl dns tunsnx 192.168.227.20 192.168.227.21
   sudo resolvectl domain tunsnx '~ua.pt'
   ```

Usa sempre o nome completo da VM, acabado em `.ua.pt`, no Firefox.

## 3. Entrar na VM

Com a VPN ligada:
```bash
ssh <utilizador-UA>@deti-tqs-14.ua.pt
```
Na primeira vez o SSH pergunta pela impressão digital da chave: responde `yes`.

Regras da VM:
- Tem pouca memória e é partilhada. Não arranques lá outras stacks, nem o SonarQube.
- **Não uses a gama 172.18.x.x** em redes Docker. O Docker da VM já está configurado para usar 10.139.x.x.
- O deploy é automático a cada merge na `main`. Só precisas de entrar para ver logs ou resolver problemas ([deploy.md](deploy.md), secção 6).
- Nunca partilhes credenciais com ferramentas de IA.
