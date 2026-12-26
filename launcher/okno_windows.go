//go:build windows

package main

import (
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"time"
	"unsafe"

	webview "github.com/jchv/go-webview2"
	"github.com/jchv/go-webview2/pkg/edge"
	"github.com/jchv/go-webview2/webviewloader"
	"golang.org/x/sys/windows"
)

var user32 = windows.NewLazySystemDLL("user32.dll")

// jedyne: drugie klikniecie w ikone pokazuje okno, ktore juz jest.
func jedyne(czekaj bool) bool {
	n, _ := windows.UTF16PtrFromString(`Local\SkipLauncher`)
	for i := 0; ; i++ {
		h, err := windows.CreateMutex(nil, false, n)
		if err != windows.ERROR_ALREADY_EXISTS {
			return true
		}
		windows.CloseHandle(h)
		if !czekaj || i > 40 { // po aktualizacji poprzednia wersja jeszcze sie zamyka
			break
		}
		time.Sleep(150 * time.Millisecond)
	}
	t, _ := windows.UTF16PtrFromString("Skip Launcher")
	if h, _, _ := user32.NewProc("FindWindowW").Call(0, uintptr(unsafe.Pointer(t))); h != 0 {
		user32.NewProc("ShowWindow").Call(h, windows.SW_RESTORE)
		user32.NewProc("SetForegroundWindow").Call(h)
	}
	return false
}

// pokazOkno wraca dopiero po zamknieciu okna. Falsz = trzeba bylo otworzyc zwykla przegladarke.
func pokazOkno(adres, dane string, wlasne bool) bool {
	runtime.LockOSThread()
	edge.Padlo = func(err any) { // nieodwracalny blad WebView2: startujemy jeszcze raz, juz bez niego
		log.Println("WebView2 padl:", err)
		if ja, e := os.Executable(); e == nil {
			_ = exec.Command(ja, "--przegladarka").Start()
		}
		os.Exit(1)
	}
	if !wlasne {
		log.Println("okno w przegladarce")
	} else if err := webviewloader.Prepare(dane); err != nil {
		log.Println("WebView2Loader:", err)
	} else if w, err := webviewloader.GetInstalledVersion(); err != nil || w == "" {
		log.Println("brak WebView2:", err)
	} else {
		os.Setenv("WEBVIEW2_DEFAULT_BACKGROUND_COLOR", "FF1B1442")
		skala := uint(100)
		if d, _, _ := user32.NewProc("GetDpiForSystem").Call(); d > 0 {
			skala = uint(d) * 100 / 96
		}
		// na laptopie z duzym powiekszeniem okno nie moze wyjsc poza ekran
		metryka := func(n uintptr) uint { r, _, _ := user32.NewProc("GetSystemMetrics").Call(n); return uint(r) }
		szer, wys := 1040*skala/100, 680*skala/100
		if w, h := metryka(16), metryka(17); w > 0 && h > 0 {
			szer, wys = min(szer, w*94/100), min(wys, h*94/100)
		}
		okno := webview.NewWithOptions(webview.WebViewOptions{
			DataPath: filepath.Join(dane, "okno"), AutoFocus: true,
			WindowOptions: webview.WindowOptions{Title: "Skip Launcher", Width: szer, Height: wys, IconId: 1, Center: true},
		})
		if okno != nil {
			ciemny := int32(1)
			windows.NewLazySystemDLL("dwmapi.dll").NewProc("DwmSetWindowAttribute").Call(uintptr(okno.Window()), 20, uintptr(unsafe.Pointer(&ciemny)), 4)
			okno.SetSize(int(min(szer, 720*skala/100)), int(min(wys, 520*skala/100)), webview.HintMin)
			okno.Navigate(adres)
			okno.Run()
			return true
		}
		log.Println("nie udalo sie otworzyc okna")
	}
	// Stary Windows 10 bez WebView2: Edge w trybie aplikacji, a jak go nie ma, domyslna przegladarka.
	for _, z := range []string{"ProgramFiles(x86)", "ProgramFiles"} {
		plik := filepath.Join(os.Getenv(z), "Microsoft", "Edge", "Application", "msedge.exe")
		if _, err := os.Stat(plik); err == nil && exec.Command(plik, "--app="+adres, "--window-size=1040,680").Start() == nil {
			return false
		}
	}
	if err := otworz(adres, ""); err != nil {
		komunikat("Nie udało się otworzyć okna. Zainstaluj Microsoft Edge WebView2 i spróbuj jeszcze raz.")
		os.Exit(1)
	}
	return false
}
