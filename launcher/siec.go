package main

import (
	"bytes"
	"context"
	"crypto/sha1"
	"crypto/sha256"
	"crypto/sha512"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"hash"
	"io"
	"net/http"
	"net/url"
	"os"
	"path"
	"path/filepath"
	"slices"
	"strings"
	"time"
)

// Adresy, z ktorych launcher cokolwiek pobiera. Podmienia je tylko wersja testowa (proba.go).
var (
	adresFabric   = "https://meta.fabricmc.net"
	adresStary    = "https://meta.legacyfabric.net" // Fabric na 1.8.9
	adresModrinth = "https://api.modrinth.com"
	adresGithub   = "https://api.github.com"
	zrodlaPlikow  = []string{"https://cdn.modrinth.com/", "https://github.com/" + RepoModa + "/releases/download/"}
)

var klient = &http.Client{Transport: &http.Transport{Proxy: http.ProxyFromEnvironment, ResponseHeaderTimeout: 20 * time.Second, IdleConnTimeout: 30 * time.Second, MaxIdleConnsPerHost: 16}}

// Blad ma kod, ktory okno zamienia na zdanie w jezyku gracza.
type Blad struct {
	Kod string
	Err error
}

func (b *Blad) Error() string { return b.Kod + ": " + b.Err.Error() }
func (b *Blad) Unwrap() error { return b.Err }

func blad(kod string, err error) error { return &Blad{kod, err} }

func zapytaj(ctx context.Context, adres string) (*http.Response, error) {
	return wyslij(ctx, adres, nil)
}

func wyslij(ctx context.Context, adres string, dane any) (*http.Response, error) {
	metoda, tresc := "GET", io.Reader(nil)
	if dane != nil {
		b, err := json.Marshal(dane)
		if err != nil {
			return nil, err
		}
		metoda, tresc = "POST", bytes.NewReader(b)
	}
	r, err := http.NewRequestWithContext(ctx, metoda, adres, tresc)
	if err != nil {
		return nil, err
	}
	if dane != nil {
		r.Header.Set("Content-Type", "application/json")
	}
	r.Header.Set("User-Agent", "skip-client/skip-launcher/"+WersjaLaunchera)
	o, err := klient.Do(r)
	if err != nil {
		return nil, blad("internet", err)
	}
	if o.StatusCode != 200 {
		o.Body.Close()
		kod := "serwer"
		if o.StatusCode == 404 {
			kod = "brak"
		}
		return nil, blad(kod, fmt.Errorf("%s odpowiedzial %d", adres, o.StatusCode))
	}
	return o, nil
}

func pobierzJSON(ctx context.Context, adres string, cel any) error {
	return zapytajJSON(ctx, adres, nil, cel)
}

// zapytajJSON: z danymi robi POST.
func zapytajJSON(ctx context.Context, adres string, dane, cel any) error {
	ctx, stop := context.WithTimeout(ctx, 30*time.Second)
	defer stop()
	o, err := wyslij(ctx, adres, dane)
	if err != nil {
		return err
	}
	defer o.Body.Close()
	b, err := io.ReadAll(io.LimitReader(o.Body, 32<<20))
	if err != nil {
		return blad("internet", err)
	}
	if err := json.Unmarshal(b, cel); err != nil {
		return blad("serwer", fmt.Errorf("%s: %w", adres, err))
	}
	return nil
}

// Plik to jeden jar, ktory ma lezec w folderze mods.
type Plik struct {
	Projekt string `json:"projekt"`
	Tytul   string `json:"tytul"`
	Wersja  string `json:"wersja"`
	Nazwa   string `json:"nazwa"`
	Adres   string `json:"adres"`
	Suma    string `json:"suma"` // "sha512:..." albo "sha256:...", pliki gry maja "sha1:..."
	Rozmiar int64  `json:"rozmiar"`
}

func nowaSuma(s string) (hash.Hash, string, error) {
	rodzaj, wartosc, _ := strings.Cut(strings.ToLower(s), ":")
	switch {
	case rodzaj == "sha512" && len(wartosc) == 128:
		return sha512.New(), wartosc, nil
	case rodzaj == "sha256" && len(wartosc) == 64:
		return sha256.New(), wartosc, nil
	case rodzaj == "sha1" && len(wartosc) == 40: // Mojang innej nie podaje
		return sha1.New(), wartosc, nil
	}
	return nil, "", errors.New("nieznana suma kontrolna: " + s)
}

