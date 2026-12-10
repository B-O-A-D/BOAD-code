"""Stop a dedicated pilot IKEv2 service while neither resolver can answer."""
import argparse
import ipaddress
import subprocess

RESOLVERS = ("10.111.0.2", "fd42:7c0d:ba::2")
CANARY = "boad-filter-health.invalid."


def reconcile(answers, running, change_service):
    healthy = any(answers)
    if healthy != running:
        change_service("start" if healthy else "stop")


def query(resolver, name):
    try:
        reply = subprocess.run(
            ["dig", "-b", resolver, "@" + resolver, name, "A", "+short", "+time=1", "+tries=1"],
            capture_output=True, text=True, timeout=3, check=False,
        )
    except subprocess.TimeoutExpired:
        return []
    return reply.stdout.split() if reply.returncode == 0 else []


def resolver_healthy(resolver):
    if "192.0.2.53" not in query(resolver, CANARY):
        return False
    for answer in query(resolver, "example.com."):
        try:
            if ipaddress.ip_address(answer).is_global:
                return True
        except ValueError:
            continue
    return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("service", help="systemd service used solely for the B.O.A.D. pilot")
    service = parser.parse_args().service
    if not service.endswith(".service") or service.startswith("-"):
        parser.error("provide a systemd .service name")
    status = subprocess.run(["systemctl", "is-active", "--quiet", service], check=False, timeout=5)
    if status.returncode not in (0, 3):
        raise SystemExit("Could not read IKEv2 service state")
    reconcile((resolver_healthy(address) for address in RESOLVERS), status.returncode == 0,
              lambda action: subprocess.run(["systemctl", action, service], check=True, timeout=25))


if __name__ == "__main__":
    main()
