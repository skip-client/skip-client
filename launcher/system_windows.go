//go:build windows

package main

import (
	"errors"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

const paczkaSklepu = "Microsoft.4297127D64EC6_8wekyb3d8bbwe"

func folderMinecrafta() string { return filepath.Join(os.Getenv("APPDATA"), ".minecraft") }
func folderDanych() string     { return filepath.Join(os.Getenv("LOCALAPPDATA"), "SkipLauncher") }

func pamiecGB() int {
	var m struct {
		Dlugosc, Zajete                                                         uint32
		Cala, Wolna, StronyCale, StronyWolne, WirtCala, WirtWolna, WirtRozszerz uint64
	}
	m.Dlugosc = uint32(unsafe.Sizeof(m))
	if r, _, _ := windows.NewLazySystemDLL("kernel32.dll").NewProc("GlobalMemoryStatusEx").Call(uintptr(unsafe.Pointer(&m))); r == 0 {
		return 0
	}
	return int((m.Cala + 1<<29) >> 30)
}

func jezykSystemu() string {
	l, _ := windows.GetUserPreferredUILanguages(windows.MUI_LANGUAGE_NAME)
	if len(l) > 0 && !strings.HasPrefix(strings.ToLower(l[0]), "pl") {
		return "en"
	}
	return "pl"
}

// uruchomione zwraca nazwy dzialajacych programow (malymi literami).
func uruchomione() map[string]bool {
	m := map[string]bool{}
	h, err := windows.CreateToolhelp32Snapshot(windows.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return m
	}
	defer windows.CloseHandle(h)
	var p windows.ProcessEntry32
	p.Size = uint32(unsafe.Sizeof(p))
	for err = windows.Process32First(h, &p); err == nil; err = windows.Process32Next(h, &p) {
		m[strings.ToLower(windows.UTF16ToString(p.ExeFile[:]))] = true
	}
	return m
}

func launcherDziala() bool {
	u := uruchomione()
	return u["minecraftlauncher.exe"] || u["minecraft.exe"]
}

func otworz(co, arg string) error {
	c, err := windows.UTF16PtrFromString(co)
	if err != nil {
		return err
	}
	var a *uint16
	if arg != "" {
		if a, err = windows.UTF16PtrFromString(arg); err != nil {
			return err
		}
	}
	return windows.ShellExecute(0, windows.StringToUTF16Ptr("open"), c, a, nil, windows.SW_SHOWNORMAL)
}

// znajdzMinecrafta: zwykly launcher (sciezka) i ten ze sklepu Windows.
func znajdzMinecrafta() (klasyczny string, sklep bool) {
	for _, z := range []string{"ProgramFiles(x86)", "ProgramFiles"} {
		for _, f := range []string{"Minecraft Launcher", "Minecraft"} {
			p := filepath.Join(os.Getenv(z), f, "MinecraftLauncher.exe")
			if _, err := os.Stat(p); os.Getenv(z) != "" && err == nil && klasyczny == "" {
				klasyczny = p
			}
		}
	}
	_, err := os.Stat(filepath.Join(os.Getenv("LOCALAPPDATA"), "Packages", paczkaSklepu))
	return klasyczny, err == nil
}

func maLauncher(string) bool {
	k, s := znajdzMinecrafta()
	return k != "" || s
}

func nazwyProfili() (l []string) {
	k, s := znajdzMinecrafta()
	if k != "" {
		l = append(l, "launcher_profiles.json")
	}
	if s {
		l = append(l, "launcher_profiles_microsoft_store.json")
	}
	return
}

// zamknijMinecrafta prosi launcher o zamkniecie, tak jak krzyzykiem, i chwile czeka.
func zamknijMinecrafta() bool {
	for _, n := range []string{"MinecraftLauncher.exe", "Minecraft.exe"} {
		_ = ukryty("taskkill", "/im", n).Run()
	}
	for i := 0; i < 24; i++ {
		if !launcherDziala() {
			time.Sleep(400 * time.Millisecond) // zdazy dopisac swoje pliki
			return true
		}
		time.Sleep(250 * time.Millisecond)
	}
	return false
}

func ukryty(co string, arg ...string) *exec.Cmd {
	c := exec.Command(co, arg...)
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: windows.CREATE_NO_WINDOW}
	return c
}