// zgadza sprawdza plik na dysku.
func zgadza(sciezka, suma string) bool {
	h, chce, err := nowaSuma(suma)
	if err != nil {
		return false
	}
	f, err := os.Open(sciezka)
	if err != nil {
		return false
	}
	defer f.Close()
	if _, err := io.Copy(h, f); err != nil {
		return false
	}
	return hex.EncodeToString(h.Sum(nil)) == chce
}

// bezpiecznaNazwa: nazwa pliku z sieci nie moze wyjsc z folderu.
func bezpiecznaNazwa(n, koncowka string) bool {
	for _, r := range n {
		if r < ' ' {
			return false
		}
	}
	return len(n) < 200 && n == path.Base(n) && n == filepath.Base(n) && strings.HasSuffix(strings.ToLower(n), koncowka) && !strings.ContainsAny(n, `\/:*?"<>|`) && !strings.HasPrefix(n, ".")
}

// zeZrodla: launcher bierze pliki tylko z tych miejsc.
func zeZrodla(adres string) bool {
	dobre := false
	for _, z := range zrodlaPlikow {
		dobre = dobre || strings.HasPrefix(adres, z)
	}
	u, err := url.Parse(adres)
	return err == nil && dobre && !strings.Contains(u.Path, "..")
}

// pobierzPlik bierze jeden mod, paczke albo shader.
func pobierzPlik(ctx context.Context, p Plik, koncowka, folder string, postep func(int64)) error {
	if !bezpiecznaNazwa(p.Nazwa, koncowka) {
		return blad("suma", errors.New("dziwna nazwa pliku: "+p.Nazwa))
	}
	if !zeZrodla(p.Adres) {
		return blad("suma", errors.New("nieznane zrodlo pliku: "+p.Adres))
	}
	if _, _, err := nowaSuma(p.Suma); err != nil {
		return blad("suma", err)
	}
	return sciagnij(ctx, p.Adres, filepath.Join(folder, p.Nazwa), p.Suma, postep)
}

// sciagnij zapisuje obok jako .part i podmienia dopiero po sprawdzeniu sumy. Pusta suma = sprawdzi ten, kto wola.
func sciagnij(ctx context.Context, adres, cel, suma string, postep func(int64)) error {
	var h hash.Hash = sha256.New()
	chce := ""
	if suma != "" {
		var err error
		if h, chce, err = nowaSuma(suma); err != nil {
			return blad("suma", err)
		}
	}
	o, err := zapytaj(ctx, adres)
	if err != nil {
		return err
	}
	defer o.Body.Close()
	f, err := os.Create(cel + ".part")
	if err != nil {
		return blad("zapis", err)
	}
	defer os.Remove(cel + ".part")
	bufor := make([]byte, 64<<10)
	cisza := time.AfterFunc(45*time.Second, func() { o.Body.Close() }) // serwer zamilkl w polowie
	defer cisza.Stop()
	for {
		n, e := o.Body.Read(bufor)
		if n > 0 {
			cisza.Reset(45 * time.Second)
			h.Write(bufor[:n])
			if _, err := f.Write(bufor[:n]); err != nil {
				f.Close()
				return blad("zapis", err)
			}
			postep(int64(n))
		}
		if e == io.EOF {
			break
		}
		if e != nil {
			f.Close()
			return blad("internet", e)
		}
	}
	if err := f.Close(); err != nil {
		return blad("zapis", err)
	}
	if chce != "" && hex.EncodeToString(h.Sum(nil)) != chce {
		return blad("suma", errors.New("suma kontrolna sie nie zgadza: "+filepath.Base(cel)))
	}
	if err := os.Rename(cel+".part", cel); err != nil {
		return blad("zajety", err) // gra trzyma stary plik
	}
	return nil
}

// ---------- Skip Client z Releases ----------

type zasob struct {
	Name   string `json:"name"`
	Size   int64  `json:"size"`
	Digest string `json:"digest"`
	URL    string `json:"browser_download_url"`
}

