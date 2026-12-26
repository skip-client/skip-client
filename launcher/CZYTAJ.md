# Skip Launcher

Maly program na Windowsa 10 i 11 (64-bit). Instaluje Skip Client z dodatkami, zaklada profil w zwyklym launcherze Minecrafta i go otwiera. Nie loguje i nie widzi hasla.

- Mody leza w `.minecraft/skip-launcher/mods`, wlasne mody gracza w `.minecraft/skip-launcher/moje`. Zwykly folder `mods` nie jest ruszany.
- Skip Client bierze z Releases na GitHubie, reszte z Modrinth, Fabrica z meta.fabricmc.net. Kazdy plik ma sprawdzana sume.
- Log i ustawienia: `%LOCALAPPDATA%\SkipLauncher`.

- Nowa wersje launchera proponuje przyciskiem, sam z siebie niczego nie podmienia.

Wersja jest w `silnik.go`, `zasoby.rc` i `manifest.xml`. Nowy numer na galezi main = nowe wydanie (`.github/workflows/launcher.yml`).

Budowanie (Linux, Go 1.24 i `binutils-mingw-w64-x86-64`): `sh zbuduj.sh`. Wyglad jest w `ui`, lista dodatkow w `silnik.go`.
Biblioteki w `lib` maja swoje licencje w plikach LICENSE. Zmiany w go-webview2: DLL ladowana z dysku, brak bialego migniecia okna, bledy obsluguje launcher.
