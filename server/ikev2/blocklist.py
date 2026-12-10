"""Convert the B.O.A.D. hosts list to an Unbound include file."""
import argparse
import ipaddress
import re
from pathlib import Path

LABEL = re.compile(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
GOOGLE = ("google.com", "google.com.br", "google.pt")
HEALTH_HOST = "boad-filter-health.invalid"


def domains(lines):
    for line in lines:
        for field in line.partition("#")[0].split():
            host = field.lower().rstrip(".")
            if len(host) > 253 or "." not in host or not all(LABEL.fullmatch(label) for label in host.split(".")):
                continue
            try:
                ipaddress.ip_address(host)
            except ValueError:
                yield host


def render(lines):
    blocked = set(domains(lines)) - set(GOOGLE) - {"www." + domain for domain in GOOGLE} - {HEALTH_HOST}
    config = ["server:", f'    local-zone: "{HEALTH_HOST}." static',
              f'    local-data: "{HEALTH_HOST}. 1 IN A 192.0.2.53"']
    for host in sorted(blocked):
        parts = host.split(".")
        if not any(".".join(parts[index:]) in blocked for index in range(1, len(parts) - 1)):
            config.append(f'    local-zone: "{host}." always_nxdomain')
    for host in GOOGLE:
        config.append(f'    local-zone: "{host}." transparent')
        for name in (host, "www." + host):
            config.append(f'    local-data: "{name}. 30 IN A 216.239.38.120"')
    return "\n".join(config) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("files", type=Path, nargs="+")
    args = parser.parse_args()
    print(render(line for path in args.files for line in path.read_text(encoding="utf-8-sig").splitlines()), end="")
