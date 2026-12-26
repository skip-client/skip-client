// Skip Launcher: instaluje Skip Client i dodatki, zaklada profil i odpala zwykly launcher Minecrafta.
// Nie loguje, nie widzi hasla ani tokenu gry.
package main

import (
	"context"
	"crypto/rand"
	"embed"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"io/fs"
	"log"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"slices"
	"strconv"
	"strings"
	"sync/atomic"
	"time"
)

//go:embed ui
var pliki embed.FS

var strony = map[string]string{
	"minecraft": "https://www.minecraft.net/download",
	"zrodlo":    "https://github.com/" + RepoModa,
	"strona":    "https://skip-client.vercel.app/",
	"zglos":     "https://github.com/" + RepoModa + "/issues/new",
}

var stronaModrinth = regexp.MustCompile(`^modrinth/(mod|resourcepack|shader)/([A-Za-z0-9_!@$()+.,"'-]{2,64})$`)

func main() {
	tylkoSerwer := slices.Contains(os.Args, "--serwer")    // do testow: bez okna, adres na wyjsciu
	zapasowe := slices.Contains(os.Args, "--przegladarka") // glowne okno padlo, probujemy w przegladarce
	poAktualizacji := slices.Contains(os.Args, "--po-aktualizacji")
	if tylkoSerwer {
		argumentyRestartu = []string{"--serwer"}
	}
	if !tylkoSerwer && !zapasowe && !jedyne(poAktualizacji) {
		return
	}
	dane, mc := folderDanych(), folderMinecrafta()
	_ = os.MkdirAll(dane, 0o755)
	if f, err := os.Create(filepath.Join(dane, "log.txt")); err == nil {
		log.SetOutput(io.MultiWriter(f, os.Stderr))
		if !tylkoSerwer {
			log.SetOutput(f)
		}
	}
	log.Println("Skip Launcher", WersjaLaunchera, mc)
	s := nowySilnik(mc, dane)

	l, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		komunikat("Nie udało się wystartować: " + err.Error())
		os.Exit(1)
	}
	b := make([]byte, 16)
	_, _ = rand.Read(b)
	klucz := hex.EncodeToString(b)
	okna := &atomic.Int32{}
	go func() { log.Println(http.Serve(l, serwer(s, l.Addr().String(), klucz, okna))) }()
	go s.sprawdzNowa()
	go s.odswiezSkin()
	go s.SprawdzPoGrze()
	go s.sprzatajMiniatury()
	if !tylkoSerwer {
		s.zamknij = func() { os.Exit(0) }
	}
	go s.sprawdzLauncher()
	go posprzatajPoAktualizacji()

	adres := fmt.Sprintf("http://%s/%s/", l.Addr(), klucz)
	if tylkoSerwer || zapiszAdres {
		_ = os.WriteFile(filepath.Join(dane, "adres.txt"), []byte(adres), 0o600)
	}
	if tylkoSerwer {
		fmt.Println(adres)
		select {}
	}
	if pokazOkno(adres, dane, !zapasowe) {
		return
	}
	// okno jest w przegladarce: konczymy, gdy zniknie
	for pusto, bylo := 0, false; ; time.Sleep(time.Second) {
		if okna.Load() > 0 {
			pusto, bylo = 0, true
		} else if pusto++; (bylo && pusto > 5) || pusto > 90 {
			return
		}
	}
}

