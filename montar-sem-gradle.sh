#!/bin/sh
# Gera o APK sem o Android Studio, com pacotes do Ubuntu:
# apt install aapt apksigner dalvik-exchange zipalign libandroid-23-java openjdk-8-jdk-headless
set -e
cd "$(dirname "$0")"
PLAT=/usr/lib/android-sdk/platforms/android-23/android.jar
J8=/usr/lib/jvm/java-8-openjdk-amd64/bin
S=app/src/main; O=build-manual; rm -rf $O; mkdir -p $O/gen $O/cls
aapt package -f -m -0 arsc -J $O/gen -M $S/AndroidManifest.xml -S $S/res -I $PLAT --min-sdk-version 26 --target-sdk-version 34 --version-code 3 --version-name 1.2 -F $O/base.apk
$J8/javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $PLAT -d $O/cls $O/gen/br/pixel/clima/R.java $S/java/br/pixel/clima/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=$O/classes.dex $O/cls
(cd $O && aapt add base.apk classes.dex >/dev/null)
zipalign -f 4 $O/base.apk $O/alinhado.apk
valor() { sed -n "s/^$1=//p" assinatura.properties; }
if [ ! -f assinatura.properties ]; then # sem chave ainda: cria uma, só neste computador
  SENHA=$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')
  printf 'arquivo=local.keystore\napelido=local\nsenha=%s\n' "$SENHA" > assinatura.properties
  keytool -genkeypair -keystore local.keystore -storepass "$SENHA" -keypass "$SENHA" -alias local -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Clima
fi
SENHA=$(valor senha); export SENHA
apksigner sign --ks "$(valor arquivo)" --ks-key-alias "$(valor apelido)" --ks-pass env:SENHA --out clima-em-pixels.apk $O/alinhado.apk
apksigner verify -v clima-em-pixels.apk | grep -E 'v[12] scheme|^Verif'
