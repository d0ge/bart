#!/bin/bash
set -euo pipefail
IFS=$'\n\t'

# Preserve Docker's internal DNS rules before flushing
DOCKER_DNS_RULES=$(iptables-save -t nat | grep "127\.0\.0\.11" || true)

# Flush all existing rules and ipsets
iptables -F; iptables -X
iptables -t nat -F; iptables -t nat -X
iptables -t mangle -F; iptables -t mangle -X
ipset destroy allowed-domains 2>/dev/null || true

# Restore Docker DNS
if [ -n "$DOCKER_DNS_RULES" ]; then
    iptables -t nat -N DOCKER_OUTPUT 2>/dev/null || true
    iptables -t nat -N DOCKER_POSTROUTING 2>/dev/null || true
    echo "$DOCKER_DNS_RULES" | xargs -L 1 iptables -t nat
fi

# Base rules: DNS and loopback
iptables -A OUTPUT -p udp --dport 53 -j ACCEPT
iptables -A INPUT  -p udp --sport 53 -j ACCEPT
iptables -A INPUT  -i lo -j ACCEPT
iptables -A OUTPUT -o lo -j ACCEPT

# Create ipset allowlist
ipset create allowed-domains hash:net

# Resolve api.anthropic.com → add all IPs (CDN may return multiple)
echo "Resolving api.anthropic.com..."
ips=$(dig +noall +answer A api.anthropic.com | awk '$4=="A"{print $5}')
[ -z "$ips" ] && { echo "ERROR: Failed to resolve api.anthropic.com"; exit 1; }
while read -r ip; do
    [[ "$ip" =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}$ ]] || { echo "Invalid IP: $ip"; exit 1; }
    echo "Adding $ip (api.anthropic.com)"
    ipset add allowed-domains "$ip"
done <<< "$ips"

# Detect host subnet (default route)
HOST_IP=$(ip route | grep default | awk '{print $3}')
[ -z "$HOST_IP" ] && { echo "ERROR: Cannot detect host IP"; exit 1; }
HOST_NETWORK=$(echo "$HOST_IP" | sed 's/\.[0-9]*$/.0\/24/')
echo "Host network: $HOST_NETWORK"
iptables -A INPUT  -s "$HOST_NETWORK" -j ACCEPT
iptables -A OUTPUT -d "$HOST_NETWORK" -j ACCEPT

# Resolve host.docker.internal explicitly — on macOS Docker Desktop this is
# 192.168.65.x (outside the bridge subnet), so it needs a separate rule
HOST_DOCKER_IP=$(getent hosts host.docker.internal | awk '{print $1}')
if [ -n "$HOST_DOCKER_IP" ] && [ "$HOST_DOCKER_IP" != "$HOST_IP" ]; then
    echo "host.docker.internal resolves to: $HOST_DOCKER_IP (adding explicit rule)"
    iptables -A INPUT  -s "$HOST_DOCKER_IP" -j ACCEPT
    iptables -A OUTPUT -d "$HOST_DOCKER_IP" -j ACCEPT
fi

# Default DROP policies
iptables -P INPUT DROP
iptables -P FORWARD DROP
iptables -P OUTPUT DROP

# Allow established + allowlisted domains
iptables -A INPUT  -m state --state ESTABLISHED,RELATED -j ACCEPT
iptables -A OUTPUT -m state --state ESTABLISHED,RELATED -j ACCEPT
iptables -A OUTPUT -m set --match-set allowed-domains dst -j ACCEPT
iptables -A OUTPUT -j REJECT --reject-with icmp-admin-prohibited

echo "Firewall applied."

# Verify: general internet must be blocked
if curl --connect-timeout 5 https://example.com >/dev/null 2>&1; then
    echo "ERROR: example.com reachable — firewall failed!"; exit 1
fi
echo "Firewall verification passed."
