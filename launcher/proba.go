//go:build proba

package main

import "os"

// Tylko do testow: wszystkie adresy na podstawiony serwer.
func init() {
	if a := os.Getenv("SKIP_PROBA"); a != "" {
		zapiszAdres = true
		adresFabric, adresModrinth, adresGithub, zrodlaPlikow = a+"/fabric", a+"/modrinth", a+"/github", []string{a + "/pliki/"}
		adresyNickow, adresSesji, adresTekstur = []string{a + "/nick/"}, a+"/sesja/", a+"/tekstury/"
	}
}
