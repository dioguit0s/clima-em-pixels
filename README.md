# Clima em pixels

Widget de clima para Android com cenas em pixel art animadas. Mostra a previsão de cada hora do dia, e a arte muda com o tempo, a hora e a temperatura.

![Oito cenas do widget: amanhecer, calor, nublado, chuva, tempestade, entardecer, noite e neve](docs/previa.gif)

*Prévia com dados de exemplo.*

**[Baixar a versão mais nova](../../releases/latest)** e seguir o [passo a passo da instalação](#como-instalar). Não precisa saber programar.

## O que ele faz

- **Widget na tela inicial:** cidade, estado do tempo, temperatura e um gráfico das 24 horas. Tocar numa barra mostra aquela hora por cerca de 2 minutos. Tocar na cena abre o app.
- **Cenas para cada tempo:** céu limpo, entre nuvens, nublado, neblina, chuva, tempestade e neve, com amanhecer, dia, entardecer e noite.
- **A temperatura muda a arte:** até 12° há neve no morro e fumaça na chaminé. A partir de 28° entram as cores quentes, o guarda-sol e, à noite, os vaga-lumes.
- **Localização:** segue a posição aproximada do celular, ou uma cidade escolhida à mão.
- **App:** a mesma cena em movimento contínuo. Dá para arrastar pelas horas e testar todas as artes.

No gráfico, a barra mais alta é a hora mais quente. Barra pontilhada quer dizer chance de chuva de 50% ou mais.

## Como instalar

Precisa de Android 8 ou mais novo.

1. No celular, abra a página de [Releases](../../releases/latest) e baixe o arquivo `clima-em-pixels.apk`. Não precisa de conta no GitHub.
2. Abra o arquivo baixado. O Android vai avisar que o app não vem da Play Store: permita a instalação para o navegador ou gerenciador de arquivos que você usou.
3. Abra o **Clima em pixels** e permita a localização. Se preferir, negue e toque em **Mudar cidade**.
4. Na tela inicial, segure o dedo num espaço vazio, toque em **Widgets**, procure **Clima em pixels** e arraste para a tela. Depois dá para redimensionar.
5. Opcional: para o widget trocar de cidade com o app fechado, toque em **Atualizar a cidade com o app fechado** e escolha **Permitir o tempo todo**.

### Atualizar

Instale o APK novo por cima do antigo, sem desinstalar. Se o Android disser que os pacotes conflitam, o APK foi assinado com outra chave: desinstale o antigo primeiro.

### Se algo não funcionar

| O que acontece | O que fazer |
| --- | --- |
| "Sem previsão" no widget | Confira a internet e abra o app uma vez. |
| A cidade não muda | Veja se a localização do celular está ligada e se o app tem a permissão. |
| O widget demora a atualizar | O Android pode atrasar atualizações para poupar bateria. Abrir o app atualiza na hora se a previsão tiver mais de 25 minutos. |
| O tempo não bate com o céu | A previsão vem de modelos, não de uma observação do momento. Veja [Dados e privacidade](#dados-e-privacidade). |

## Dados e privacidade

- A previsão e a busca de cidades vêm da [Open-Meteo](https://open-meteo.com/), sem chave de acesso.
- O app pede só a localização aproximada. As coordenadas são arredondadas para cerca de 1 km antes de ir para a Open-Meteo.
- O nome da cidade vem do serviço de endereços do próprio Android.
- A cidade e a última previsão ficam guardadas no aparelho. O app não tem conta, anúncio nem coleta de uso.

## Como o código está organizado

Java puro, sem bibliotecas externas, em `app/src/main/java/br/pixel/clima/`:

| Arquivo | O que faz |
| --- | --- |
| `Cena.java` | Desenha a arte por código, com 6 cores e dithering ordenado. Não depende do Android, então serve de base para outras plataformas. |
| `Clima.java` | Busca a previsão, traduz os códigos de tempo e guarda os dados no aparelho. |
| `Local.java` | Encontra a posição aproximada e o nome da cidade. |
| `WidgetClima.java` | O widget. A tela inicial não roda código do app, por isso a animação é um ciclo de 16 quadros prontos, de 2,7 segundos. |
| `TelaClima.java` e `VistaClima.java` | A tela do app e a cena em movimento contínuo. |

## Gerar o APK

**No Ubuntu, sem Android Studio** (é como o APK da release foi feito):

```sh
sudo apt install aapt apksigner dalvik-exchange zipalign libandroid-23-java openjdk-8-jdk-headless
sh montar-sem-gradle.sh
```

O resultado é `clima-em-pixels.apk`, na raiz do projeto.

**No Android Studio:** abra a pasta do projeto. Os arquivos do Gradle estão prontos, mas essa forma ainda não foi testada.

### Chave de assinatura

O Android só atualiza um app por cima do outro se os dois tiverem a mesma chave. A chave não fica no repositório. Quem tem a chave original coloca o arquivo dela e o `assinatura.properties` na raiz do projeto, no formato de `assinatura.exemplo.properties`. Sem eles, o script cria uma chave nova, e o APK não instala por cima do da release.

## Versões

As mudanças de cada versão estão no [CHANGELOG.md](CHANGELOG.md), e os APKs em [Releases](../../releases).

## Autoria

Projeto de [@dioguit0s](https://github.com/dioguit0s), feito com a ajuda do Claude.