func najnowszySkip(ctx context.Context) (Plik, [2][]string, error) {
	var w struct {
		Tag    string  `json:"tag_name"`
		Opis   string  `json:"body"`
		Assets []zasob `json:"assets"`
	}
	if err := pobierzJSON(ctx, adresGithub+"/repos/"+RepoModa+"/releases/latest", &w); err != nil {
		return Plik{}, [2][]string{}, err
	}
	wersja := strings.TrimPrefix(w.Tag, "v")
	nazwa := "skip-client-" + wersja + ".jar"
	if !glowna() {
		nazwa = "skip-client-mc" + Gra() + "-" + wersja + ".jar"
	}
	for _, a := range w.Assets {
		if a.Name == nazwa && strings.HasPrefix(a.Digest, "sha256:") {
			return Plik{"skip-client", "Skip Client", wersja, a.Name, a.URL, a.Digest, a.Size}, zmianyZOpisu(w.Opis), nil
		}
	}
	return Plik{}, [2][]string{}, blad("brak", errors.New("w wydaniu "+w.Tag+" nie ma pliku "+nazwa))
}

// zmianyZOpisu wyciaga z opisu wydania listy "Co nowego" i "What's new".
func zmianyZOpisu(t string) (z [2][]string) {
	gdzie := -1
	for _, l := range strings.Split(t, "\n") {
		l = strings.TrimSpace(l)
		switch {
		case strings.HasPrefix(l, "### Co nowego"):
			gdzie = 0
		case strings.HasPrefix(l, "### What's new"):
			gdzie = 1
		case strings.HasPrefix(l, "#"), strings.HasPrefix(l, "<!--"):
			gdzie = -1
		case gdzie >= 0 && strings.HasPrefix(l, "- ") && len(z[gdzie]) < 20:
			z[gdzie] = append(z[gdzie], przytnij(l[2:], 300))
		}
	}
	return
}

// toSkip sprawdza, czy jar naprawde jest Skip Clientem.
func toSkip(sciezka string) bool { return opisJara(sciezka).ID == "skip-client" }

// ---------- reszta modow z Modrinth ----------

type wersjaModrinth struct {
	ID       string   `json:"id"`
	Projekt  string   `json:"project_id"`
	Nazwa    string   `json:"name"`
	Numer    string   `json:"version_number"`
	Rodzaj   string   `json:"version_type"`
	Gry      []string `json:"game_versions"`
	Loadery  []string `json:"loaders"`
	Zaleznos []struct {
		Wersja  string `json:"version_id"`
		Projekt string `json:"project_id"`
		Rodzaj  string `json:"dependency_type"`
	} `json:"dependencies"`
	Pliki []struct {
		Sumy    map[string]string `json:"hashes"`
		Adres   string            `json:"url"`
		Nazwa   string            `json:"filename"`
		Glowny  bool              `json:"primary"`
		Rozmiar int64             `json:"size"`
	} `json:"files"`
}

func (w wersjaModrinth) pasuje() bool { return w.pasujeDo("mod") }

func (w wersjaModrinth) pasujeDo(typ string) bool {
	return slices.Contains(w.Gry, Gra()) && slices.Contains(w.Loadery, loader(typ)) && len(w.Pliki) > 0
}

func (w wersjaModrinth) plik(tytul string) Plik { return w.plikTypu(tytul, ".jar") }

func (w wersjaModrinth) plikTypu(tytul, koncowka string) Plik {
	f := w.Pliki[0]
	for _, x := range w.Pliki {
		if x.Glowny && strings.HasSuffix(strings.ToLower(x.Nazwa), koncowka) {
			f = x
			break
		}
	}
	return Plik{w.Projekt, tytul, w.Numer, f.Nazwa, f.Adres, "sha512:" + f.Sumy["sha512"], f.Rozmiar}
}

func najnowszaModrinth(ctx context.Context, projekt string) (wersjaModrinth, error) {
	return najnowszaTypu(ctx, projekt, "mod")
}

