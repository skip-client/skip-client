package main

import (
	"context"
	"encoding/json"
	"errors"
	"log"
	"os"
	"path/filepath"
	"regexp"
	"slices"
	"strings"
	"sync/atomic"
	"time"
)

// Wersje gry. Glowna korzysta ze zwyklego .minecraft.
// Kazda inna ma swoj folder (swiaty, ustawienia, mody), bo starsza gra potrafi zepsuc swiat i ustawienia z nowszej.

const WersjaSkipa = "1.21.11"

// Na te wersje sa jary Skip Clienta w wydaniu na GitHubie. 1.8.9 ma osobnego Fabrica (Legacy Fabric) i osobne mody.
const WersjaStara = "1.8.9"

var (
	wersjaTeraz atomic.Value
	dobraWersja = regexp.MustCompile(`^\d{1,2}(\.\d{1,2}){1,2}$`)
	polecaneGry = []string{WersjaSkipa, "26.4.1", "1.21.8", "1.21.4", "1.20.1", WersjaStara}
)

func Gra() string {
	if v, _ := wersjaTeraz.Load().(string); v != "" {
		return v
	}
	return WersjaSkipa
}

func glowna() bool               { return Gra() == WersjaSkipa }
func stara() bool                { return Gra() == WersjaStara }
func maSkipa(wersja string) bool { return slices.Contains(polecaneGry, wersja) }
func zeSkipem() bool             { return maSkipa(Gra()) }

// idWersji: nasza wersja z Fabricem w folderze versions.
func idWersji() string {
	if glowna() {
		return "skip-client-" + WersjaSkipa
	}
	return "skip-fabric-" + Gra()
}

func kluczProfilu() string {
	if glowna() {
		return "skip-client"
	}
	return "skip-gra-" + Gra()
}

func nasz(profil string) bool {
	return profil == "skip-client" || strings.HasPrefix(profil, "skip-gra-")
}

// gra to folder, w ktorym dziala wybrana wersja.
func (s *Silnik) gra() string {
	if glowna() {
		return s.mc
	}
	return filepath.Join(s.mc, folderLaunchera, "wersje", Gra())
}

// foldery wszystkich wersji, ktore byly juz wlaczane.
func (s *Silnik) foldery() []string {
	l := []string{s.mc}
	d, _ := os.ReadDir(filepath.Join(s.mc, folderLaunchera, "wersje"))
	for _, f := range d {
		if f.IsDir() && dobraWersja.MatchString(f.Name()) {
			l = append(l, filepath.Join(s.mc, folderLaunchera, "wersje", f.Name()))
		}
	}
	return l
}

type WersjaDoWyboru struct {
	ID       string `json:"id"`
	Skip     bool   `json:"skip"`
	Fabric   bool   `json:"fabric"`
	Jest     bool   `json:"jest"` // juz pobrana
	Polecana bool   `json:"polecana"`
}

type spisWersji struct {
	Gry    []string `json:"gry"` // od najnowszej
	Fabric []string `json:"fabric"`
	kiedy  time.Time
}

func (s *Silnik) wezSpis(ctx context.Context) (spisWersji, error) {
	s.mu.Lock()
	w := s.spis
	s.mu.Unlock()
	if len(w.Gry) > 0 && time.Since(w.kiedy) < time.Hour {
		return w, nil
	}
	var m struct {
		Versions []struct {
			ID   string `json:"id"`
			Type string `json:"type"`
		} `json:"versions"`
	}
	var f []struct {
		Version string `json:"version"`
	}
	err := pobierzJSON(ctx, adresManifestu, &m)
	if err == nil {
		err = pobierzJSON(ctx, adresFabric+"/v2/versions/game", &f)
	}
	plik := filepath.Join(s.dane, "wersje.json")
	if err != nil { // bez internetu wystarczy lista z ostatniego razu
		if b, e := os.ReadFile(plik); e == nil && json.Unmarshal(b, &w) == nil && len(w.Gry) > 0 {
			return w, nil
		}
		return w, err
	}
	w = spisWersji{kiedy: time.Now()}
	for _, v := range m.Versions {
		if v.Type == "release" && dobraWersja.MatchString(v.ID) {
			w.Gry = append(w.Gry, v.ID)
		}
	}
	for _, v := range f {
		if slices.Contains(w.Gry, v.Version) {
			w.Fabric = append(w.Fabric, v.Version)
		}
	}
	if len(w.Gry) == 0 {
		return w, blad("serwer", errors.New("pusta lista wersji"))
	}
	_ = zapisz(plik, w)
	s.mu.Lock()
	s.spis = w
	s.mu.Unlock()
	return w, nil
}

