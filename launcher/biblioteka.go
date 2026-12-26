package main

import (
	"archive/zip"
	"bytes"
	"context"
	"crypto/sha512"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log"
	"net/http"
	"net/url"
	"os"
	"path"
	"path/filepath"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

// Biblioteka: mody, paczki zasobow i shadery, ktore gracz sam wybral z Modrinth albo przeciagnal na okno.

const wylaczony = ".disabled"

// Moj to jedna rzecz dolozona przez gracza. Zapisuja sie tylko pola znane z Modrinth, reszta jest czytana z dysku.
type Moj struct {
	Plik
	Typ       string   `json:"typ"` // mod, resourcepack, shader
	Slug      string   `json:"slug"`
	Ikona     string   `json:"ikona"`
	Potrzebne []string `json:"potrzebne,omitempty"` // projekty dociagniete razem z nim
	Dociag    bool     `json:"dociag,omitempty"`    // sam jest tylko czyims dodatkiem
	Wlaczony  bool     `json:"wlaczony"`
	Obcy      bool     `json:"obcy,omitempty"` // wrzucony recznie, launcher nie zna projektu
	Nowa      string   `json:"nowa,omitempty"`
}

type Biblioteka struct {
	s   *Silnik
	mu  sync.Mutex // jedna instalacja naraz
	now sync.Mutex
	// nowe wersje znalezione na Modrinth, po nazwie pliku
	nowe map[string]wersjaModrinth
}

var koncowki = map[string]string{"mod": ".jar", "resourcepack": ".zip", "shader": ".zip"}

// loader: nazwa, pod ktora Modrinth trzyma pliki tego rodzaju na wybrana wersje gry.
func loader(typ string) string {
	switch {
	case typ == "resourcepack":
		return "minecraft"
	case typ == "shader":
		return "iris"
	case stara():
		return "legacy-fabric"
	}
	return "fabric"
}

func (b *Biblioteka) folder(typ string) string {
	switch typ {
	case "resourcepack":
		return filepath.Join(b.s.gra(), "resourcepacks")
	case "shader":
		return filepath.Join(b.s.gra(), "shaderpacks")
	}
	return b.s.folder("moje")
}

func (b *Biblioteka) spis() (l []Moj) {
	if d, err := os.ReadFile(b.s.folder("moje.json")); err == nil {
		if err := json.Unmarshal(d, &l); err != nil {
			log.Println("moje.json:", err)
		}
	}
	return
}

func (b *Biblioteka) zapiszSpis(l []Moj) error { return zapisz(b.s.folder("moje.json"), l) }

func istnieje(p string) bool { _, err := os.Stat(p); return err == nil }

// Lista laczy spis z tym, co naprawde lezy w folderach.
func (b *Biblioteka) Lista() []Moj {
	l, znane := []Moj{}, map[string]bool{}
	b.now.Lock()
	defer b.now.Unlock()
	aktywne := b.aktywne()
	for _, m := range b.spis() {
		if koncowki[m.Typ] == "" || !bezpiecznaNazwa(m.Nazwa, koncowki[m.Typ]) {
			continue
		}
		p := filepath.Join(b.folder(m.Typ), m.Nazwa)
		switch {
		case istnieje(p):
			m.Wlaczony = m.Typ == "mod" || aktywne[m.Nazwa]
		case m.Typ == "mod" && istnieje(p+wylaczony):
			m.Wlaczony = false
		default:
			continue // gracz skasowal plik sam
		}
		if w, jest := b.nowe[m.Nazwa]; jest {
			m.Nowa = w.Numer
		}
		znane[strings.ToLower(m.Nazwa)] = true
		l = append(l, m)
	}
	d, _ := os.ReadDir(b.folder("mod"))
	for _, f := range d {
		n := strings.TrimSuffix(f.Name(), wylaczony)
		if f.IsDir() || znane[strings.ToLower(n)] || !bezpiecznaNazwa(n, ".jar") {
			continue
		}
		o := opisJara(filepath.Join(b.folder("mod"), f.Name()))
		m := Moj{Plik: Plik{Tytul: o.Nazwa, Wersja: o.Wersja, Nazwa: n}, Typ: "mod", Wlaczony: n == f.Name(), Obcy: true, Ikona: "jar:" + n}
		if m.Tytul == "" {
			m.Tytul = strings.TrimSuffix(n, ".jar")
		}
		if w, jest := b.nowe[n]; jest {
			m.Nowa = w.Numer
		}
		l = append(l, m)
	}
	sort.SliceStable(l, func(i, j int) bool {
		if l[i].Dociag != l[j].Dociag {
			return !l[i].Dociag
		}
		return strings.ToLower(l[i].Tytul) < strings.ToLower(l[j].Tytul)
	})
	return l
}

// ---------- szukanie ----------

type Trafienie struct {
	Projekt  string `json:"project_id"`
	Slug     string `json:"slug"`
	Tytul    string `json:"title"`
	Opis     string `json:"description"`
	Autor    string `json:"author"`
	Ikona    string `json:"icon_url"`
	Pobrania int64  `json:"downloads"`
}

func (b *Biblioteka) Szukaj(ctx context.Context, typ, co string, od int) (any, error) {
	if koncowki[typ] == "" {
		return nil, blad("inny", errors.New("nieznany typ: "+typ))
	}
	f := [][]string{{"project_type:" + typ}, {"versions:" + Gra()}}
	if typ != "resourcepack" {
		f = append(f, []string{"categories:" + loader(typ)})
	}
	if typ == "mod" { // mody tylko na serwer nic by graczowi nie daly
		f = append(f, []string{"client_side:required", "client_side:optional"})
	}
	facety, _ := json.Marshal(f)
	q := url.Values{"query": {co}, "facets": {string(facety)}, "limit": {"24"}, "offset": {strconv.Itoa(max(0, min(od, 2000)))}, "index": {"relevance"}}
	if co == "" {
		q.Set("index", "downloads")
	}
	var o struct {
		Trafienia []Trafienie `json:"hits"`
		Razem     int         `json:"total_hits"`
	}
	if err := pobierzJSON(ctx, adresModrinth+"/v2/search?"+q.Encode(), &o); err != nil {
		return nil, err
	}
	if o.Trafienia == nil {
		o.Trafienia = []Trafienie{}
	}
	return map[string]any{"trafienia": o.Trafienia, "razem": o.Razem}, nil
}

type projektModrinth struct {
	ID    string `json:"id"`
	Slug  string `json:"slug"`
	Tytul string `json:"title"`
	Ikona string `json:"icon_url"`
	Typ   string `json:"project_type"`
}

func projekt(ctx context.Context, id string) (p projektModrinth, err error) {
	err = pobierzJSON(ctx, adresModrinth+"/v2/project/"+url.PathEscape(id), &p)
	if err == nil && p.ID == "" {
		err = blad("serwer", errors.New("dziwna odpowiedz o projekcie "+id))
	}
	return
}

func zKatalogu(slug string) *Dodatek {
	for i := range katalog {
		if katalog[i].ID == slug {
			return &katalog[i]
		}
	}
	return nil
}

// ---------- instalowanie ----------

// Wgraj doklada projekt razem z tym, czego potrzebuje. To, co launcher i tak ma w Polecanych, tylko wlacza.
func (b *Biblioteka) Wgraj(ctx context.Context, id string) error {
	b.mu.Lock()
	defer b.mu.Unlock()
	return b.wgraj(ctx, id)
}

func (b *Biblioteka) wgraj(ctx context.Context, id string) error {
	postep := func(p float64) {
		b.s.zmien(func(x *Stan) {
			n := map[string]float64{}
			for k, v := range x.Pobrania {
				n[k] = v
			}
			if p < 0 {
				delete(n, id)
			} else {
				n[id] = p
			}
			x.Pobrania = n
		})
	}
	postep(0)
	defer postep(-1)

	pr, err := projekt(ctx, id)
	if err != nil {
		return err
	}
	if d := zKatalogu(pr.Slug); d != nil {
		b.s.ustaw(Ustawienia{Dodatki: map[string]bool{d.ID: true}})
		return nil
	}
	if pr.Slug == fabricAPI.ID {
		return nil // launcher instaluje go zawsze
	}
	if koncowki[pr.Typ] == "" {
		return blad("typ", errors.New("nie umiem wgrac: "+pr.Typ))
	}

	spis := b.spis()
	mam := map[string]string{} // projekt -> tytul
	for _, m := range spis {
		if istnieje(filepath.Join(b.folder(m.Typ), m.Nazwa)) {
			mam[m.Projekt] = m.Tytul
		}
	}
	for _, p := range b.s.instalacja().Pliki {
		mam[p.Projekt] = p.Tytul
	}

	w, err := najnowszaTypu(ctx, pr.ID, pr.Typ)
	if err != nil {
		return err
	}
	nowe := []Moj{{Plik: w.plikTypu(pr.Tytul, koncowki[pr.Typ]), Typ: pr.Typ, Slug: pr.Slug, Ikona: pr.Ikona, Wlaczony: true}}
	wersje := []wersjaModrinth{w}
	wlacz := map[string]bool{}
	if pr.Typ == "shader" {
		wlacz["iris"] = true
	}
	for i := 0; i < len(nowe) && i < 25; i++ {
		for _, z := range wersje[i].Zaleznos {
			if z.Rodzaj == "incompatible" && z.Projekt != "" && mam[z.Projekt] != "" && pr.Typ == "mod" {
				return blad("kloci:"+mam[z.Projekt], fmt.Errorf("%s nie dziala razem z %s", nowe[i].Tytul, mam[z.Projekt]))
			}
			if z.Rodzaj != "required" || nowe[i].Typ != "mod" {
				continue
			}
			var dw wersjaModrinth
			if z.Projekt == "" { // zaleznosc podana sama wersja
				if z.Wersja == "" || pobierzJSON(ctx, adresModrinth+"/v2/version/"+url.PathEscape(z.Wersja), &dw) != nil {
					continue
				}
				z.Projekt = dw.Projekt
			}
			nowe[i].Potrzebne = append(nowe[i].Potrzebne, z.Projekt)
			if mam[z.Projekt] != "" || slicesMa(nowe, z.Projekt) {
				continue
			}
			dp, err := projekt(ctx, z.Projekt)
			if err != nil {
				return err
			}
			if d := zKatalogu(dp.Slug); d != nil {
				wlacz[d.ID] = true
				continue
			}
			if dp.Slug == fabricAPI.ID {
				continue
			}
			if dw, err = najnowszaTypu(ctx, dp.ID, "mod"); err != nil {
				return err
			}
			nowe = append(nowe, Moj{Plik: dw.plikTypu(dp.Tytul, ".jar"), Typ: "mod", Slug: dp.Slug, Ikona: dp.Ikona, Dociag: true, Wlaczony: true})
			wersje = append(wersje, dw)
		}
	}

	var razem, jest int64
	for _, n := range nowe {
		razem += max(1, n.Rozmiar)
	}
	for i := range nowe {
		n := &nowe[i]
		if n.Projekt == "" {
			n.Projekt = pr.ID
		}
		f := b.folder(n.Typ)
		if err := os.MkdirAll(f, 0o755); err != nil {
			return blad("zapis", err)
		}
		ostatnio := time.Time{}
		if !zgadza(filepath.Join(f, n.Nazwa), n.Suma) {
			if err := pobierzPlik(ctx, n.Plik, koncowki[n.Typ], f, func(k int64) {
				jest += k
				if time.Since(ostatnio) > 80*time.Millisecond {
					ostatnio = time.Now()
					postep(min(1, float64(jest)/float64(razem)))
				}
			}); err != nil {
				return err
			}
		}
		// stara wersja tego samego projektu znika dopiero teraz
		for j, m := range spis {
			if m.Projekt != n.Projekt {
				continue
			}
			n.Dociag = n.Dociag && m.Dociag
			if m.Nazwa != n.Nazwa {
				if err := b.skasuj(m); err != nil {
					return err
				}
				if m.Typ == "resourcepack" {
					b.paczka(m.Nazwa, n.Nazwa)
				}
			} else {
				os.Remove(filepath.Join(f, m.Nazwa+wylaczony))
			}
			spis = append(spis[:j], spis[j+1:]...)
			break
		}
		spis = append(spis, *n)
		b.now.Lock()
		delete(b.nowe, n.Nazwa)
		b.now.Unlock()
	}
	if err := b.zapiszSpis(spis); err != nil {
		return blad("zapis", err)
	}
	if len(wlacz) > 0 {
		b.s.ustaw(Ustawienia{Dodatki: wlacz})
	}
	switch pr.Typ {
	case "resourcepack":
		b.paczka("", nowe[0].Nazwa)
	case "shader":
		b.shader(nowe[0].Nazwa)
	}
	return nil
}

func slicesMa(l []Moj, projekt string) bool {
	for _, m := range l {
		if m.Projekt == projekt {
			return true
		}
	}
	return false
}

func (b *Biblioteka) skasuj(m Moj) error {
	if !bezpiecznaNazwa(m.Nazwa, koncowki[m.Typ]) {
		return nil
	}
	p := filepath.Join(b.folder(m.Typ), m.Nazwa)
	for _, x := range []string{p, p + wylaczony} {
		if err := os.Remove(x); err != nil && !os.IsNotExist(err) {
			return blad("zajety", err)
		}
	}
	return nil
}

func (b *Biblioteka) znajdz(typ, nazwa string) (Moj, bool) {
	for _, m := range b.Lista() {
		if m.Typ == typ && m.Nazwa == nazwa {
			return m, true
		}
	}
	return Moj{}, false
}

// Usun kasuje plik i to, co przyszlo tylko z jego powodu.
func (b *Biblioteka) Usun(typ, nazwa string) error {
	b.mu.Lock()
	defer b.mu.Unlock()
	m, jest := b.znajdz(typ, nazwa)
	if !jest {
		return nil
	}
	if err := b.skasuj(m); err != nil {
		return err
	}
	switch typ {
	case "resourcepack":
		b.paczka(nazwa, "")
	case "shader":
		if b.aktywne()[nazwa] {
			b.shader("")
		}
	}
	var spis []Moj
	for _, x := range b.spis() {
		if x.Typ != typ || x.Nazwa != nazwa {
			spis = append(spis, x)
		}
	}
	for zmiana := true; zmiana; {
		zmiana = false
		trzeba := map[string]bool{}
		for _, x := range spis {
			for _, p := range x.Potrzebne {
				trzeba[p] = true
			}
		}
		for i, x := range spis {
			if x.Dociag && !trzeba[x.Projekt] {
				if err := b.skasuj(x); err != nil {
					return err
				}
				spis, zmiana = append(spis[:i], spis[i+1:]...), true
				break
			}
		}
	}
	if err := b.zapiszSpis(spis); err != nil {
		return blad("zapis", err)
	}
	return nil
}

// Przelacz: mod dostaje koncowke .disabled, paczka i shader sa wlaczane w ustawieniach gry.
func (b *Biblioteka) Przelacz(typ, nazwa string, wlacz bool) error {
	b.mu.Lock()
	defer b.mu.Unlock()
	if _, jest := b.znajdz(typ, nazwa); !jest {
		return blad("brak", errors.New("nie ma "+nazwa))
	}
	switch typ {
	case "resourcepack":
		if wlacz {
			return b.paczka("", nazwa)
		}
		return b.paczka(nazwa, "")
	case "shader":
		if !wlacz {
			nazwa = ""
		} else {
			b.s.ustaw(Ustawienia{Dodatki: map[string]bool{"iris": true}})
		}
		return b.shader(nazwa)
	}
	p := filepath.Join(b.folder(typ), nazwa)
	z, na := p, p+wylaczony
	if wlacz {
		z, na = na, z
	}
	if istnieje(na) {
		return nil
	}
	if err := os.Rename(z, na); err != nil {
		return blad("zajety", err)
	}
	return nil
}

// Podwojne: gdy Polecane zaczely dociagac mod, ktory gracz mial osobno, zostaje ten z Polecanych.
func (b *Biblioteka) Podwojne(pliki []Plik) {
	b.mu.Lock()
	defer b.mu.Unlock()
	nasze := map[string]bool{}
	for _, p := range pliki {
		nasze[p.Projekt] = true
	}
	var spis []Moj
	zmiana := false
	for _, m := range b.spis() {
		if m.Typ == "mod" && nasze[m.Projekt] && b.skasuj(m) == nil {
			zmiana = true
			continue
		}
		spis = append(spis, m)
	}
	if zmiana {
		_ = b.zapiszSpis(spis)
	}
}

// ---------- aktualizacje ----------

// Sprawdz pyta Modrinth o nowsze wersje wszystkiego, takze jarow wrzuconych recznie (poznaje je po sumie pliku).
func (b *Biblioteka) Sprawdz(ctx context.Context) error {
	nowe := map[string]wersjaModrinth{}
	for typ := range koncowki {
		sumy := map[string]string{} // suma -> nazwa
		var l []string
		for _, m := range b.Lista() {
			if m.Typ != typ {
				continue
			}
			suma := strings.TrimPrefix(m.Suma, "sha512:")
			if m.Obcy {
				p := filepath.Join(b.folder(typ), m.Nazwa)
				if !m.Wlaczony {
					p += wylaczony
				}
				if suma = policzSume(p); suma == "" {
					continue
				}
			}
			sumy[suma] = m.Nazwa
			l = append(l, suma)
		}
		if len(l) == 0 {
			continue
		}
		var o map[string]wersjaModrinth
		if err := zapytajJSON(ctx, adresModrinth+"/v2/version_files/update", map[string]any{"hashes": l, "algorithm": "sha512", "loaders": []string{loader(typ)}, "game_versions": []string{Gra()}}, &o); err != nil {
			return err
		}
		for suma, w := range o {
			n := sumy[strings.ToLower(suma)]
			if n == "" || !w.pasujeDo(typ) || w.Rodzaj != "release" {
				continue
			}
			ta := false
			for _, f := range w.Pliki {
				ta = ta || strings.EqualFold(f.Sumy["sha512"], suma)
			}
			if !ta {
				nowe[n] = w
			}
		}
	}
	b.now.Lock()
	b.nowe = nowe
	b.now.Unlock()
	return nil
}

// Aktualizuj wgrywa nowe wersje wszystkiego, co Sprawdz znalazl.
func (b *Biblioteka) Aktualizuj(ctx context.Context) error {
	b.mu.Lock()
	defer b.mu.Unlock()
	for _, m := range b.Lista() {
		if m.Nowa == "" {
			continue
		}
		b.now.Lock()
		w := b.nowe[m.Nazwa]
		b.now.Unlock()
		if err := b.wgraj(ctx, w.Projekt); err != nil {
			return err
		}
		if m.Obcy { // recznie wrzucony jar zastapila wersja z Modrinth
			if l := b.spis(); !slicesPlik(l, m.Nazwa) {
				if err := b.skasuj(m); err != nil {
					return err
				}
			}
		} else if !m.Wlaczony && m.Typ == "mod" { // wylaczony zostaje wylaczony
			for _, x := range b.spis() {
				if x.Projekt == m.Projekt {
					p := filepath.Join(b.folder(x.Typ), x.Nazwa)
					_ = os.Rename(p, p+wylaczony)
				}
			}
		}
		b.now.Lock()
		delete(b.nowe, m.Nazwa)
		b.now.Unlock()
	}
	return nil
}

func slicesPlik(l []Moj, nazwa string) bool {
	for _, m := range l {
		if m.Nazwa == nazwa {
			return true
		}
	}
	return false
}

func policzSume(p string) string {
	f, err := os.Open(p)
	if err != nil {
		return ""
	}
	defer f.Close()
	h := sha512.New()
	if _, err := io.Copy(h, f); err != nil {
		return ""
	}
	return hex.EncodeToString(h.Sum(nil))
}

// ---------- pliki przeciagniete na okno ----------

// Wrzuc rozpoznaje, co to jest, i kladzie we wlasciwym folderze. Zwraca typ.
func (b *Biblioteka) Wrzuc(nazwa string, r io.Reader) (string, error) {
	b.mu.Lock()
	defer b.mu.Unlock()
	t, err := os.CreateTemp(b.s.dane, "wrzucony-*")
	if err != nil {
		return "", blad("zapis", err)
	}
	defer os.Remove(t.Name())
	n, err := io.Copy(t, io.LimitReader(r, 600<<20))
	t.Close()
	if err != nil || n == 0 {
		return "", blad("zapis", errors.New("nie dotarl caly plik"))
	}
	z, err := zip.OpenReader(t.Name())
	if err != nil {
		return "", blad("typ", err)
	}
	typ := ""
	for _, f := range z.File {
		switch {
		case f.Name == "fabric.mod.json":
			typ = "mod"
		case typ == "" && f.Name == "pack.mcmeta":
			typ = "resourcepack"
		case typ != "mod" && strings.HasPrefix(f.Name, "shaders/"):
			typ = "shader"
		}
	}
	z.Close()
	if typ == "" || !bezpiecznaNazwa(nazwa, koncowki[typ]) {
		return "", blad("typ", errors.New("nie wiem, co to jest: "+nazwa))
	}
	if typ == "mod" && opisJara(t.Name()).ID == "skip-client" {
		return "", blad("skip", errors.New("Skip Client juz jest"))
	}
	if err := os.MkdirAll(b.folder(typ), 0o755); err != nil {
		return "", blad("zapis", err)
	}
	cel := filepath.Join(b.folder(typ), nazwa)
	if err := przenies(t.Name(), cel); err != nil {
		return "", blad("zajety", err)
	}
	if typ == "mod" {
		os.Remove(cel + wylaczony)
		return typ, nil
	}
	spis := []Moj{}
	for _, m := range b.spis() {
		if m.Nazwa != nazwa || m.Typ != typ {
			spis = append(spis, m)
		}
	}
	spis = append(spis, Moj{Plik: Plik{Tytul: strings.TrimSuffix(nazwa, ".zip"), Nazwa: nazwa, Suma: "sha512:" + policzSume(cel), Rozmiar: n}, Typ: typ})
	if err := b.zapiszSpis(spis); err != nil {
		return "", blad("zapis", err)
	}
	if typ == "shader" {
		b.s.ustaw(Ustawienia{Dodatki: map[string]bool{"iris": true}})
		return typ, b.shader(nazwa)
	}
	return typ, b.paczka("", nazwa)
}

// przenies dziala tez miedzy dyskami.
func przenies(z, na string) error {
	if os.Rename(z, na) == nil {
		return nil
	}
	d, err := os.ReadFile(z)
	if err != nil {
		return err
	}
	return os.WriteFile(na, d, 0o644)
}

// ---------- wlaczanie w ustawieniach gry ----------

func (b *Biblioteka) aktywne() map[string]bool {
	m := map[string]bool{}
	for _, p := range b.paczkiZOpcji() {
		if n, nasza := strings.CutPrefix(p, "file/"); nasza {
			m[n] = true
		}
	}
	if d, err := os.ReadFile(b.plikIris()); err == nil {
		wlaczone, nazwa := true, ""
		for _, l := range strings.Split(string(d), "\n") {
			k, v, _ := strings.Cut(strings.TrimSpace(l), "=")
			switch k {
			case "shaderPack":
				nazwa = odkodujProperties(v)
			case "enableShaders":
				wlaczone = v != "false"
			}
		}
		if wlaczone && nazwa != "" {
			m[nazwa] = true
		}
	}
	return m
}

func (b *Biblioteka) plikOpcji() string { return filepath.Join(b.s.gra(), "options.txt") }
func (b *Biblioteka) plikIris() string  { return filepath.Join(b.s.gra(), "config", "iris.properties") }

func (b *Biblioteka) paczkiZOpcji() (l []string) {
	d, _ := os.ReadFile(b.plikOpcji())
	for _, w := range strings.Split(string(d), "\n") {
		if v, ta := strings.CutPrefix(strings.TrimRight(w, "\r"), "resourcePacks:"); ta {
			_ = json.Unmarshal([]byte(v), &l)
		}
	}
	return
}

// paczka dopisuje albo zabiera paczke z listy w options.txt. Bez tego pliku (gra nigdy nie byla wlaczona) gracz wlaczy ja sam.
func (b *Biblioteka) paczka(zabierz, dodaj string) error {
	d, err := os.ReadFile(b.plikOpcji())
	if err != nil {
		return nil
	}
	l := []string{}
	stare := b.paczkiZOpcji()
	byla := false
	for _, p := range stare {
		byla = byla || p == "file/"+zabierz
		if p != "file/"+zabierz && p != "file/"+dodaj {
			l = append(l, p)
		}
	}
	if dodaj != "" && (zabierz == "" || byla) {
		if len(stare) == 0 {
			l = append(l, "vanilla")
		}
		l = append(l, "file/"+dodaj)
	}
	var j bytes.Buffer
	e := json.NewEncoder(&j)
	e.SetEscapeHTML(false)
	_ = e.Encode(l)
	nowa := "resourcePacks:" + strings.TrimSpace(j.String())
	w, jest := strings.Split(string(d), "\n"), false
	for i := range w {
		if strings.HasPrefix(w[i], "resourcePacks:") {
			k := ""
			if strings.HasSuffix(w[i], "\r") {
				k = "\r"
			}
			w[i], jest = nowa+k, true
		}
	}
	if !jest {
		return nil
	}
	if err := zapiszBajty(b.plikOpcji(), []byte(strings.Join(w, "\n"))); err != nil {
		return blad("zapis", err)
	}
	return nil
}

func (b *Biblioteka) shader(nazwa string) error {
	d, _ := os.ReadFile(b.plikIris())
	chce := map[string]string{"shaderPack": zakodujProperties(nazwa), "enableShaders": strconv.FormatBool(nazwa != "")}
	if nazwa == "" {
		delete(chce, "shaderPack")
	}
	var w []string
	for _, l := range strings.Split(strings.ReplaceAll(string(d), "\r", ""), "\n") {
		k, _, _ := strings.Cut(l, "=")
		if v, jest := chce[k]; jest {
			l = k + "=" + v
			delete(chce, k)
		}
		if l != "" {
			w = append(w, l)
		}
	}
	for _, k := range []string{"enableShaders", "shaderPack"} {
		if v, jest := chce[k]; jest {
			w = append(w, k+"="+v)
		}
	}
	if err := zapiszBajty(b.plikIris(), []byte(strings.Join(w, "\n")+"\n")); err != nil {
		return blad("zapis", err)
	}
	return nil
}

// Pliki .properties: znaki spoza ASCII jako \uXXXX, a : = # ! i \ z ukosnikiem.
func zakodujProperties(s string) string {
	var b strings.Builder
	for i, r := range s {
		switch {
		case strings.ContainsRune(`\:=#!`, r), r == ' ' && i == 0:
			b.WriteByte('\\')
			b.WriteRune(r)
		case r > 0xffff:
			r -= 0x10000
			fmt.Fprintf(&b, `\u%04X\u%04X`, 0xd800+r>>10, 0xdc00+r&0x3ff)
		case r > 126:
			fmt.Fprintf(&b, `\u%04X`, r)
		default:
			b.WriteRune(r)
		}
	}
	return b.String()
}

func odkodujProperties(s string) string {
	var o []uint16
	r := []rune(s)
	for i := 0; i < len(r); i++ {
		if r[i] == '\\' && i+1 < len(r) {
			i++
			if r[i] == 'u' && i+4 < len(r) {
				if n, err := strconv.ParseUint(string(r[i+1:i+5]), 16, 16); err == nil {
					o = append(o, uint16(n))
					i += 4
					continue
				}
			}
		}
		o = utf16Dopisz(o, r[i])
	}
	return utf16Tekst(o)
}

// ---------- ikony ----------

type opis struct {
	ID, Nazwa, Wersja, Ikona string
}

// opisJara czyta fabric.mod.json.
func opisJara(p string) (o opis) {
	z, err := zip.OpenReader(p)
	if err != nil {
		return
	}
	defer z.Close()
	f, err := z.Open("fabric.mod.json")
	if err != nil {
		return
	}
	defer f.Close()
	var m struct {
		ID, Name, Version string
		Icon              any
	}
	d, _ := io.ReadAll(io.LimitReader(f, 1<<20))
	if json.Unmarshal(bytes.TrimPrefix(d, []byte("\xef\xbb\xbf")), &m) != nil {
		return
	}
	o = opis{ID: m.ID, Nazwa: m.Name, Wersja: m.Version}
	switch i := m.Icon.(type) {
	case string:
		o.Ikona = i
	case map[string]any:
		for _, v := range i {
			if t, ok := v.(string); ok {
				o.Ikona = t
			}
		}
	}
	return
}

func ikonaJara(p string) ([]byte, error) {
	o := opisJara(p)
	if o.Ikona == "" {
		return nil, errors.New("bez ikony")
	}
	z, err := zip.OpenReader(p)
	if err != nil {
		return nil, err
	}
	defer z.Close()
	f, err := z.Open(path.Clean(strings.TrimPrefix(o.Ikona, "/")))
	if err != nil {
		return nil, err
	}
	defer f.Close()
	return io.ReadAll(io.LimitReader(f, 2<<20))
}

// obrazek wysyla tylko prawdziwe obrazki. SVG odpada, bo moze miec w sobie skrypt.
func obrazek(w http.ResponseWriter, b []byte) {
	t := http.DetectContentType(b)
	switch t {
	case "image/png", "image/jpeg", "image/gif", "image/webp":
	default:
		http.Error(w, "to nie obrazek", http.StatusNotFound)
		return
	}
	w.Header().Set("Content-Type", t)
	w.Header().Set("Cache-Control", "private, max-age=86400")
	_, _ = w.Write(b)
}

// Ikona: z Modrinth albo z jara gracza ("jar:nazwa").
func (b *Biblioteka) Ikona(ctx context.Context, u string) ([]byte, error) {
	if n, zJara := strings.CutPrefix(u, "jar:"); zJara {
		if !bezpiecznaNazwa(n, ".jar") {
			return nil, errors.New("dziwna nazwa")
		}
		p := filepath.Join(b.folder("mod"), n)
		if !istnieje(p) {
			p += wylaczony
		}
		return ikonaJara(p)
	}
	if !zeZrodla(u) {
		return nil, errors.New("obce zrodlo")
	}
	ctx, stop := context.WithTimeout(ctx, 20*time.Second)
	defer stop()
	o, err := zapytaj(ctx, u)
	if err != nil {
		return nil, err
	}
	defer o.Body.Close()
	return io.ReadAll(io.LimitReader(o.Body, 4<<20))
}
