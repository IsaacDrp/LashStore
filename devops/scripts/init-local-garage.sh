#!/usr/bin/env bash
set -euo pipefail

# Inicializa el nodo local de Garage v2:
#   1. Aplica el layout de almacenamiento (1 nodo, zona local) si aún no tiene rol.
#   2. Crea el bucket `lash-store-evidencias` si no existe.
#   3. Crea la key S3 local y otorga permisos --read --write --owner sobre el bucket.

CONTAINER="${GARAGE_CONTAINER:-lashstore-local-garage}"
BUCKET="${GARAGE_BUCKET:-lash-store-evidencias}"
KEY_NAME="${GARAGE_KEY_NAME:-lashstore-local-key}"
CAPACITY="${GARAGE_LOCAL_CAPACITY:-10G}"
ZONE="${GARAGE_LOCAL_ZONE:-local}"

garage_cli() {
  docker exec "$CONTAINER" /garage -c /etc/garage.toml "$@"
}

if ! docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null | grep -qx 'true'; then
  echo "ERROR: El contenedor '$CONTAINER' no está corriendo. Ejecuta primero: docker compose up -d garage" >&2
  exit 1
fi

echo "Esperando a que Garage responda en '$CONTAINER'..."
for _ in $(seq 1 30); do
  if garage_cli status >/dev/null 2>&1; then
    break
  fi
  sleep 1
done

NODE_ID="$(garage_cli node id -q | tail -n1 | cut -d'@' -f1)"
if [ -z "$NODE_ID" ]; then
  echo "ERROR: No se pudo obtener el Node ID de Garage." >&2
  exit 1
fi
echo "Node ID detectado: $NODE_ID"

STATUS_OUT="$(garage_cli status)"
if echo "$STATUS_OUT" | grep -q "NO ROLE ASSIGNED"; then
  LAYOUT_SHOW="$(garage_cli layout show)"
  CURRENT_VER="$(echo "$LAYOUT_SHOW" | sed -n 's/.*Current cluster layout version: \([0-9][0-9]*\).*/\1/p' | head -n1)"
  CURRENT_VER="${CURRENT_VER:-0}"
  NEXT_VER=$((CURRENT_VER + 1))

  echo "Asignando layout local (zona='$ZONE', capacidad='$CAPACITY', version=$NEXT_VER)..."
  garage_cli layout assign -z "$ZONE" -c "$CAPACITY" -t "$ZONE" "$NODE_ID"
  garage_cli layout apply --version "$NEXT_VER"
else
  echo "El nodo ya tiene un layout asignado; omitiendo 'layout assign'."
fi

if ! garage_cli bucket info "$BUCKET" >/dev/null 2>&1; then
  echo "Creando bucket '$BUCKET'..."
  garage_cli bucket create "$BUCKET"
else
  echo "Bucket '$BUCKET' ya existe."
fi

if ! garage_cli key info "$KEY_NAME" >/dev/null 2>&1; then
  echo "Creando key S3 '$KEY_NAME'..."
  KEY_OUTPUT="$(garage_cli key create "$KEY_NAME")"
else
  echo "Key S3 '$KEY_NAME' ya existe. Mostrando credenciales actuales:"
  KEY_OUTPUT="$(garage_cli key info --show-secret "$KEY_NAME")"
fi

echo "Otorgando permisos (--read --write --owner) al bucket '$BUCKET' para '$KEY_NAME'..."
garage_cli bucket allow --read --write --owner "$BUCKET" --key "$KEY_NAME" >/dev/null

echo
echo "=== Credenciales S3 locales de Garage ==="
echo "$KEY_OUTPUT"
echo "========================================"
echo "Copia 'Key ID' a GARAGE_ACCESS_KEY y 'Secret key' a GARAGE_SECRET_KEY en .env,"
echo "y luego ejecuta: docker compose up -d"
