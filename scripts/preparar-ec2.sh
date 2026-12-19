#!/bin/bash
# Prepara la EC2 para la EFT: Docker Compose, contenedores de la S8 y archivo ~/ventas/.env
# Uso:  bash preparar-ec2.sh
set -e
echo "=== 1/4 Docker ==="
if ! command -v docker >/dev/null; then
  sudo yum install -y docker
  sudo systemctl enable --now docker
  sudo usermod -a -G docker ec2-user
  echo "Docker instalado. Cierra esta consola, vuelve a conectarte y ejecuta el script otra vez."
  exit 0
fi
sudo systemctl start docker
if ! docker compose version >/dev/null 2>&1; then
  echo "Instalando Docker Compose..."
  sudo mkdir -p /usr/local/lib/docker/cli-plugins
  sudo curl -sSL https://github.com/docker/compose/releases/latest/download/docker-compose-linux-x86_64 \
    -o /usr/local/lib/docker/cli-plugins/docker-compose
  sudo chmod +x /usr/local/lib/docker/cli-plugins/docker-compose
fi
docker compose version

echo "=== 2/4 Apagando los contenedores de la semana 8 ==="
docker rm -f tickets-api rabbitmq 2>/dev/null || true

echo "=== 3/4 Datos de la semana 8 ==="
VIEJO=""
for f in ~/tickets-api/.env ~/tickets-api/tickets-api/.env; do [ -f "$f" ] && VIEJO="$f" && break; done
leer_viejo() { [ -n "$VIEJO" ] && grep -E "^$1=" "$VIEJO" | head -1 | cut -d= -f2- | sed "s/^'//; s/'$//" || true; }
if [ -n "$VIEJO" ]; then echo "Encontrado: $VIEJO (se reutilizan Oracle, Azure y el bucket)"; else echo "No encontré el .env de la semana 8; te pediré todo."; fi

preguntar() {  # preguntar NOMBRE "texto" [valor por defecto]
  local v
  if [ -n "$3" ]; then read -r -p "$2 [Enter = $3]: " v; v="${v:-$3}"
  else read -r -p "$2: " v; fi
  while [ -z "$v" ]; do read -r -p "  No puede quedar vacío. $2: " v; done
  printf -v "$1" '%s' "$v"
}
echo "=== 4/4 Completa los datos (para pegar: Ctrl+Shift+V) ==="
preguntar DOCKERHUB_USERNAME "Usuario de Docker Hub"
preguntar AWS_ACCESS_KEY_ID "aws_access_key_id"
preguntar AWS_SECRET_ACCESS_KEY "aws_secret_access_key"
preguntar AWS_SESSION_TOKEN "aws_session_token (el largo)"
preguntar S3_BUCKET "Nombre del bucket S3" "$(leer_viejo S3_BUCKET)"
preguntar AZURE_ISSUER_URI "iss del token (jwt.ms)" "$(leer_viejo AZURE_ISSUER_URI)"
preguntar AZURE_AUDIENCE "aud del token (jwt.ms)" "$(leer_viejo AZURE_AUDIENCE)"
preguntar DB_URL "DB_URL de Oracle" "$(leer_viejo DB_URL)"
preguntar DB_USER "DB_USER de Oracle" "$(leer_viejo DB_USER)"
preguntar DB_PASSWORD "DB_PASSWORD de Oracle" "$(leer_viejo DB_PASSWORD)"
preguntar RABBITMQ_PASS "Clave nueva para RabbitMQ (inventa una, sin espacios)" "$(leer_viejo RABBITMQ_PASS)"

# Docker Compose interpreta el signo $: si una clave lo tiene, se guarda entre comillas simples
literal() { case "$1" in *'$'*) printf "'%s'" "$1";; *) printf '%s' "$1";; esac; }
DB_PASSWORD=$(literal "$DB_PASSWORD"); RABBITMQ_PASS=$(literal "$RABBITMQ_PASS")
mkdir -p ~/ventas
cat > ~/ventas/.env <<EOF
DOCKERHUB_USERNAME=$DOCKERHUB_USERNAME
AWS_ACCESS_KEY_ID=$AWS_ACCESS_KEY_ID
AWS_SECRET_ACCESS_KEY=$AWS_SECRET_ACCESS_KEY
AWS_SESSION_TOKEN=$AWS_SESSION_TOKEN
AWS_REGION=us-east-1
S3_BUCKET=$S3_BUCKET
AZURE_ISSUER_URI=$AZURE_ISSUER_URI
AZURE_AUDIENCE=$AZURE_AUDIENCE
RABBITMQ_USER=admin
RABBITMQ_PASS=$RABBITMQ_PASS
DB_URL=$DB_URL
DB_USER=$DB_USER
DB_PASSWORD=$DB_PASSWORD
EOF
chmod 600 ~/ventas/.env
IP=$(curl -s --max-time 5 https://checkip.amazonaws.com || echo "?")
echo
echo "LISTO. Archivo creado: ~/ventas/.env"
echo "IP pública de esta EC2 (secreto EC2_HOST en GitHub): $IP"
echo "Ahora en GitHub: Actions -> última ejecución -> Re-run all jobs"
