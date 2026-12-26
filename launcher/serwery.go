package main

import (
	"bufio"
	"bytes"
	"context"
	"encoding/binary"
	"encoding/json"
	"errors"
	"io"
	"math"
	"net"
	"os"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"time"
	"unicode/utf16"
)

// Serwer z listy gry (servers.dat) albo dopisany w launcherze.
type Serwer struct {
	Nazwa string `json:"nazwa"`
	Adres string `json:"adres"`
	ZGry  bool   `json:"zGry"`
}

type StanSerwera struct {
	Dziala bool   `json:"dziala"`
	Gracze int    `json:"gracze"`
	Miejsc int    `json:"miejsc"`
	Opis   string `json:"opis"`
	Wersja string `json:"wersja"`
	Ikona  string `json:"ikona"`
	Ping   int    `json:"ping"`
}

func (s *Silnik) plikSerwerow() string { return filepath.Join(s.dane, "serwery.json") }

func (s *Silnik) wlasneSerwery() (l []Serwer) {
	if b, err := os.ReadFile(s.plikSerwerow()); err == nil {
		_ = json.Unmarshal(b, &l)
	}
	return
}

func (s *Silnik) Serwery() []Serwer {
	l, sa := []Serwer{}, map[string]bool{}
	b, _ := os.ReadFile(filepath.Join(s.gra(), "servers.dat"))
	for _, x := range append(s.wlasneSerwery(), serweryZGry(b)...) {
		k := strings.TrimSuffix(strings.ToLower(x.Adres), ":25565")
		if k != "" && !sa[k] {
			sa[k] = true
			l = append(l, x)
		}
	}
	return l
}

var dobryAdres = regexp.MustCompile(`^(\[[0-9a-fA-F:]+\]|[\pL\pN._-]{1,200})(:\d{1,5})?$`)

func (s *Silnik) DodajSerwer(adres string) error {
	adres = strings.TrimSpace(adres)
	if !dobryAdres.MatchString(adres) {
		return blad("adres", errors.New("zly adres serwera: "+adres))
	}
	l := s.wlasneSerwery()
	for _, x := range s.Serwery() {
		if strings.EqualFold(x.Adres, adres) {
			return nil
		}
	}
	return zapisz(s.plikSerwerow(), append(l, Serwer{Nazwa: adres, Adres: adres}))
}

func (s *Silnik) UsunSerwer(adres string) error {
	l := []Serwer{}
	for _, x := range s.wlasneSerwery() {
		if x.Adres != adres {
			l = append(l, x)
		}
	}
	return zapisz(s.plikSerwerow(), l)
}

// wejdz zostawia Skip Clientowi karteczke: po starcie gry wejdz na ten serwer. Mod czyta ja raz i kasuje.
func (s *Silnik) wejdz(adres string) error {
	if !zeSkipem() {
		return nil // karteczke czyta Skip Client
	}
	p := filepath.Join(s.gra(), "skip-client", "wejdz.txt")
	if adres == "" {
		os.Remove(p)
		return nil
	}
	if !dobryAdres.MatchString(adres) {
		return blad("adres", errors.New("zly adres serwera: "+adres))
	}
	return zapiszBajty(p, []byte(adres+"\n"+strconv.FormatInt(time.Now().UnixMilli(), 10)+"\n"))
}

// ---------- pytanie serwera o graczy, tak samo jak robi to lista w grze ----------

func dopiszVarint(b []byte, n int32) []byte {
	u := uint32(n)
	for u >= 0x80 {
		b, u = append(b, byte(u)|0x80), u>>7
	}
	return append(b, byte(u))
}

func czytajVarint(r io.ByteReader) (int32, error) {
	var n uint32
	for i := 0; i < 5; i++ {
		c, err := r.ReadByte()
		if err != nil {
			return 0, err
		}
		n |= uint32(c&0x7f) << (7 * i)
		if c&0x80 == 0 {
			return int32(n), nil
		}
	}
	return 0, errors.New("za dlugi varint")
}

func pakiet(tresc []byte) []byte { return append(dopiszVarint(nil, int32(len(tresc))), tresc...) }

