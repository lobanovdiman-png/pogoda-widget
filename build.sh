#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

SDK=/opt/android-sdk
ANDROID_JAR=$SDK/platforms/android-34/android.jar
BT=$SDK/build-tools/35.0.0
JSOUP=libs/jsoup-1.17.2.jar
OUT=build
AAPT2=/usr/bin/aapt2
ZIPALIGN=/usr/bin/zipalign
KEYSTORE=${POGODA_KEYSTORE:-keystore.jks}
KEYSTORE_PASS_FILE=${POGODA_KEYSTORE_PASS_FILE:-.keystore-pass}
KEY_ALIAS=${POGODA_KEY_ALIAS:-pogoda}

rm -rf "$OUT"
mkdir -p "$OUT/compiled" "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$AAPT2" compile --dir res -o "$OUT/compiled/res.zip"
"$AAPT2" link \
  -o "$OUT/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -R "$OUT/compiled/res.zip" \
  --java "$OUT/gen" \
  --auto-add-overlay

javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options \
  -bootclasspath "$ANDROID_JAR" \
  -classpath "$JSOUP" \
  -d "$OUT/classes" \
  $(find src "$OUT/gen" -name '*.java')

(cd "$OUT/classes" && jar cf ../classes.jar .)

"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
  "$OUT/classes.jar" "$JSOUP"

(cd "$OUT" && zip -q -j base.apk dex/classes.dex)

"$ZIPALIGN" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"

if [ -n "${POGODA_KEYSTORE_PASS:-}" ]; then
  STORE_PASS=$POGODA_KEYSTORE_PASS
elif [ -f "$KEYSTORE_PASS_FILE" ]; then
  STORE_PASS=$(cat "$KEYSTORE_PASS_FILE")
elif [ ! -f "$KEYSTORE" ]; then
  STORE_PASS=$(openssl rand -hex 16)
  umask 077
  printf '%s' "$STORE_PASS" > "$KEYSTORE_PASS_FILE"
  echo "Создан новый keystore. Пароль сохранён в $KEYSTORE_PASS_FILE (в git не попадает)."
else
  echo "Ошибка: $KEYSTORE существует, но пароль не найден." >&2
  echo "Задайте POGODA_KEYSTORE_PASS или создайте $KEYSTORE_PASS_FILE." >&2
  exit 1
fi
if [ -z "$STORE_PASS" ]; then
  echo "Ошибка: пустой пароль keystore." >&2
  exit 1
fi

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair \
    -keystore "$KEYSTORE" \
    -storepass "$STORE_PASS" \
    -keypass "$STORE_PASS" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Pogoda Widget, O=DSH, C=RU" >/dev/null 2>&1
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$STORE_PASS" \
  --key-pass "pass:$STORE_PASS" \
  --out "$OUT/Pogoda-Yandex.apk" \
  "$OUT/aligned.apk"

"$BT/apksigner" verify --verbose "$OUT/Pogoda-Yandex.apk" | head -5
ls -lh "$OUT/Pogoda-Yandex.apk"
