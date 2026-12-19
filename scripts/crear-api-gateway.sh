#!/bin/bash
# Crea el API Gateway completo: API HTTP, autorizador JWT de Azure, 7 integraciones y 7 rutas.
# Ejecútalo en la EC2 después de preparar-ec2.sh (usa ~/ventas/.env).
# Uso:  bash crear-api-gateway.sh
set -e
[ -f ~/ventas/.env ] || { echo "No existe ~/ventas/.env. Ejecuta primero preparar-ec2.sh"; exit 1; }
valor() { grep -E "^$1=" ~/ventas/.env | head -1 | cut -d= -f2- | sed "s/^'//; s/'$//"; }
export AWS_ACCESS_KEY_ID=$(valor AWS_ACCESS_KEY_ID) AWS_SECRET_ACCESS_KEY=$(valor AWS_SECRET_ACCESS_KEY) AWS_SESSION_TOKEN=$(valor AWS_SESSION_TOKEN)
AZURE_ISSUER_URI=$(valor AZURE_ISSUER_URI); AZURE_AUDIENCE=$(valor AZURE_AUDIENCE)
export AWS_DEFAULT_REGION=us-east-1
NOMBRE=ventas-gateway

IP_DETECTADA=$(curl -s --max-time 5 https://checkip.amazonaws.com || true)
read -r -p "IP elástica de la EC2 [Enter = $IP_DETECTADA]: " IP; IP="${IP:-$IP_DETECTADA}"
echo "Issuer:   $AZURE_ISSUER_URI"
echo "Audience: $AZURE_AUDIENCE"
read -r -p "¿Son el iss y el aud exactos de jwt.ms? (s/n): " OK
[ "$OK" = "s" ] || { echo "Corrige el .env (nano ~/ventas/.env) y vuelve a ejecutar."; exit 1; }

if [ -n "$(aws apigatewayv2 get-apis --query "Items[?Name=='$NOMBRE'].ApiId" --output text)" ]; then
  echo "Ya existe una API llamada $NOMBRE. Bórrala en la consola de API Gateway o cambia NOMBRE en el script."; exit 1
fi

echo "=== Creando la API ==="
API=$(aws apigatewayv2 create-api --name "$NOMBRE" --protocol-type HTTP --query ApiId --output text)
aws apigatewayv2 create-stage --api-id "$API" --stage-name '$default' --auto-deploy >/dev/null

echo "=== Creando el autorizador JWT azure-ad-jwt ==="
AUTH=$(aws apigatewayv2 create-authorizer --api-id "$API" --name azure-ad-jwt --authorizer-type JWT \
  --identity-source '$request.header.Authorization' \
  --jwt-configuration "{\"Audience\":[\"$AZURE_AUDIENCE\"],\"Issuer\":\"$AZURE_ISSUER_URI\"}" \
  --query AuthorizerId --output text)

ruta() {  # ruta METODO /ruta
  local INT
  INT=$(aws apigatewayv2 create-integration --api-id "$API" --integration-type HTTP_PROXY \
    --integration-method "$1" --integration-uri "http://$IP:8080$2" --payload-format-version 1.0 \
    --query IntegrationId --output text)
  aws apigatewayv2 create-route --api-id "$API" --route-key "$1 $2" --target "integrations/$INT" \
    --authorization-type JWT --authorizer-id "$AUTH" >/dev/null
  echo "  OK  $1 $2"
}
echo "=== Creando las 7 rutas ==="
ruta GET  /api/eventos
ruta POST /api/eventos
ruta POST /api/compras
ruta POST /api/compras/procesar
ruta GET  /api/compras
ruta GET  "/api/compras/{codigo}/comprobante"
ruta GET  /api/cola/estado

URL=$(aws apigatewayv2 get-api --api-id "$API" --query ApiEndpoint --output text)
echo
echo "LISTO. Invoke URL (pégala en la variable baseUrl de Postman):"
echo "  $URL"
sleep 3
echo -n "Prueba sin token (debe dar 401): "
curl -s -o /dev/null -w "%{http_code}\n" "$URL/api/eventos"
