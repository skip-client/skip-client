#!/usr/bin/env bash
# Odpala podana komende do skutku, bo Maven czasem odmawia pobrania ("Too Many Requests"). Blad w kodzie nie jest powtarzany.
for i in 1 2 3 4 5; do
	"$@" 2>&1 | tee /tmp/zbuduj.log; [ "${PIPESTATUS[0]}" = 0 ] && exit 0
	grep -qE "Could not (resolve|GET|HEAD|download)|status code (429|5[0-9][0-9])|Failed to download" /tmp/zbuduj.log || exit 1
	echo "== pobieranie sie nie udalo, proba $i, czekam"; sleep $((i * 40))
done
exit 1
