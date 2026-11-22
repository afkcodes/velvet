# Velvet home server

AIOStreams on the home server, reached over Tailscale; ProtonVPN (gluetun) only for lookups your ISP
blocks. The full reasoning is in the "Velvet Build Plan" doc (Home server setup, India ISP blocks).

## Chosen setup

| Piece | Choice |
| --- | --- |
| OS | Ubuntu Server 24.04 LTS (keep the current OS if the server already runs Docker: Unraid, TrueNAS, Proxmox VM/LXC all work) |
| Containers | `compose.yaml`: AIOStreams v2.38.1 + gluetun v3 (ProtonVPN WireGuard, Singapore, HTTP proxy) |
| Access | Tailscale on the server, Fire TV and phone; `tailscale serve` gives the HTTPS address |
| Blocked sites | Whatever `netcheck.py` flags goes into `ADDON_PROXY_CONFIG`; nothing else touches the VPN |
| Ports | None open to the internet; both containers bind to 127.0.0.1 |

## Steps

```sh
# 1. Docker and Tailscale (Ubuntu)
curl -fsSL https://get.docker.com | sh
curl -fsSL https://tailscale.com/install.sh | sh
sudo tailscale up                      # also install Tailscale on the Fire TV and phone

# 2. Files
sudo mkdir -p /srv/velvet && sudo chown $USER /srv/velvet
cp compose.yaml .env.example proton.env.example netcheck.py /srv/velvet/ && cd /srv/velvet
cp .env.example .env && cp proton.env.example proton.env
openssl rand -hex 32                   # paste as SECRET_KEY in .env (never change it later)
# fill AIOSTREAMS_AUTH in .env and WIREGUARD_PRIVATE_KEY in proton.env

# 3. Start, then give AIOStreams its HTTPS address
docker compose up -d
sudo tailscale serve --bg 3000         # prints https://<server>.<tailnet>.ts.net
# put that in BASE_URL, then:
docker compose up -d

# 4. Find blocked sites and send them through Proton
python3 netcheck.py                    # run twice, a few minutes apart
python3 netcheck.py --proxy http://localhost:8888
# paste the printed ADDON_PROXY_CONFIG into .env, then:
docker compose up -d
```

5. Open `BASE_URL` in a browser on the phone (over Tailscale), log in, and add Newshosting,
   EasyUsenet (backup), the four indexers, Easynews, TorBox and the torrent add-ons with Service Wrap on.
   Save and copy the manifest URL; paste it into Stremio on the PC to check a film and an episode play.
6. Back up `/srv/velvet/data` nightly, e.g. `crontab -e`:
   `0 4 * * * tar czf /backup/velvet-data.tgz -C /srv/velvet data`

Updating AIOStreams: change the image tag in `compose.yaml` to a newer release, then `docker compose up -d`.
