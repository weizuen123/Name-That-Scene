#!/usr/bin/env bash
# Renders the Play Store graphics from make.html into out/ with headless Chrome.
# Run from Git Bash: bash docs/store/render.sh
set -euo pipefail
cd "$(dirname "$0")"
CHROME="${CHROME:-/c/Program Files/Google/Chrome/Application/chrome.exe}"
PAGE="file:///$(pwd -W)/make.html"
mkdir -p out

render() { # name width height [extra chrome flags]
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --virtual-time-budget=8000 --window-size="$2,$3" --screenshot="$(pwd -W)/out/$1.png" ${4:-} "$PAGE#$1" 2>/dev/null
}

for i in 1 2 3 4 5 6; do render "shot-$i" 1080 1920; done
render feature 1024 500
render icon 512 512
# Play wants the icon as a 32-bit PNG; Chrome saves 24-bit, so redraw it with an alpha channel.
powershell -NoProfile -Command "Add-Type -AssemblyName System.Drawing; \$p='$(pwd -W)/out/icon.png'; \$s=[System.Drawing.Image]::FromFile(\$p); \$b=New-Object System.Drawing.Bitmap 512,512,([System.Drawing.Imaging.PixelFormat]::Format32bppArgb); \$g=[System.Drawing.Graphics]::FromImage(\$b); \$g.DrawImage(\$s,0,0,512,512); \$g.Dispose(); \$s.Dispose(); \$b.Save(\$p,[System.Drawing.Imaging.ImageFormat]::Png); \$b.Dispose()"
ls -l out