func wolneMiejsce(p string) int64 {
	for !istnieje(p) && filepath.Dir(p) != p {
		p = filepath.Dir(p)
	}
	u, err := windows.UTF16PtrFromString(p)
	var ile uint64
	if err != nil || windows.GetDiskFreeSpaceEx(u, &ile, nil, nil) != nil {
		return -1
	}
	return int64(min(ile, 1<<62))
}

// uruchomInstalator: pasek postepu Windowsa i pytanie o zgode administratora.
func uruchomInstalator(p string) error {
	err := exec.Command(filepath.Join(os.Getenv("SystemRoot"), "System32", "msiexec.exe"), "/i", p, "/passive", "/norestart").Run()
	var k *exec.ExitError
	if errors.As(err, &k) {
		switch k.ExitCode() {
		case 3010: // gotowe, tylko cos chce restartu
			return nil
		case 1602, 1223:
			return blad("zgoda", err)
		}
	}
	if err != nil {
		return blad("instalator", err)
	}
	return nil
}

// podpis sprawdza podpis cyfrowy pliku i mowi, kto go zlozyl.
func podpis(p string) (string, error) {
	u, err := windows.UTF16PtrFromString(p)
	if err != nil {
		return "", err
	}
	f := &windows.WinTrustFileInfo{Size: uint32(unsafe.Sizeof(windows.WinTrustFileInfo{})), FilePath: u}
	d := &windows.WinTrustData{Size: uint32(unsafe.Sizeof(windows.WinTrustData{})), UIChoice: windows.WTD_UI_NONE, RevocationChecks: windows.WTD_REVOKE_NONE,
		UnionChoice: windows.WTD_CHOICE_FILE, FileOrCatalogOrBlobOrSgnrOrCert: unsafe.Pointer(f), StateAction: windows.WTD_STATEACTION_VERIFY}
	err = windows.WinVerifyTrustEx(windows.InvalidHWND, &windows.WINTRUST_ACTION_GENERIC_VERIFY_V2, d)
	defer func() {
		d.StateAction = windows.WTD_STATEACTION_CLOSE
		_ = windows.WinVerifyTrustEx(windows.InvalidHWND, &windows.WINTRUST_ACTION_GENERIC_VERIFY_V2, d)
	}()
	if err != nil {
		return "", err
	}
	w := windows.NewLazySystemDLL("wintrust.dll")
	a, _, _ := w.NewProc("WTHelperProvDataFromStateData").Call(uintptr(d.StateData))
	if a != 0 {
		a, _, _ = w.NewProc("WTHelperGetProvSignerFromChain").Call(a, 0, 0, 0)
	}
	if a != 0 {
		a, _, _ = w.NewProc("WTHelperGetProvCertFromChain").Call(a, 0)
	}
	if a == 0 {
		return "", errors.New("nie wiadomo, kto podpisal")
	}
	c := *(**windows.CertContext)(unsafe.Add(*(*unsafe.Pointer)(unsafe.Pointer(&a)), 8)) // CRYPT_PROVIDER_CERT: rozmiar, potem certyfikat
	n := make([]uint16, 256)
	windows.CertGetNameString(c, windows.CERT_NAME_SIMPLE_DISPLAY_TYPE, 0, nil, &n[0], uint32(len(n)))
	return windows.UTF16ToString(n), nil
}

// otworzMinecrafta: najpierw wersja, ktorej profile sa swiezsze, potem ta druga.
func otworzMinecrafta(mc string) error {
	klasyczny, sklep := znajdzMinecrafta()
	a, errA := os.Stat(filepath.Join(mc, "launcher_profiles.json"))
	b, errB := os.Stat(filepath.Join(mc, "launcher_profiles_microsoft_store.json"))
	woliSklep := sklep && errB == nil && (errA != nil || klasyczny == "" || b.ModTime().After(a.ModTime()))
	if klasyczny != "" && !woliSklep {
		return otworz(klasyczny, "")
	}
	if sklep {
		return otworz("explorer.exe", `shell:AppsFolder\`+paczkaSklepu+`!Minecraft`)
	}
	return errors.New("nie znalazlem launchera Minecrafta")
}

func komunikat(tekst string) {
	t, _ := windows.UTF16PtrFromString(tekst)
	n, _ := windows.UTF16PtrFromString("Skip Launcher")
	_, _ = windows.MessageBox(0, t, n, windows.MB_OK|windows.MB_ICONINFORMATION)
}