func (s *Silnik) Wersje(ctx context.Context) ([]WersjaDoWyboru, error) {
	w, err := s.wezSpis(ctx)
	if err != nil {
		return nil, err
	}
	l := []WersjaDoWyboru{}
	dodaj := func(id string, polecana bool) {
		l = append(l, WersjaDoWyboru{id, maSkipa(id), maSkipa(id) || slices.Contains(w.Fabric, id), istnieje(s.wGrze("versions/" + id + "/" + id + ".jar")), polecana})
	}
	polecane := slices.Clone(polecaneGry)
	if !slices.Contains(polecane, w.Gry[0]) { // zawsze widac najnowsza
		polecane = slices.Insert(polecane, 1, w.Gry[0])
	}
	for _, id := range polecane {
		if slices.Contains(w.Gry, id) {
			dodaj(id, true)
		}
	}
	for _, id := range w.Gry {
		if !slices.Contains(polecane, id) {
			dodaj(id, false)
		}
	}
	return l, nil
}

// WybierzWersje przelacza caly launcher: mody, screeny, serwery i kopie sa odtad z folderu tej wersji.
func (s *Silnik) WybierzWersje(ctx context.Context, id string) error {
	if !dobraWersja.MatchString(id) {
		return blad("brak", errors.New("zla wersja: "+id))
	}
	fabric := maSkipa(id)
	if !fabric {
		w, err := s.wezSpis(ctx)
		if err != nil {
			return err
		}
		if !slices.Contains(w.Gry, id) {
			return blad("brak", errors.New("Mojang nie ma wersji "+id))
		}
		fabric = slices.Contains(w.Fabric, id)
	}
	if !s.bib.mu.TryLock() { // wlasnie cos sie wgrywa do starej wersji
		return blad("zajete", errors.New("trwa wgrywanie"))
	}
	defer s.bib.mu.Unlock()
	s.mu.Lock()
	if s.zajety {
		s.mu.Unlock()
		return blad("zajete", errors.New("trwa pobieranie"))
	}
	wersjaTeraz.Store(id)
	s.mu.Unlock()
	s.bib.now.Lock()
	s.bib.nowe = map[string]wersjaModrinth{}
	s.bib.now.Unlock()
	s.zmien(func(x *Stan) {
		x.Ust.Wersja, x.Ust.Fabric = id, fabric
		x.Etap, x.Co, x.Blad, x.Szczegol, x.Uwagi, x.Awaria = "gotowy", "", "", "", nil, nil
		s.zapiszUstawienia()
		s.odczytajDysk()
	})
	log.Println("wersja gry:", id, "fabric:", fabric)
	return nil
}

func (s *Silnik) fabric() bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	return zeSkipem() || s.stan.Ust.Fabric
}

// przygotujFolder: nowa wersja dostaje liste serwerow, a nowsza od naszej takze ustawienia. Starsza by ich nie zrozumiala.
func (s *Silnik) przygotujFolder() error {
	if glowna() {
		return nil
	}
	if zeSkipem() {
		s.skopiujSkipa()
	}
	nowy := !istnieje(s.gra())
	if err := os.MkdirAll(s.gra(), 0o755); err != nil {
		return blad("zapis", err)
	}
	if !nowy {
		return nil
	}
	co := []string{"servers.dat"}
	if nowsza(Gra(), WersjaSkipa) {
		co = append(co, "options.txt")
	}
	for _, n := range co {
		if b, err := os.ReadFile(filepath.Join(s.mc, n)); err == nil {
			_ = zapiszBajty(filepath.Join(s.gra(), n), b)
		}
	}
	return nil
}

// skopiujSkipa: za pierwszym razem ustawienia Skip Clienta sa takie same jak na glownej wersji. Muzyki nie kopiujemy, bo potrafi zajac kilka GB.
func (s *Silnik) skopiujSkipa() {
	cel := filepath.Join(s.gra(), "config", "skip-client.properties")
	b, err := os.ReadFile(filepath.Join(s.mc, "config", "skip-client.properties"))
	if err != nil || istnieje(cel) {
		return
	}
	skad := filepath.Join(s.mc, "skip-client")
	_ = filepath.WalkDir(skad, func(p string, d os.DirEntry, err error) error {
		if err != nil {
			return nil
		}
		n, _ := filepath.Rel(skad, p)
		if d.IsDir() {
			if n == "music" {
				return filepath.SkipDir
			}
			return nil
		}
		i, err := d.Info()
		if err != nil || !i.Mode().IsRegular() || i.Size() > 20<<20 || n == "czas.txt" || n == "wejdz.txt" || istnieje(filepath.Join(s.gra(), "skip-client", n)) {
			return nil
		}
		if t, err := os.ReadFile(p); err == nil {
			_ = zapiszBajty(filepath.Join(s.gra(), "skip-client", n), t)
		}
		return nil
	})
	if err := zapiszBajty(cel, b); err != nil {
		log.Println("kopia ustawien Skip Clienta:", err)
	}
}