// serwer slucha tylko na 127.0.0.1, a w adresie jest losowy klucz, wiec inne strony i programy sie tu nie dostana.
func serwer(s *Silnik, host, klucz string, okna *atomic.Int32) http.Handler {
	ui, _ := fs.Sub(pliki, "ui")
	m := http.NewServeMux()
	m.Handle("GET /", http.FileServerFS(ui))
	odp := func(w http.ResponseWriter, x any) {
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(x)
	}
	m.HandleFunc("GET /api/zdarzenia", func(w http.ResponseWriter, r *http.Request) {
		f, ok := w.(http.Flusher)
		if !ok {
			return
		}
		okna.Add(1)
		defer okna.Add(-1)
		w.Header().Set("Content-Type", "text/event-stream")
		k, koniec := s.sluchaj()
		defer koniec()
		for {
			select {
			case b := <-k:
				if _, err := fmt.Fprintf(w, "data: %s\n\n", b); err != nil {
					return
				}
				f.Flush()
			case <-r.Context().Done():
				return
			}
		}
	})
	// wynik zamienia blad na kod, ktory okno umie przetlumaczyc
	wynik := func(w http.ResponseWriter, err error) {
		if err == nil {
			odp(w, map[string]any{"ok": true})
			return
		}
		log.Println("blad:", err)
		kod := "inny"
		var b *Blad
		if errors.As(err, &b) {
			kod = b.Kod
		}
		odp(w, map[string]any{"ok": false, "blad": kod, "szczegol": err.Error()})
	}
	type Dane struct {
		Co, Typ, Nazwa, Projekt, Adres, Nick string
		Tak                                  bool
	}
	post := func(sciezka string, f func(http.ResponseWriter, *http.Request, Dane)) {
		m.HandleFunc("POST /api/"+sciezka, func(w http.ResponseWriter, r *http.Request) {
			var d Dane
			if err := json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(&d); err != nil && err != io.EOF {
				http.Error(w, "zle dane", 400)
				return
			}
			f(w, r, d)
		})
	}
	robota := func(sciezka string, f func(context.Context, Dane) error) {
		post(sciezka, func(w http.ResponseWriter, r *http.Request, d Dane) {
			wynik(w, f(context.WithoutCancel(r.Context()), d))
		})
	}
	biore := func(sciezka string, f func(*http.Request) any) {
		m.HandleFunc("GET /api/"+sciezka, func(w http.ResponseWriter, r *http.Request) { odp(w, f(r)) })
	}
	bajty := func(sciezka string, f func(*http.Request) ([]byte, error)) {
		m.HandleFunc("GET /api/"+sciezka, func(w http.ResponseWriter, r *http.Request) {
			b, err := f(r)
			if err != nil {
				http.Error(w, "nie ma", http.StatusNotFound)
				return
			}
			obrazek(w, b)
		})
	}

	post("odswiez", func(w http.ResponseWriter, r *http.Request, _ Dane) { s.Odswiez(); go s.SprawdzPoGrze(); odp(w, true) })
	post("graj", func(w http.ResponseWriter, r *http.Request, d Dane) { odp(w, s.Graj(d.Adres)) })
	post("zlauncherem", func(w http.ResponseWriter, r *http.Request, _ Dane) { odp(w, s.ZLauncherem()) })
	post("przerwij", func(w http.ResponseWriter, r *http.Request, _ Dane) {
		s.mu.Lock()
		f := s.przerwij
		s.mu.Unlock()
		if f != nil {
			f()
		}
		odp(w, true)
	})
	post("napraw", func(w http.ResponseWriter, r *http.Request, _ Dane) { odp(w, s.Napraw()) })
	post("zaktualizuj", func(w http.ResponseWriter, r *http.Request, _ Dane) { odp(w, s.Zaktualizuj()) })
	post("usun", func(w http.ResponseWriter, r *http.Request, _ Dane) { odp(w, s.Usun()) })
	m.HandleFunc("POST /api/ustaw", func(w http.ResponseWriter, r *http.Request) {
		var u Ustawienia
		if err := json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(&u); err != nil {
			http.Error(w, "zle dane", 400)
			return
		}
		s.ustaw(u)
		odp(w, true)
	})

	// biblioteka
	m.HandleFunc("GET /api/wersje", func(w http.ResponseWriter, r *http.Request) {
		l, err := s.Wersje(r.Context())
		if err != nil {
			wynik(w, err)
			return
		}
		odp(w, l)
	})
	robota("wersja", func(c context.Context, d Dane) error { return s.WybierzWersje(c, d.Nazwa) })
	biore("moje", func(*http.Request) any { return s.bib.Lista() })
	m.HandleFunc("GET /api/szukaj", func(w http.ResponseWriter, r *http.Request) {
		q := r.URL.Query()
		od, _ := strconv.Atoi(q.Get("od"))
		x, err := s.bib.Szukaj(r.Context(), q.Get("typ"), przytnij(q.Get("q"), 100), od)
		if err != nil {
			wynik(w, err)
			return
		}
		odp(w, x)
	})
	bajty("ikona", func(r *http.Request) ([]byte, error) { return s.bib.Ikona(r.Context(), r.URL.Query().Get("u")) })
	robota("wgraj", func(c context.Context, d Dane) error { return s.bib.Wgraj(c, d.Projekt) })
	robota("usunmoj", func(_ context.Context, d Dane) error { return s.bib.Usun(d.Typ, d.Nazwa) })
	robota("przelacz", func(_ context.Context, d Dane) error { return s.bib.Przelacz(d.Typ, d.Nazwa, d.Tak) })
	robota("sprawdz", func(c context.Context, _ Dane) error { return s.bib.Sprawdz(c) })
	robota("aktualizujmoje", func(c context.Context, _ Dane) error { return s.bib.Aktualizuj(c) })
	m.HandleFunc("POST /api/wrzuc", func(w http.ResponseWriter, r *http.Request) {
		typ, err := s.bib.Wrzuc(r.URL.Query().Get("nazwa"), r.Body)
		if err != nil {
			wynik(w, err)
			return
		}
		odp(w, map[string]any{"ok": true, "typ": typ})
	})

	// serwery
	biore("serwery", func(*http.Request) any { return s.Serwery() })
	biore("pingi", func(r *http.Request) any { return s.Pingi(r.Context()) })
	robota("dodajserwer", func(_ context.Context, d Dane) error { return s.DodajSerwer(d.Adres) })
	robota("usunserwer", func(_ context.Context, d Dane) error { return s.UsunSerwer(d.Adres) })

	// screeny
	biore("screeny", func(*http.Request) any { return s.Screeny() })
	bajty("mini", func(r *http.Request) ([]byte, error) { return s.Miniatura(r.URL.Query().Get("n")) })
	bajty("screen", func(r *http.Request) ([]byte, error) {
		p, err := s.screen(r.URL.Query().Get("n"))
		if err != nil {
			return nil, err
		}
		return os.ReadFile(p)
	})
	robota("screen", func(_ context.Context, d Dane) error {
		p, err := s.screen(d.Nazwa)
		if err != nil {
			return blad("brak", err)
		}
		switch d.Co {
		case "kopiuj":
			return plikDoSchowka(p)
		case "pokaz":
			return pokazPlik(p)
		case "usun":
			return doKosza(p, s.dane)
		}
		return errors.New("nie znam: " + d.Co)
	})

	// skin, kopie, skrot, awaria
	robota("skin", func(c context.Context, d Dane) error { return s.UstawSkin(c, d.Nick) })
	bajty("skin", func(*http.Request) ([]byte, error) { return os.ReadFile(s.plikSkina()) })
	biore("kopie", func(*http.Request) any { return s.Kopie() })
	robota("kopia", func(_ context.Context, d Dane) error {
		switch d.Co {
		case "zrob":
			return s.ZrobKopie("kopia-")
		case "przywroc":
			return s.Przywroc(d.Nazwa)
		case "usun":
			return s.UsunKopie(d.Nazwa)
		}
		return errors.New("nie znam: " + d.Co)
	})
	robota("skrot", func(_ context.Context, d Dane) error { return s.Skrot(d.Tak) })
	post("awaria", func(w http.ResponseWriter, r *http.Request, d Dane) {
		s.mu.Lock()
		a := s.stan.Awaria
		s.mu.Unlock()
		if a == nil {
			odp(w, map[string]any{"ok": true})
			return
		}
		switch d.Co {
		case "otworz":
			wynik(w, otworz(a.plik, ""))
		case "tekst":
			odp(w, map[string]any{"ok": true, "tekst": a.raportDoWyslania()})
		case "wylacz":
			var err error
			if id, ta := strings.CutPrefix(a.Gdzie, "polecane:"); ta {
				s.ustaw(Ustawienia{Dodatki: map[string]bool{id: false}})
			} else if n, ta := strings.CutPrefix(a.Gdzie, "moje:"); ta {
				err = s.bib.Przelacz("mod", n, false)
			}
			if err == nil {
				s.zamknijAwarie()
			}
			wynik(w, err)
		default:
			s.zamknijAwarie()
			wynik(w, nil)
		}
	})

	m.HandleFunc("POST /api/otworz", func(w http.ResponseWriter, r *http.Request) {
		co := r.URL.Query().Get("co")
		cel, folder := strony[co], false
		switch co {
		case "moje":
			cel, folder = s.folder("moje"), true
		case "paczki":
			cel, folder = s.bib.folder("resourcepack"), true
		case "shadery":
			cel, folder = s.bib.folder("shader"), true
		case "screeny":
			cel, folder = s.folderScreenow(), true
		case "kopie":
			cel, folder = s.folder("kopie"), true
		case "gra":
			cel, folder = s.gra(), true
		case "log":
			cel = filepath.Join(s.dane, "log.txt")
		case "launcher":
			if err := otworzMinecrafta(s.mc); err != nil {
				cel = strony["minecraft"]
			} else {
				odp(w, true)
				return
			}
		}
		if t := stronaModrinth.FindStringSubmatch(co); t != nil {
			cel = "https://modrinth.com/" + t[1] + "/" + t[2]
		}
		if cel == "" {
			http.Error(w, "nie znam", 400)
			return
		}
		if folder {
			_ = os.MkdirAll(cel, 0o755)
		}
		odp(w, otworz(cel, "") == nil)
	})
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Host != host {
			http.Error(w, "nie tedy", http.StatusForbidden)
			return
		}
		h := w.Header()
		h.Set("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'none'")
		h.Set("X-Content-Type-Options", "nosniff")
		h.Set("Referrer-Policy", "no-referrer")
		h.Set("Cache-Control", "no-store")
		http.StripPrefix("/"+klucz, m).ServeHTTP(w, r)
	})
}
