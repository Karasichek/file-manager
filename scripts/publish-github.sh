#!/usr/bin/env bash
#
# Публикация репозитория на GitHub и настройка секретов для сборки релизов.
#
# Требуется gh CLI (https://cli.github.com) и авторизация:
#   export GH_TOKEN=<personal access token>   # scopes: repo, workflow
#
# Секреты берутся из .release-signing/ (создаётся скриптом scripts/generate-signing-key.sh).
#
set -euo pipefail

REPO_SLUG="${REPO_SLUG:-Karasichek/file-manager}"
REPO_URL="${REPO_URL:-https://github.com/${REPO_SLUG}.git}"
RELEASE_TAG="${RELEASE_TAG:-v1.0.0}"
SIGN_DIR=".release-signing"

cd "$(dirname "$0")/.."

if ! command -v gh >/dev/null 2>&1; then
  echo "Ошибка: не найден gh CLI — https://cli.github.com" >&2
  exit 1
fi

if [ -z "${GH_TOKEN:-}" ] && ! gh auth status >/dev/null 2>&1; then
  echo "Ошибка: нет авторизации. Выполните 'gh auth login' или задайте GH_TOKEN." >&2
  exit 1
fi

if [ ! -f "${SIGN_DIR}/release.keystore.b64" ] || [ ! -f "${SIGN_DIR}/credentials.env" ]; then
  echo "Ошибка: нет ${SIGN_DIR}/. Запустите scripts/generate-signing-key.sh." >&2
  exit 1
fi

echo "==> Настраиваю remote"
if git remote get-url origin >/dev/null 2>&1; then
  git remote set-url origin "${REPO_URL}"
else
  git remote add origin "${REPO_URL}"
fi

echo "==> Пушу main"
git push -u origin main

echo "==> Задаю секреты для сборки релизов"
gh secret set RELEASE_STORE_BASE64 --repo "${REPO_SLUG}" < "${SIGN_DIR}/release.keystore.b64"
# shellcheck disable=SC1090
source "${SIGN_DIR}/credentials.env"
gh secret set RELEASE_STORE_PASSWORD --repo "${REPO_SLUG}" --body "${RELEASE_STORE_PASSWORD}"
gh secret set RELEASE_KEY_ALIAS --repo "${REPO_SLUG}" --body "${RELEASE_KEY_ALIAS}"
gh secret set RELEASE_KEY_PASSWORD --repo "${REPO_SLUG}" --body "${RELEASE_KEY_PASSWORD}"

echo "==> Публикую релиз ${RELEASE_TAG}"
git tag -f "${RELEASE_TAG}" -m "Release ${RELEASE_TAG}"
git push origin "${RELEASE_TAG}"

# Не печатаем URL с токеном, если он попал в адрес remote
SAFE_URL="${REPO_URL/\/\/[^@]*@/\/\/***@}"

cat <<EOF

Готово:
  main      -> ${SAFE_URL}
  релиз     -> ${RELEASE_TAG} (workflow .github/workflows/release.yml соберёт подписанный APK)

Сборка пойдёт на https://github.com/${REPO_SLUG}/actions
EOF
