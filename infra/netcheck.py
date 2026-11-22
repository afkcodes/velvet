#!/usr/bin/env python3
"""
Velvet netcheck: what does this internet connection block?

Run it on the home machine that will run AIOStreams:

    python3 netcheck.py                       # check every host below
    python3 netcheck.py --extra tb-cdn.example:443 --extra my-zilean.host
    python3 netcheck.py --json results.json   # also save the results
    python3 netcheck.py --proxy http://localhost:8888   # re-test blocked sites through ProtonVPN (gluetun)

For each host it compares your ISP's DNS with Cloudflare / Google DNS-over-HTTPS, then tries a real
TLS connection (with the site's name, as AIOStreams would) to each answer. Verdicts:

    ok            works as is
    dns-blocked   your ISP's DNS lies or refuses; the real address works  -> fix: ProtonVPN proxy (it resolves names inside the VPN)
    sni-blocked   the real address answers, but a connection naming the site is cut -> fix: ProtonVPN proxy
    ip-blocked    the real address can't be reached at all (or the site is down) -> fix: ProtonVPN proxy
    no-such-host  no DNS anywhere: the hostname is wrong or the site is gone; check it
    tls-error     certificates fail everywhere: usually this machine's CA store, not a block

Run it twice, a few minutes apart: some ISPs block only some of a site's addresses, so a verdict can
flip between runs. Only Python 3.8+ standard library. Nothing is sent anywhere except the checks themselves.
"""
import argparse
import concurrent.futures as cf
import json
import socket
import ssl
import sys
import urllib.parse
import urllib.error
import urllib.request

# (group, purpose, host, port). Edit freely; --extra adds more.
HOSTS = [
    ("control", "Sanity check", "example.com", 443),
    # torrent lookups (AIOStreams' add-ons and the sites behind them)
    ("torrent", "Torrentio", "torrentio.strem.fun", 443),
    ("torrent", "Comet (ElfHosted)", "comet.elfhosted.com", 443),
    ("torrent", "MediaFusion (ElfHosted)", "mediafusion.elfhosted.com", 443),
    ("torrent", "StremThru Torz (ElfHosted)", "stremthru.elfhosted.com", 443),
    ("torrent", "Knaben", "knaben.org", 443),
    ("torrent", "Knaben API", "api.knaben.org", 443),
    ("torrent", "TorrentGalaxy", "torrentgalaxy.one", 443),
    ("torrent", "TorrentGalaxy (old domain)", "torrentgalaxy.to", 443),
    ("torrent", "Nyaa (anime)", "nyaa.si", 443),
    ("torrent", "Anime Tosho", "animetosho.org", 443),
    ("torrent", "SeaDex", "releases.moe", 443),
    # usenet indexers
    ("indexer", "NZBgeek", "api.nzbgeek.info", 443),
    ("indexer", "DrunkenSlug", "drunkenslug.com", 443),
    ("indexer", "NinjaCentral", "ninjacentral.co.za", 443),
    ("indexer", "altHUB", "api.althub.co.za", 443),
    # usenet providers (NNTP over TLS); check the server names in your accounts
    ("usenet", "Newshosting (NNTP)", "news.newshosting.com", 563),
    ("usenet", "EasyUsenet (NNTP)", "news.easyusenet.nl", 563),
    # direct-play services (video comes from these, so they matter most)
    ("playback", "Easynews", "members.easynews.com", 443),
    ("playback", "TorBox API", "api.torbox.app", 443),
    ("playback", "TorBox", "torbox.app", 443),
    # catalogs, metadata, subtitles
    ("meta", "Cinemeta", "v3-cinemeta.strem.io", 443),
    ("meta", "Metahub images", "images.metahub.space", 443),
    ("meta", "Metahub episode stills", "episodes.metahub.space", 443),
    ("meta", "Anime Kitsu", "anime-kitsu.strem.fun", 443),
    ("meta", "TMDB API", "api.themoviedb.org", 443),
    ("meta", "OpenSubtitles add-on", "opensubtitles-v3.strem.io", 443),
    ("meta", "SubDL", "api.subdl.com", 443),
    ("meta", "SubSource", "api.subsource.net", 443),
    # infrastructure
    ("infra", "AIOStreams image (GHCR)", "ghcr.io", 443),
    ("infra", "Tailscale control", "controlplane.tailscale.com", 443),
    ("infra", "Trakt API", "api.trakt.tv", 443),
]

DOH = [  # IP-addressed endpoints, so they work even when DNS for their names is tampered with
    ("https://1.1.1.1/dns-query?name={}&type=A", {"accept": "application/dns-json"}),
    ("https://8.8.8.8/resolve?name={}&type=A", {}),
]

