#!/bin/sh
set -eu

: "${REALITY_DOMAIN:?REALITY_DOMAIN must be set to the node's DNS name}"
case "$REALITY_DOMAIN" in
  *[!A-Za-z0-9.-]*|'') echo "Invalid REALITY_DOMAIN" >&2; exit 1 ;;
esac

mkdir -p "/etc/letsencrypt/live" "/etc/letsencrypt/bootstrap/$REALITY_DOMAIN" /var/www/certbot
TLS_CERT_DIR="/etc/letsencrypt/live/$REALITY_DOMAIN"
if [ ! -s "$TLS_CERT_DIR/fullchain.pem" ] || [ ! -s "$TLS_CERT_DIR/privkey.pem" ]; then
  TLS_CERT_DIR="/etc/letsencrypt/bootstrap/$REALITY_DOMAIN"
  openssl req -x509 -nodes -newkey rsa:2048 -days 1 \
    -keyout "/etc/letsencrypt/live/$REALITY_DOMAIN/privkey.pem" \
    -out "/etc/letsencrypt/live/$REALITY_DOMAIN/fullchain.pem" \
    -subj "/CN=$REALITY_DOMAIN" >/dev/null 2>&1
  chmod 600 "/etc/letsencrypt/live/$REALITY_DOMAIN/privkey.pem"
fi

envsubst '${REALITY_DOMAIN} ${TLS_CERT_DIR}' < /opt/shelt-node/deploy/nginx.conf.template > /etc/nginx/nginx.conf
nginx -t
if [ "${NGINX_CONFIG_TEST_ONLY:-false}" = "true" ]; then exit 0; fi
exec nginx -g 'daemon off;'
