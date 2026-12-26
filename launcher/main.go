// Skip Launcher: instaluje Skip Client i dodatki, zaklada profil i odpala zwykly launcher Minecrafta.
// Nie loguje, nie widzi hasla ani tokenu gry.
package main

import (
	"crypto/rand"
	"embed"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"io/fs"
	"log"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"slices"
	"sync/atomic"
	"time"
)

//go:embed ui
var pliki embed.FS

var strony = map[string]string{
	"minecraft": "https://www.minecraft.net/download",
	"zrodlo":    "https://github.com/" + RepoModa,
	"strona":    "https://skip-client.vercel.app/",
}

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
	m.HandleFunc("GET /api/moje", func(w http.ResponseWriter, r *http.Request) { odp(w, s.mojeMody()) })
	m.HandleFunc("POST /api/odswiez", func(w http.ResponseWriter, r *http.Request) { s.Odswiez(); odp(w, true) })
	m.HandleFunc("POST /api/graj", func(w http.ResponseWriter, r *http.Request) { odp(w, s.Graj()) })
	m.HandleFunc("POST /api/napraw", func(w http.ResponseWriter, r *http.Request) { odp(w, s.Napraw()) })
	m.HandleFunc("POST /api/zaktualizuj", func(w http.ResponseWriter, r *http.Request) { odp(w, s.Zaktualizuj()) })
	m.HandleFunc("POST /api/usun", func(w http.ResponseWriter, r *http.Request) { odp(w, s.Usun()) })
	m.HandleFunc("POST /api/ustaw", func(w http.ResponseWriter, r *http.Request) {
		var u Ustawienia
		if err := json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(&u); err != nil {
			http.Error(w, "zle dane", 400)
			return
		}
		s.ustaw(u)
		odp(w, true)
	})
	m.HandleFunc("POST /api/otworz", func(w http.ResponseWriter, r *http.Request) {
		co := r.URL.Query().Get("co")
		cel := strony[co]
		switch co {
		case "moje":
			cel = s.folder("moje")
		case "gra":
			cel = s.mc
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
		if cel == "" {
			http.Error(w, "nie znam", 400)
			return
		}
		if co == "moje" {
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
