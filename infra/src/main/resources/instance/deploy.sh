#!/bin/bash
# Despliega la app en la instancia. Lo escribe y lo corre el documento de Run Command del stack,
# con la imagen, el nombre del sitio y los parámetros de Parameter Store con los secretos.
set -euo pipefail

: "${APP_IMAGE:?Falta APP_IMAGE}"
: "${SITE_ADDRESS:?Falta SITE_ADDRESS}"
: "${MONGODB_URI_PARAMETER:?Falta MONGODB_URI_PARAMETER}"
: "${API_KEY_PARAMETER:?Falta API_KEY_PARAMETER}"

cd "$(dirname "$0")"

# El primer despliegue puede llegar mientras el user data todavía instala Docker.
cloud-init status --wait > /dev/null || true

secret() {
  aws ssm get-parameter --region us-east-1 --name "$1" --with-decryption \
    --query Parameter.Value --output text
}

# Los secretos van a un archivo que solo root lee, sin pasar por la línea de comandos.
mongodb_uri=$(secret "$MONGODB_URI_PARAMETER")
api_key=$(secret "$API_KEY_PARAMETER")
(
  umask 077
  printf 'MONGODB_URI=%s\nAPI_KEY=%s\n' "$mongodb_uri" "$api_key" > secrets.env
)
printf 'APP_IMAGE=%s\nSITE_ADDRESS=%s\n' "$APP_IMAGE" "$SITE_ADDRESS" > .env

docker compose pull --quiet
docker compose up --detach --remove-orphans

echo "Esperando a que la app esté lista..."
for _ in $(seq 60); do
  if curl --silent --fail http://127.0.0.1:8080/actuator/health/readiness > /dev/null; then
    # Las imágenes que ya no usa ningún contenedor, como la versión anterior de la app.
    docker image prune --all --force > /dev/null
    echo "Lista en https://${SITE_ADDRESS}"
    exit 0
  fi
  sleep 5
done

echo "La app no estuvo lista en 5 minutos." >&2
docker compose ps --all >&2
# Los logs de la app no van aquí: esta salida termina en el log público de GitHub Actions.
echo "Sus logs, desde Session Manager: sudo docker compose -f ${PWD}/compose.yaml logs app" >&2
exit 1