func czytajPakiet(r *bufio.Reader) (*bytes.Reader, error) {
	n, err := czytajVarint(r)
	if err != nil {
		return nil, err
	}
	if n < 1 || n > 2<<20 {
		return nil, errors.New("dziwny rozmiar pakietu")
	}
	b := make([]byte, n)
	_, err = io.ReadFull(r, b)
	return bytes.NewReader(b), err
}

func pinguj(ctx context.Context, adres string) (o StanSerwera, err error) {
	if !dobryAdres.MatchString(adres) {
		return o, errors.New("zly adres")
	}
	ctx, stop := context.WithTimeout(ctx, 6*time.Second)
	defer stop()
	host, port := adres, 25565
	if h, p, e := net.SplitHostPort(adres); e == nil {
		host = h
		port, _ = strconv.Atoi(p)
	} else if _, srv, e := net.DefaultResolver.LookupSRV(ctx, "minecraft", "tcp", adres); e == nil && len(srv) > 0 {
		host, port = strings.TrimSuffix(srv[0].Target, "."), int(srv[0].Port)
	}
	host = strings.Trim(host, "[]")
	k, err := (&net.Dialer{}).DialContext(ctx, "tcp", net.JoinHostPort(host, strconv.Itoa(port)))
	if err != nil {
		return o, err
	}
	defer k.Close()
	if d, jest := ctx.Deadline(); jest {
		_ = k.SetDeadline(d)
	}
	h := dopiszVarint([]byte{0}, -1)
	h = append(dopiszVarint(h, int32(len(host))), host...)
	h = binary.BigEndian.AppendUint16(h, uint16(port))
	h = dopiszVarint(h, 1)
	if _, err = k.Write(append(pakiet(h), pakiet([]byte{0})...)); err != nil {
		return o, err
	}
	r := bufio.NewReader(k)
	p, err := czytajPakiet(r)
	if err != nil {
		return o, err
	}
	if id, e := p.ReadByte(); e != nil || id != 0 {
		return o, errors.New("to nie odpowiedz serwera Minecrafta")
	}
	n, err := czytajVarint(p)
	if err != nil || int(n) > p.Len() || n < 0 {
		return o, errors.New("uciety opis serwera")
	}
	tresc := make([]byte, n)
	_, _ = io.ReadFull(p, tresc)
	var w struct {
		Version struct {
			Name string `json:"name"`
		} `json:"version"`
		Players struct {
			Online int `json:"online"`
			Max    int `json:"max"`
		} `json:"players"`
		Description any    `json:"description"`
		Favicon     string `json:"favicon"`
	}
	if err = json.Unmarshal(tresc, &w); err != nil {
		return o, err
	}
	o = StanSerwera{Dziala: true, Gracze: w.Players.Online, Miejsc: w.Players.Max, Wersja: przytnij(bezKolorow(w.Version.Name), 60), Ping: -1}
	o.Opis = przytnij(strings.Join(strings.Fields(bezKolorow(tekstCzatu(w.Description, 0))), " "), 160)
	if i := strings.ReplaceAll(w.Favicon, "\n", ""); strings.HasPrefix(i, "data:image/png;base64,") && len(i) < 200_000 {
		o.Ikona = i
	}
	start := time.Now()
	if _, e := k.Write(pakiet(append([]byte{1}, 0, 0, 0, 0, 0, 0, 0, 7))); e == nil {
		if _, e = czytajPakiet(r); e == nil {
			o.Ping = int(math.Ceil(float64(time.Since(start).Microseconds()) / 1000))
		}
	}
	return o, nil
}

func przytnij(s string, n int) string {
	if r := []rune(s); len(r) > n {
		return string(r[:n-1]) + "…"
	}
	return s
}

func tekstCzatu(x any, gleboko int) string {
	if gleboko > 20 {
		return ""
	}
	switch v := x.(type) {
	case string:
		return v
	case []any:
		var b strings.Builder
		for _, e := range v {
			b.WriteString(tekstCzatu(e, gleboko+1))
		}
		return b.String()
	case map[string]any:
		t, _ := v["text"].(string)
		return t + tekstCzatu(v["extra"], gleboko+1)
	}
	return ""
}

var kolory = regexp.MustCompile(`§.`)

func bezKolorow(s string) string { return kolory.ReplaceAllString(s, "") }

