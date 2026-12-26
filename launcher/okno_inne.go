//go:build !windows

package main

func jedyne(bool) bool                    { return true }
func pokazOkno(string, string, bool) bool { return false }