FIX = {
    "ok": "",
    "dns-blocked": "ProtonVPN lookup proxy",
    "sni-blocked": "ProtonVPN lookup proxy",
    "ip-blocked": "ProtonVPN lookup proxy (or the site is down)",
    "no-such-host": "check the hostname",
    "tls-error": "fix this machine's certificates (python -m pip install certifi)",
}


def tls_context():
    ctx = ssl.create_default_context()
    try:
        import certifi  # optional: fixes Python builds without a CA store
        ctx.load_verify_locations(certifi.where())
    except Exception:
        pass
    return ctx


CTX = tls_context()


def system_dns(host):
    try:
        return sorted({a[4][0] for a in socket.getaddrinfo(host, None, socket.AF_INET)})
    except socket.gaierror:
        return []


def doh_dns(host, timeout):
    for url, headers in DOH:
        try:
            req = urllib.request.Request(url.format(urllib.parse.quote(host)), headers=headers)
            with urllib.request.urlopen(req, timeout=timeout, context=CTX) as r:
                data = json.load(r)
            ips = [a["data"] for a in data.get("Answer", []) if a.get("type") == 1]
            return sorted(set(ips)), data.get("Status", 0)
        except Exception:
            continue
    return None, None  # DoH itself unreachable


def tcp_ok(ip, port, timeout):
    try:
        with socket.create_connection((ip, port), timeout=timeout):
            return True
    except OSError:
        return False


def tls_probe(ip, host, port, timeout):
    """Connect to ip, speak TLS naming `host`. Returns (ok, detail)."""
    try:
        raw = socket.create_connection((ip, port), timeout=timeout)
    except OSError as e:
        return False, f"tcp: {e.__class__.__name__}"
    try:
        with CTX.wrap_socket(raw, server_hostname=host) as s:
            s.settimeout(timeout)
            if port == 443:
                s.sendall(f"HEAD / HTTP/1.1\r\nHost: {host}\r\nUser-Agent: netcheck\r\nConnection: close\r\n\r\n".encode())
                line = s.recv(64).split(b"\r\n")[0].decode(errors="replace")
                return True, line or "tls ok"
            line = s.recv(64).split(b"\r\n")[0].decode(errors="replace")  # NNTP greeting, e.g. "200 ..."
            return True, line or "tls ok"
    except ssl.SSLCertVerificationError as e:
        return False, f"cert: {e.verify_message}"
    except (ssl.SSLError, OSError) as e:
        return False, f"tls: {e.__class__.__name__}"
    finally:
        try:
            raw.close()
        except OSError:
            pass


def via_proxy(host, proxy, timeout):
    """Reach https://host/ through an HTTP proxy (gluetun's), as AIOStreams' Addon proxy would."""
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({"https": proxy, "http": proxy}),
                                         urllib.request.HTTPSHandler(context=CTX))
    req = urllib.request.Request(f"https://{host}/", method="HEAD", headers={"User-Agent": "netcheck"})
    try:
        with opener.open(req, timeout=timeout) as r:
            return True, f"HTTP {r.status}"
    except urllib.error.HTTPError as e:  # the site answered, so the path works
        return True, f"HTTP {e.code}"
    except Exception as e:
        return False, e.__class__.__name__


