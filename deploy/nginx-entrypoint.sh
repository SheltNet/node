#!/bin/sh
set -eu

: "${REALITY_DOMAIN:?REALITY_DOMAIN must be set to the node's DNS name}"
case "$REALITY_DOMAIN" in
  *[!A-Za-z0-9.-]*|'') echo "Invalid REALITY_DOMAIN" >&2; exit 1 ;;
esac

mkdir -p "/etc/letsencrypt/live/$REALITY_DOMAIN" /var/www/certbot
if [ ! -s "/etc/letsencrypt/live/$REALITY_DOMAIN/fullchain.pem" ] || [ ! -s "/etc/letsencrypt/live/$REALITY_DOMAIN/privkey.pem" ]; then
  openssl req -x509 -nodes -newkey rsa:2048 -days 1 \
    -keyout "/etc/letsencrypt/live/$REALITY_DOMAIN/privkey.pem" \
    -out "/etc/letsencrypt/live/$REALITY_DOMAIN/fullchain.pem" \
    -subj "/CN=$REALITY_DOMAIN" >/dev/null 2>&1
  chmod 600 "/etc/letsencrypt/live/$REALITY_DOMAIN/privkey.pem"
fi

envsubst '${REALITY_DOMAIN}' < /opt/shelt-node/deploy/nginx.conf.template > /etc/nginx/nginx.conf
nginx -t
exec nginx -g 'daemon off;'
