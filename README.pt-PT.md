<p align="center">
  <img src="docs/icon-512.png" width="88" alt="Ícone da app FinTrack">
</p>

<h1 align="center">FinTrack</h1>

<p align="center">
  <b>Uma app para acompanhar o dinheiro de cada mês, para quem recebe em euros.</b><br>
  O que entrou face ao que era esperado, o que saiu, o que foi investido: mês a mês,<br>
  sem envelopes, sem ligação ao banco e sem conta obrigatória.
</p>

<p align="center">
  <a href="https://github.com/joaoeoneves/fintrack/releases/latest"><b>Descarregar o APK</b></a> ·
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/joaoeoneves/fintrack"><b>Adicionar ao Obtainium</b></a> ·
  <a href="README.md">English</a>
</p>

<p align="center">
  <img src="docs/hero.png" width="860" alt="FinTrack no Início, Rendimentos (ano) e Gastos (ano), tema escuro com dados de demonstração">
</p>

## Porquê mais uma app de finanças?

A maior parte das apps de orçamento quer que planeies cada euro com antecedência, ou que lhes dês acesso ao banco.
A FinTrack nasceu para substituir uma folha de cálculo mensal e mantém a honestidade dela: números reais, cada mês
por si.

- **Sabe como recebes.** Configuras o salário uma vez, em bruto ou em líquido: Segurança Social e retenção de IRS
  (incluindo o IRS Jovem), subsídios de férias e de Natal em duodécimos ou por inteiro, subsídio de refeição em
  cartão, dias úteis com os feriados portugueses e dias de férias. A app sabe então o que *deve* entrar em cada mês
  e mostra o que ainda falta receber.
- **Números reais, cada mês por si.** Sem envelopes nem transição de saldo. O que entrou, o que saiu, o que
  investiste e como este mês compara com os anteriores.
- **O que se repete regista-se sozinho.** Renda, subscrições e investimentos ficam registados na data e esperam
  em *Por rever* até os confirmares. Nunca se duplicam, mesmo com um segundo telemóvel.
- **Reembolsos que se anulam a sério.** Jantares divididos, seguros, família que te devolve dinheiro: ligas o
  reembolso à despesa e a categoria mostra o que gastaste de facto.
- **Teu, sem condições.** Usa-a sem conta (tudo num ficheiro no telemóvel) ou entra com o Google para
  sincronizar. Sem acesso ao banco, sem anúncios, sem analytics. Backups em JSON legíveis
  ([formato](docs/BACKUP_FORMAT.md)), exportação para CSV, licença MIT.

**É para ti?** Sim, se recebes em euros (sobretudo em Portugal, onde se aplica o modelo do salário) e queres uma
imagem clara de cada mês sem ligar o banco. Ainda não, se precisas de várias moedas, de iOS ou de um orçamento
partilhado por uma casa.

## Privacidade

|                     | Modo convidado                            | Com sessão (Google)                                                        |
|---------------------|-------------------------------------------|----------------------------------------------------------------------------|
| Onde ficam os dados | Num ficheiro JSON no armazenamento da app | No Firestore, sob o teu identificador, com cache offline no telemóvel      |
| Quem os pode ler    | Só tu, nesse telemóvel                    | Só a tua conta: as regras de segurança limitam cada documento ao dono      |
| Saem do telemóvel   | Só se exportares um backup                | Sincronizados com o Firestore                                              |

Com sessão iniciada, os pedidos ao Firebase levam um token do App Check, obtido através do Google Play Integrity,
que confirma que vêm da app verdadeira; o modo convidado nunca faz esse pedido.

Em ambos os modos: sem credenciais bancárias, sem anúncios, sem analytics nem relatórios de erros, bloqueio
opcional da app (impressão digital, rosto ou bloqueio do ecrã). Ao iniciar sessão mais tarde, a app oferece-se
para levar os dados do modo convidado para a conta.

## Instalar

Cada [release](https://github.com/joaoeoneves/fintrack/releases/latest) tem um APK assinado para Android 8.0 ou
mais recente. Para receber atualizações automaticamente, adiciona `https://github.com/joaoeoneves/fintrack` como
app no [Obtainium](https://obtainium.imranr.dev/). A app está em português (pt-PT) e em inglês, com tema escuro,
claro ou do sistema.

Todas as versões são assinadas com a mesma chave. Para confirmar que um APK é o verdadeiro, compara o certificado
de assinatura com esta impressão digital SHA-256 (por exemplo com o
[AppVerifier](https://github.com/soupslurpr/AppVerifier)):

```
com.joaoeoneves.fintrack
DC:37:A1:6A:CB:FF:2A:EB:24:09:0D:F5:2F:98:E7:D2:C5:F2:67:3B:8C:23:88:EF:E5:91:47:7E:E4:F5:ED:8A
```

## Estado do projeto

A FinTrack é um projeto pessoal, usado todos os dias pelo autor e mantido: os erros são corrigidos e a app vai
melhorando, ao seu ritmo. Não há roadmap público nem promessas de funcionalidades. As issues (erros, ideias,
perguntas) são lidas e respondidas, em português ou inglês. Os pull requests são bem-vindos, mas são aplicados à
mão na versão seguinte, com crédito ao autor ([CONTRIBUTING.md](CONTRIBUTING.md)); é também por isso que este
repositório tem um commit por versão.

## Compilar

Precisas do JDK 21 e do Android SDK (`ANDROID_HOME`). Para experimentar só o modo convidado, sem projeto Firebase:

```bash
scripts/ci/placeholder-google-services.sh
./gradlew installDebug
```

Para o início de sessão e a sincronização precisas do teu próprio projeto Firebase: vê "Build it yourself" no
[README em inglês](README.md#build-it-yourself).

## Contribuir e segurança

Lê o [CONTRIBUTING.md](CONTRIBUTING.md) e o [código de conduta](CODE_OF_CONDUCT.md). Problemas de segurança
reportam-se em privado, como explicado no [SECURITY.md](SECURITY.md). As alterações de cada versão estão no
[CHANGELOG.md](CHANGELOG.md) (em inglês).

## Licença

[MIT](LICENSE) © 2026 João Neves. A fonte incluída é a [Inter](https://github.com/rsms/inter), de Rasmus
Andersson, sob a SIL Open Font License 1.1.
