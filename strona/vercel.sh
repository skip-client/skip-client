#!/bin/sh
# Vercel odpala to przy kazdym wdrozeniu: kopiuje strone do _site i wpisuje, z jakiego repozytorium ma brac jara.
set -eu
tu=$(cd "$(dirname "$0")" && pwd); cel="$PWD/_site"
rm -rf "$cel"; mkdir -p "$cel"
cp -r "$tu/index.html" "$tu/moduly.js" "$tu/img" "$tu/font" "$cel/"
if [ -n "${VERCEL_GIT_REPO_OWNER:-}" ] && [ -n "${VERCEL_GIT_REPO_SLUG:-}" ]; then
	printf '{"repo":"%s/%s"}\n' "$VERCEL_GIT_REPO_OWNER" "$VERCEL_GIT_REPO_SLUG" > "$cel/repo.json"
	echo "Jar bedzie brany z $VERCEL_GIT_REPO_OWNER/$VERCEL_GIT_REPO_SLUG"
else
	echo "UWAGA: Vercel nie podal nazwy repozytorium, wiec pobieranie nie zadziala. Zaimportuj projekt z GitHuba."
fi
adres=${VERCEL_PROJECT_PRODUCTION_URL:+https://$VERCEL_PROJECT_PRODUCTION_URL/}
sed "s|__ADRES__|$adres|g" "$tu/index.html" > "$cel/index.html"