// Pingi: wszystkie serwery naraz, ale najwyzej 8 polaczen w tym samym czasie.
func (s *Silnik) Pingi(ctx context.Context) map[string]StanSerwera {
	o := map[string]StanSerwera{}
	var mu sync.Mutex
	var g sync.WaitGroup
	miejsca := make(chan bool, 8)
	for i, x := range s.Serwery() {
		if i >= 60 {
			break
		}
		g.Add(1)
		go func() {
			defer g.Done()
			miejsca <- true
			defer func() { <-miejsca }()
			w, _ := pinguj(ctx, x.Adres)
			mu.Lock()
			o[x.Adres] = w
			mu.Unlock()
		}()
	}
	g.Wait()
	return o
}

// ---------- servers.dat: zwykly NBT bez kompresji ----------

type nbt struct {
	b    []byte
	i    int
	zle  bool
	poz  int
	ruch int
}

func (n *nbt) wez(ile int) []byte {
	if n.zle || ile < 0 || n.i+ile > len(n.b) {
		n.zle = true
		return make([]byte, max(0, min(ile, 8)))
	}
	n.i += ile
	return n.b[n.i-ile : n.i]
}
func (n *nbt) u8() byte      { return n.wez(1)[0] }
func (n *nbt) i32() int      { return int(int32(binary.BigEndian.Uint32(n.wez(4)))) }
func (n *nbt) tekst() string { return mutf8(n.wez(int(binary.BigEndian.Uint16(n.wez(2))))) }

func (n *nbt) wartosc(typ byte) any {
	n.poz++
	n.ruch++
	defer func() { n.poz-- }()
	if n.poz > 60 || n.ruch > 200_000 {
		n.zle = true
	}
	if n.zle {
		return nil
	}
	switch typ {
	case 1:
		return int(int8(n.u8()))
	case 2:
		n.wez(2)
	case 3, 5:
		n.wez(4)
	case 4, 6:
		n.wez(8)
	case 7:
		n.wez(n.i32())
	case 8:
		return n.tekst()
	case 9:
		t, ile := n.u8(), n.i32()
		l := []any{}
		for i := 0; i < ile && !n.zle; i++ {
			l = append(l, n.wartosc(t))
		}
		return l
	case 10:
		m := map[string]any{}
		for !n.zle {
			t := n.u8()
			if t == 0 {
				break
			}
			k := n.tekst()
			m[k] = n.wartosc(t)
		}
		return m
	case 11:
		n.wez(4 * n.i32())
	case 12:
		n.wez(8 * n.i32())
	default:
		n.zle = true
	}
	return nil
}

func serweryZGry(b []byte) (l []Serwer) {
	if len(b) < 4 || b[0] != 10 {
		return
	}
	n := &nbt{b: b, i: 1}
	n.tekst()
	m, _ := n.wartosc(10).(map[string]any)
	s, _ := m["servers"].([]any)
	for _, x := range s {
		w, _ := x.(map[string]any)
		adres, _ := w["ip"].(string)
		nazwa, _ := w["name"].(string)
		ukryty, _ := w["hidden"].(int)
		if adres = strings.TrimSpace(adres); ukryty == 0 && dobryAdres.MatchString(adres) {
			l = append(l, Serwer{Nazwa: bezKolorow(nazwa), Adres: adres, ZGry: true})
		}
	}
	return
}

// mutf8: Java zapisuje znaki spoza podstawowego zakresu jako pary po trzy bajty.
func mutf8(b []byte) string {
	var u []uint16
	for i := 0; i < len(b); {
		switch c := b[i]; {
		case c < 0x80:
			u, i = append(u, uint16(c)), i+1
		case c>>5 == 6 && i+1 < len(b):
			u, i = append(u, uint16(c&0x1f)<<6|uint16(b[i+1]&0x3f)), i+2
		case c>>4 == 14 && i+2 < len(b):
			u, i = append(u, uint16(c&0xf)<<12|uint16(b[i+1]&0x3f)<<6|uint16(b[i+2]&0x3f)), i+3
		default:
			u, i = append(u, 0xfffd), i+1
		}
	}
	return utf16Tekst(u)
}

func utf16Tekst(u []uint16) string            { return string(utf16.Decode(u)) }
func utf16Dopisz(u []uint16, r rune) []uint16 { return utf16.AppendRune(u, r) }
