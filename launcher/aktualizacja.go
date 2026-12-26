package main

import (
	"context"
	"errors"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

// Aktualizacje samego launchera. Nic nie dzieje sie bez klikniecia gracza.

const (
	plikLaunchera     = "Skip-Launcher.exe"
	plikLauncheraMaly = "skip-launcher.exe" // koncowki porownujemy malymi literami
)

// nowsza porownuje wersje typu 1.10.2.
func nowsza(a, b string) bool {
	x, y := strings.Split(a, "."), strings.Split(b, ".")
	for i := 0; i < max(len(x), len(y)); i++ {
		p, q := 0, 0
		if i < len(x) {
			p, _ = strconv.Atoi(x[i])
		}
		if i < len(y) {
			q, _ = strconv.Atoi(y[i])
		}
		if p != q {
			return p > q
		}
	}
	return false
}

func najnowszyLauncher(ctx context.Context) (Plik, error) {
	var l []struct {
		Tag    string  `json:"tag_name"`
		Szkic  bool    `json:"draft"`
		Probna bool    `json:"prerelease"`
		Zasoby []zasob `json:"assets"`
	}
	if err := pobierzJSON(ctx, adresGithub+"/repos/"+RepoModa+"/releases?per_page=50", &l); err != nil {
		return Plik{}, err
	}
	naj := Plik{Wersja: "0"}
	for _, w := range l {
		wersja, nasz := strings.CutPrefix(w.Tag, "launcher-v")
		if !nasz || w.Szkic || w.Probna || !nowsza(wersja, naj.Wersja) {
			continue
		}
		for _, z := range w.Zasoby {
			if z.Name == plikLaunchera && strings.HasPrefix(z.Digest, "sha256:") {
				naj = Plik{"skip-launcher", "Skip Launcher", wersja, z.Name, z.URL, z.Digest, z.Size}
			}
		}
	}
	if naj.Nazwa == "" {
		return Plik{}, blad("brak", errors.New("nie ma wydania launchera"))
	}
	return naj, nil
}

func (s *Silnik) sprawdzLauncher() {
	p, err := najnowszyLauncher(context.Background())
	if err != nil {
		log.Println("nowy launcher:", err)
		return
	}
	if nowsza(p.Wersja, WersjaLaunchera) {
		s.zmien(func(x *Stan) { x.NowyLauncher = p.Wersja })
	}
}

// Zaktualizuj podmienia wlasny plik exe i odpala sie od nowa. Dzialajacego exe nie da sie skasowac, ale da sie zmienic mu nazwe.
func (s *Silnik) Zaktualizuj() bool {
	return s.praca(func(ctx context.Context) error {
		p, err := najnowszyLauncher(ctx)
		if err != nil {
			return err
		}
		if !nowsza(p.Wersja, WersjaLaunchera) {
			s.zmien(func(x *Stan) { x.Etap, x.NowyLauncher = "gotowy", "" })
			return nil
		}
		ja, err := os.Executable()
		if err != nil {
			return blad("zapis", err)
		}
		s.zmien(func(x *Stan) { x.Etap, x.Co = "pobieram", "Skip Launcher" })
		tymczasem := filepath.Join(s.dane, "aktualizacja")
		if err := os.MkdirAll(tymczasem, 0o755); err != nil {
			return blad("zapis", err)
		}
		defer os.RemoveAll(tymczasem)
		var jest int64
		if err := pobierzPlik(ctx, p, plikLauncheraMaly, tymczasem, func(n int64) {
			jest += n
			s.zmien(func(x *Stan) { x.Postep = min(1, float64(jest)/float64(max(1, p.Rozmiar))) })
		}); err != nil {
			return err
		}
		b, err := os.ReadFile(filepath.Join(tymczasem, p.Nazwa)) // folder z exe moze byc na innym dysku, wiec kopia, nie przeniesienie
		os.RemoveAll(tymczasem)
		if err != nil {
			return blad("zapis", err)
		}
		if err := os.WriteFile(ja+".nowy", b, 0o755); err != nil {
			return blad("folder", err)
		}
		_ = os.Remove(ja + ".stary")
		if err := os.Rename(ja, ja+".stary"); err != nil {
			os.Remove(ja + ".nowy")
			return blad("folder", err)
		}
		if err := os.Rename(ja+".nowy", ja); err != nil {
			_ = os.Rename(ja+".stary", ja)
			return blad("folder", err)
		}
		log.Println("aktualizacja do", p.Wersja)
		if err := exec.Command(ja, append([]string{"--po-aktualizacji"}, argumentyRestartu...)...).Start(); err != nil {
			return blad("folder", err)
		}
		s.zmien(func(x *Stan) { x.Etap = "zamykam" })
		time.Sleep(300 * time.Millisecond)
		os.Exit(0)
		return nil
	})
}

// Tylko w testach: --serwer i adres zapisany do pliku mimo okna.
var (
	argumentyRestartu []string
	zapiszAdres       bool
)

// posprzatajPoAktualizacji kasuje poprzednie exe, gdy tamten program juz sie zamknal.
func posprzatajPoAktualizacji() {
	ja, err := os.Executable()
	if err != nil {
		return
	}
	for i := 0; i < 20; i++ {
		if err := os.Remove(ja + ".stary"); err == nil || os.IsNotExist(err) {
			return
		}
		time.Sleep(500 * time.Millisecond)
	}
}