func najnowszaTypu(ctx context.Context, projekt, typ string) (wersjaModrinth, error) {
	q := url.Values{"loaders": {`["` + loader(typ) + `"]`}, "game_versions": {`["` + Gra() + `"]`}}
	var l []wersjaModrinth
	if err := pobierzJSON(ctx, adresModrinth+"/v2/project/"+url.PathEscape(projekt)+"/version?"+q.Encode(), &l); err != nil {
		return wersjaModrinth{}, err
	}
	var pierwsza *wersjaModrinth
	for i := range l {
		if !l[i].pasujeDo(typ) {
			continue
		}
		if l[i].Rodzaj == "release" {
			return l[i], nil
		}
		if pierwsza == nil {
			pierwsza = &l[i]
		}
	}
	if pierwsza == nil {
		return wersjaModrinth{}, blad("brak", errors.New(projekt+" nie ma wersji na "+Gra()))
	}
	return *pierwsza, nil
}

// rozwiaz zamienia wybrane dodatki na liste plikow razem z tym, czego same potrzebuja.
// Dodatek, ktoremu czegos brakuje na te wersje gry, odpada, a reszta dziala bez niego.
func rozwiaz(ctx context.Context, wybrane []Dodatek, pominiete func(Dodatek, error)) ([]Plik, error) {
	znane, bledy := map[string]wersjaModrinth{}, map[string]error{}
	najnowsza := func(p string) (wersjaModrinth, error) {
		if _, jest := znane[p]; !jest {
			znane[p], bledy[p] = najnowszaModrinth(ctx, p)
		}
		return znane[p], bledy[p]
	}
	odpada := map[string]error{}
	for i := 0; ; i++ {
		pliki, bez, winny, err := rozwiazRaz(ctx, wybrane, odpada, najnowsza)
		if winny != "" && i < 40 {
			odpada[winny] = err
			continue
		}
		if err != nil {
			return nil, err
		}
		for _, d := range wybrane {
			if e := bez[d.ID]; e != nil {
				pominiete(d, e)
			}
		}
		return pliki, nil
	}
}

func nieMa(err error) bool {
	var b *Blad
	return errors.As(err, &b) && b.Kod == "brak"
}

// rozwiazRaz: gdy jakiemus projektowi brakuje zaleznosci, zwraca go jako winnego i trzeba zaczac jeszcze raz bez niego.
func rozwiazRaz(ctx context.Context, wybrane []Dodatek, odpada map[string]error, najnowsza func(string) (wersjaModrinth, error)) (pliki []Plik, bez map[string]error, winny string, err error) {
	mam, tytuly, bez := map[string]wersjaModrinth{}, map[string]string{}, map[string]error{}
	var kolejnosc []string
	dodaj := func(w wersjaModrinth, tytul string) {
		if _, jest := mam[w.Projekt]; !jest {
			kolejnosc = append(kolejnosc, w.Projekt)
		}
		mam[w.Projekt] = w
		if tytuly[w.Projekt] == "" {
			tytuly[w.Projekt] = tytul
		}
	}
	for _, d := range wybrane {
		w, err := najnowsza(d.ID)
		if err == nil {
			err = odpada[w.Projekt]
		}
		if err != nil {
			if (d.ID == fabricAPI.ID && zeSkipem()) || !nieMa(err) {
				return nil, nil, "", err
			}
			bez[d.ID] = err
			continue
		}
		dodaj(w, d.Nazwa)
	}
	for i := 0; i < len(kolejnosc) && i < 60; i++ {
		for _, z := range mam[kolejnosc[i]].Zaleznos {
			if z.Rodzaj != "required" {
				continue
			}
			if z.Wersja != "" { // np. Iris chce konkretnego Sodium
				if m, jest := mam[z.Projekt]; jest && m.ID == z.Wersja {
					continue
				}
				var w wersjaModrinth
				if err := pobierzJSON(ctx, adresModrinth+"/v2/version/"+url.PathEscape(z.Wersja), &w); err != nil && !nieMa(err) {
					return nil, nil, "", err
				}
				if w.pasuje() && odpada[w.Projekt] == nil {
					dodaj(w, w.Nazwa)
					continue
				}
			}
			if _, jest := mam[z.Projekt]; jest || z.Projekt == "" {
				continue
			}
			w, err := najnowsza(z.Projekt)
			if err == nil {
				err = odpada[w.Projekt]
			}
			if nieMa(err) {
				return nil, nil, kolejnosc[i], err
			}
			if err != nil {
				return nil, nil, "", err
			}
			dodaj(w, w.Nazwa)
		}
	}
	for _, p := range kolejnosc {
		pliki = append(pliki, mam[p].plik(tytuly[p]))
	}
	return pliki, bez, "", nil
}
