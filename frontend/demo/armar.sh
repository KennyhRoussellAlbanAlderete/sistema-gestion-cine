#!/usr/bin/env bash
# Arma el sitio de la demo para GitHub Pages en frontend/demo/_site:
#   /            portada (index.html)
#   /cliente/    web de clientes (build "demo")
#   /panel/      panel administrativo (build "demo")
# Requiere haber ejecutado npm ci en cada frontend.
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf demo/_site && mkdir -p demo/_site
(cd cinema-client && npx ng build --configuration demo)
(cd cinema-frontend && npx ng build --configuration demo)
cp demo/index.html demo/_site/
mkdir -p demo/_site/fuentes
cp cinema-client/node_modules/@fontsource-variable/big-shoulders-display/files/big-shoulders-display-latin-wght-normal.woff2 \
   cinema-client/node_modules/@fontsource-variable/instrument-sans/files/instrument-sans-latin-wght-normal.woff2 demo/_site/fuentes/
cp -r cinema-client/dist/cinema-client/browser demo/_site/cliente
cp -r cinema-frontend/dist/cinema-frontend/browser demo/_site/panel
touch demo/_site/.nojekyll
echo "Sitio listo en frontend/demo/_site"