def check(entry, timeout):
    group, purpose, host, port = entry
    sys_ips = system_dns(host)
    doh_ips, doh_status = doh_dns(host, timeout)
    res = {"group": group, "purpose": purpose, "host": host, "port": port,
           "isp_dns": sys_ips, "doh_dns": doh_ips, "detail": ""}

    # 1. does the normal path (ISP DNS) work?
    for ip in sys_ips[:2]:
        ok, detail = tls_probe(ip, host, port, timeout)
        if ok:
            res.update(verdict="ok", detail=detail)
            return res
        res["detail"] = detail
    if not doh_ips:
        if doh_ips is None:
            res.update(verdict="ip-blocked" if sys_ips else "no-such-host",
                       detail=(res["detail"] + "; DoH unreachable too").strip("; "))
        else:
            res.update(verdict="no-such-host" if not sys_ips else "ip-blocked")
        return res

    # 2. does the real address work when we bypass the ISP's DNS?
    last = ""
    for ip in doh_ips[:2]:
        ok, detail = tls_probe(ip, host, port, timeout)
        if ok:
            res.update(verdict="dns-blocked", detail=f"real address works: {detail}")
            return res
        last = detail
    if last.startswith("cert:") and res["detail"].startswith("cert:"):
        res.update(verdict="tls-error", detail=last)
    elif any(tcp_ok(ip, port, timeout) for ip in doh_ips[:2]):
        res.update(verdict="sni-blocked", detail=f"tcp opens, connection naming the site is cut ({last})")
    else:
        res.update(verdict="ip-blocked", detail=last)
    return res


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--extra", action="append", default=[], metavar="HOST[:PORT]", help="another host to check (repeatable)")
    ap.add_argument("--timeout", type=float, default=8.0, help="seconds per connection (default 8)")
    ap.add_argument("--json", metavar="FILE", help="also write the results as JSON")
    ap.add_argument("--proxy", metavar="URL", help="re-test blocked web hosts through this HTTP proxy, e.g. http://localhost:8888 (gluetun + ProtonVPN)")
    args = ap.parse_args()

    entries = list(HOSTS)
    for x in args.extra:
        host, _, port = x.partition(":")
        entries.append(("extra", "Added with --extra", host, int(port or 443)))

    print(f"Checking {len(entries)} hosts (timeout {args.timeout:g}s)...\n")
    with cf.ThreadPoolExecutor(max_workers=12) as ex:
        results = list(ex.map(lambda e: check(e, args.timeout), entries))

    w = max(len(r["purpose"]) for r in results)
    hw = max(len(f"{r['host']}:{r['port']}") for r in results)
    group = None
    for r in results:
        if r["group"] != group:
            group = r["group"]
            print(f"\n[{group}]")
        mark = "  " if r["verdict"] == "ok" else "!!"
        fix = FIX[r["verdict"]]
        hp = f"{r['host']}:{r['port']}"
        print(f" {mark} {r['purpose']:<{w}}  {hp:<{hw}}  {r['verdict']:<12} {('-> ' + fix) if fix else ''}".rstrip())
        if r["verdict"] != "ok" and r["detail"]:
            print(f"    {'':<{w}}  {r['detail']}")

    bad = [r for r in results if r["verdict"] != "ok"]
    control = next((r for r in results if r["group"] == "control"), None)
    print("\nSummary")
    if control and control["verdict"] != "ok":
        print("  The sanity check failed: this machine may be offline. Results below are not meaningful.")
    if not bad:
        print("  Nothing is blocked. No encrypted DNS or ProtonVPN proxy needed.")
    for v in ("dns-blocked", "sni-blocked", "ip-blocked", "no-such-host", "tls-error"):
        hosts = [r["host"] for r in bad if r["verdict"] == v]
        if hosts:
            print(f"  {v:<12} ({len(hosts)}): {', '.join(hosts)}")

    if args.proxy and bad:
        print(f"\nThrough the proxy {args.proxy}")
        for r in bad:
            if r["port"] != 443 or r["verdict"] in ("no-such-host", "tls-error"):
                continue
            ok, detail = via_proxy(r["host"], args.proxy, args.timeout)
            r["via_proxy"] = "ok" if ok else f"fails ({detail})"
            print(f"  {'ok   ' if ok else 'FAILS'} {r['host']}  {detail}")

    lookup = [r["host"] for r in bad if r["verdict"] in ("dns-blocked", "sni-blocked", "ip-blocked")
              and r["group"] in ("torrent", "indexer", "meta", "extra")]
    if lookup:
        print("\n  Next: send these lookups through ProtonVPN (gluetun). In AIOStreams' settings or .env:")
        print("    Addon proxy URL (ADDON_PROXY):           http://gluetun:8888")
        print("    Addon proxy config (ADDON_PROXY_CONFIG): " + ",".join(["*:false"] + [f"{h}:true" for h in lookup]))
        print("    (check the exact format against the setting's description in your AIOStreams version)")
    usenet = [r["host"] for r in bad if r["verdict"] in ("dns-blocked", "sni-blocked", "ip-blocked") and r["group"] == "usenet"]
    playback = [r for r in bad if r["group"] == "playback" and r["verdict"] in ("dns-blocked", "sni-blocked", "ip-blocked")]
    if usenet:
        print("\n  Careful: Usenet servers are blocked: " + ", ".join(usenet))
        print("  Put the whole AIOStreams container behind gluetun (network_mode: service:gluetun); see the plan's alternatives.")
    if playback:
        print("\n  Careful: the TV plays these directly and they are blocked: " + ", ".join(r["host"] for r in playback))
        if all(r["verdict"] == "dns-blocked" for r in playback):
            print("  Fix: set DNS-over-HTTPS (Cloudflare or Quad9) on your router so the TV resolves them properly.")
        else:
            print("  DNS on the router won't be enough; tell Claude the results and we'll pick a fix.")

    if args.json:
        with open(args.json, "w") as f:
            json.dump(results, f, indent=2)
        print(f"\nSaved {args.json}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
