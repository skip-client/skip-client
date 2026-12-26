module skiplauncher

go 1.24

replace github.com/jchv/go-webview2 => ./lib/go-webview2

replace golang.org/x/sys => ./lib/sys

require (
	github.com/jchv/go-webview2 v0.0.0-00010101000000-000000000000
	golang.org/x/sys v0.0.0
)
