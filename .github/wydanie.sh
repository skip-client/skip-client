#!/usr/bin/env bash
# Robi wydanie na GitHubie: jar + paczka mods (zip). Strona sama bierze pliki z najnowszego wydania. Odpala to build.yml.
set -euo pipefail
wersja=$(sed -n 's/^version=//p' gradle.properties | tr -d '\r'); tag="v$wersja"
jar="build/libs/skip-client-$wersja.jar"; zip="skip-client-$wersja-mods.zip"
[ -f "$jar" ] || { echo "::error::Nie ma pliku $jar"; exit 1; }
rm -rf _wydanie _paczka; mkdir _wydanie _paczka

cp build/libs/mods/*.jar _paczka/ 2>/dev/null || cp "$jar" _paczka/
cat > _paczka/CZYTAJ.txt <<TXT
Skip Client $wersja, Minecraft 1.21.11 (Fabric)

Przenieś wszystkie pliki .jar z tej paczki do folderu mods w grze.
Menu otwiera prawy Shift.

Skip Client:   https://github.com/$GITHUB_REPOSITORY
Fabric API:    https://github.com/FabricMC/fabric-api (licencja Apache 2.0)
ViaFabricPlus: https://github.com/ViaVersion/ViaFabricPlus (licencja GPL 3.0, tam jest kod źródłowy)
TXT
(cd _paczka && zip -q -X "../_wydanie/$zip" ./*)
cp "$jar" _wydanie/
inne="26.4.1 1.21.8 1.21.4 1.20.1 1.8.9"
for w in $inne; do cp "build/inne/skip-client-mc$w-$wersja.jar" _wydanie/; done
cp "build/inne/skip-client-forge-mc1.8.9-$wersja.jar" _wydanie/

online=false; grep -qE '^[[:space:]]*https?://' src/main/resources/assets/skip-client/online.txt && online=true
microsoft=false; grep -qiE '^[[:space:]]*[0-9a-f]{8}-[0-9a-f-]{27}' src/main/resources/assets/skip-client/microsoft.txt && microsoft=true
dane=$(jq -cn --argjson online "$online" --argjson microsoft "$microsoft" --arg sha256 "$(sha256sum "$jar" | cut -d' ' -f1)" \
  --argjson mody "$(ls _paczka/*.jar | sed 's|.*/||; s|\.jar$||' | jq -R . | jq -s .)" '$ARGS.named')
zmiany=$(awk -v w="## $wersja" '$0==w{p=1;next} /^## /{p=0} p' ZMIANY.md 2>/dev/null || true)
cat > _notatki.md <<TXT
$zmiany

Windows: najprościej przez launcher ze strony https://skip-client.vercel.app, sam dobierze pliki do wersji gry.

Ręcznie na Minecraft 1.21.11: pobierz \`$zip\`, rozpakuj i wrzuć pliki do folderu \`mods\`. Na inne wersje jest osobny jar z numerem gry w nazwie, np. \`skip-client-mc1.20.1-$wersja.jar\`. Na 26.4.1, 1.21.8, 1.21.4 i 1.20.1 potrzebny jest do niego Fabric i Fabric API, a na 1.8.9 sam Legacy Fabric. Na Forge 1.8.9 jest \`skip-client-forge-mc1.8.9-$wersja.jar\`.

<!--skip $dane -->
TXT
rm -rf _paczka

if gh release view "$tag" > /dev/null 2>&1; then
  gh release upload "$tag" _wydanie/* --clobber
  gh release edit "$tag" --notes-file _notatki.md --latest
else
  gh release create "$tag" _wydanie/* --title "Skip Client $wersja" --notes-file _notatki.md --target "$GITHUB_SHA" --latest
fi
