#!/bin/sh
cd "$(dirname "$0")" || exit 1
exec java -cp 'app.jar:lib/*' bms.Main
