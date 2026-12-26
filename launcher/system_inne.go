//go:build !windows

package main

// Tylko do testow poza Windowsem.

import (
	"log"
	"os"
	"path/filepath"
)

func folderMinecrafta() string { return filepath.Join(os.Getenv("APPDATA"), ".minecraft") }
func folderDanych() string     { return filepath.Join(os.Getenv("LOCALAPPDATA"), "SkipLauncher") }
func pamiecGB() int            { return 16 }
func jezykSystemu() string     { return "pl" }
func launcherDziala() bool     { return os.Getenv("SKIP_DZIALA") != "" }
func otworz(co, arg string) error {
	log.Println("otwieram", co, arg)
	return nil
}
func otworzMinecrafta(mc string) error { return otworz("minecraft", "") }
func komunikat(t string)               { log.Println(t) }
