# Skip Launcher

Maly program na Windowsa 10 i 11 (64-bit). Instaluje Skip Client z dodatkami, zaklada profil w zwyklym launcherze Minecrafta i go otwiera. Nie loguje i nie widzi hasla.

- Mody leza w `.minecraft/skip-launcher/mods`, wlasne mody gracza w `.minecraft/skip-launcher/moje`. Zwykly folder `mods` nie jest ruszany.
- Na ekranie Graj wybiera sie wersje gry (`wersje.go`). Glowna, 1.21.11, gra w zwyklym `.minecraft`. Kazda inna ma folder `.minecraft/skip-launcher/wersje/<wersja>` i wlasny profil. Na 26.4.1, 1.21.8, 1.21.4, 1.20.1 i 1.8.9 launcher tez dodaje Skip Clienta (jar `skip-client-mc<wersja>-...` z tego samego wydania), a na pozostalych jest Fabric i mody na FPS albo zwykly Minecraft. 1.8.9 korzysta z Legacy Fabric.
- Launchera Minecrafta sam z siebie nie instaluje. Gdy go brakuje, po pobraniu gry pokazuje przycisk: bierze wtedy oficjalny instalator z launcher.mojang.com, sprawdza jego podpis (Microsoft) i go uruchamia.
- Minecrafta 1.21.11 pobiera od Mojangu do zwyklego `.minecraft`, tylko te pliki, ktorych brakuje (`minecraft.go`). Gre wlacza launcher Minecrafta, bo to on sprawdza konto.
- Skip Client bierze z Releases na GitHubie, reszte z Modrinth, Fabrica z meta.fabricmc.net. Kazdy plik ma sprawdzana sume.
- Karta Mody szuka na Modrinth modow, paczek zasobow i shaderow na 1.21.11, dociaga to, czego potrzebuja, i pilnuje aktualizacji (`biblioteka.go`). Mozna tez przeciagnac plik na okno.
- Serwery z gry i dopisane w launcherze sa odpytywane jak na liscie w grze. Przycisk Wejdz zostawia modowi `skip-client/wejdz.txt` z adresem.
- Skin po nicku to publiczne dane z Mojangu. Raport po crashu czytany jest tylko na tym komputerze, nic nie jest wysylane.
- Kopie ustawien leza w `.minecraft/skip-launcher/kopie`. Nie ma w nich swiatow ani modow.
- Log i ustawienia: `%LOCALAPPDATA%\SkipLauncher`.

- Nowa wersje launchera proponuje przyciskiem, sam z siebie niczego nie podmienia.

Wersja jest w `silnik.go`, `zasoby.rc` i `manifest.xml`. Nowy numer na galezi main = nowe wydanie (`.github/workflows/launcher.yml`).

Budowanie (Linux, Go 1.24 i `binutils-mingw-w64-x86-64`): `sh zbuduj.sh`. Wyglad jest w `ui` (motywy na poczatku `scena.js`), lista polecanych w `silnik.go`.
Biblioteki w `lib` maja swoje licencje w plikach LICENSE. Zmiany w go-webview2: DLL ladowana z dysku, brak bialego migniecia okna, bledy obsluguje launcher.
