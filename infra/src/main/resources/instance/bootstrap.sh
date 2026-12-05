#!/bin/bash
# Primer arranque de la instancia (user data): instala Docker y Docker Compose. La app llega con
# el primer despliegue, cuando GitHub Actions corre el documento de Run Command del stack.
set -euo pipefail

# Amazon Linux 2023 no trae Compose en sus repositorios: se baja de GitHub y se verifica.
COMPOSE_VERSION=v5.8.1
COMPOSE_SHA256=e169103deb35aa6633a78eca0a2a0658275d573dd689a33c839c71badfa00cce

# La Elastic IP se asocia mientras la instancia arranca; al cambiar la IP pública se cortan las
# descargas en curso, así que cada una se reintenta.
retry() {
  local attempt
  for attempt in 1 2 3 4 5; do
    if "$@"; then
      return 0
    fi
    echo "Falló el intento ${attempt} de: $*" >&2
    sleep 15
  done
  return 1
}

retry dnf install -y docker
systemctl enable --now docker

plugins=/usr/local/lib/docker/cli-plugins
install -d "$plugins"
retry curl -fsSL -o "$plugins/docker-compose" \
  "https://github.com/docker/compose/releases/download/${COMPOSE_VERSION}/docker-compose-linux-aarch64"
echo "${COMPOSE_SHA256}  ${plugins}/docker-compose" | sha256sum --check --strict
chmod 755 "$plugins/docker-compose"
docker compose version
