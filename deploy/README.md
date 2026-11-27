# Node deployment with REALITY Self-steal

The Compose stack adds an Nginx stream edge, a local HTTPS Framevault endpoint, and a Certbot renewal sidecar. Nginx routes the configured node SNI to the Node/Xray service; other TLS SNI keeps using the existing host Nginx Proxy Manager HTTPS listener. TCP 80, 443, 7654, and 45021 are routed through the edge. The API remains available on loopback port 8081 for backend deployment.

Set `REALITY_DOMAIN` to the node hostname and `ACME_EMAIL` to an address for certificate expiry notices. Before a local Compose launch, run `mkdir -p data && touch data/nginx.conf`; the server installer prepares these paths automatically. Point DNS A/AAAA records at the node and allow inbound TCP 80/443 before starting the stack. The first Nginx start creates a temporary self-signed certificate so HTTP-01 can complete; Certbot replaces it and reloads Nginx. The certificate files persist under the bind-mounted `data/letsencrypt` directory.

For Self-steal, keep the existing backend fields and configure the node's `reality_dest` as `nginx-edge:9443`, with `reality_server_names` equal to the node domain. The Docker service name is resolved on the Compose network; no container subnet is embedded. Existing external REALITY targets continue to work unchanged. The internal target is a separate HTTPS listener, so it cannot recurse through the public 443 SNI router.

Validate the rendered configuration with `docker compose config` and `docker compose exec nginx-edge nginx -t`. Test HTTPS with `curl --resolve DOMAIN:443:127.0.0.1 https://DOMAIN/`; the public connection traverses Nginx stream and Xray fallback to Framevault. On certificate renewal, the sidecar runs `nginx -t` before signalling the shared Nginx master to reload.
