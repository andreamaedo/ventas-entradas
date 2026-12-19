#!/bin/bash
# Úsalo cada vez que reinicies el laboratorio: cambia las credenciales de AWS y reinicia los contenedores.
# Uso:  bash actualizar-credenciales.sh
set -e
ENV=~/ventas/.env
[ -f "$ENV" ] || { echo "No existe $ENV. Ejecuta primero preparar-ec2.sh"; exit 1; }
echo "Pega las credenciales nuevas de AWS Details -> AWS CLI -> Show (Ctrl+Shift+V):"
read -r -p "aws_access_key_id: " K
read -r -p "aws_secret_access_key: " S
read -r -p "aws_session_token: " T
[ -n "$K" ] && [ -n "$S" ] && [ -n "$T" ] || { echo "Falta un valor; no se cambió nada."; exit 1; }
grep -vE '^AWS_(ACCESS_KEY_ID|SECRET_ACCESS_KEY|SESSION_TOKEN)=' "$ENV" > "$ENV.tmp"
printf 'AWS_ACCESS_KEY_ID=%s\nAWS_SECRET_ACCESS_KEY=%s\nAWS_SESSION_TOKEN=%s\n' "$K" "$S" "$T" >> "$ENV.tmp"
mv "$ENV.tmp" "$ENV"; chmod 600 "$ENV"
cd ~/ventas && docker compose up -d --force-recreate && docker compose ps
echo "Listo: credenciales actualizadas. Los servicios Java tardan 1 a 2 minutos en partir."
