#!/usr/bin/env bash
#
# Генерация ключа подписи релизов.
#
# Создаёт release.keystore и .release-signing/ с base64-ключом и паролями.
# Ничего из этого не попадает в git (см. .gitignore) — секреты передаются
# в GitHub Secrets скриптом scripts/publish-github.sh.
#
# ВНИМАНИЕ: потерянный ключ = невозможность выпустить обновление,
# которое установится поверх уже выпущенного. Храните копию отдельно.
#
set -euo pipefail

cd "$(dirname "$0")/.."

ALIAS="${RELEASE_KEY_ALIAS:-zalith-filemanager}"
VALIDITY="${RELEASE_VALIDITY_DAYS:-10950}"

if [ -f release.keystore ]; then
  echo "release.keystore уже существует. Удалите его, если хотите выпустить новый ключ." >&2
  exit 1
fi

STORE_PASS="$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)"
KEY_PASS="$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)"

keytool -genkeypair -v \
  -keystore release.keystore \
  -alias "${ALIAS}" \
  -keyalg RSA \
  -keysize 2048 \
  -validity "${VALIDITY}" \
  -storetype PKCS12 \
  -storepass "${STORE_PASS}" \
  -keypass "${KEY_PASS}" \
  -dname "CN=Zalith File Manager, OU=Open Source, O=Karasichek, C=RU"

mkdir -p .release-signing
printf 'RELEASE_STORE_PASSWORD=%s\nRELEASE_KEY_ALIAS=%s\nRELEASE_KEY_PASSWORD=%s\n' \
  "${STORE_PASS}" "${ALIAS}" "${KEY_PASS}" > .release-signing/credentials.env
base64 -w0 release.keystore > .release-signing/release.keystore.b64

echo
echo "Готово:"
echo "  release.keystore                     — ключ подписи"
echo "  .release-signing/credentials.env     — пароли (не коммитить)"
echo "  .release-signing/release.keystore.b64 — ключ для GitHub Secret"
