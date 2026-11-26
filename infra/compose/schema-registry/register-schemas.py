#!/usr/bin/env python3
"""Registers every contract in contracts/ with the schema registry (Apicurio Registry 3, ADR 0016).

Event and command schemas (JSON Schema) are checked against every version registered before them:
the global rule is COMPATIBILITY = FORWARD_TRANSITIVE, so consumers built from any earlier version
can still read what the new version describes. A producer may add fields; it may not remove or retype
one. A breaking change is a new file (<name>.v2.json) and so a new artifact. The OpenAPI and AsyncAPI
files (group api) are checked the other way round, BACKWARD_TRANSITIVE: a new version must still serve the
clients of every earlier one.

Registering unchanged files again finds the existing version, so the script is safe to run at any time.
It exits with 1 and lists the causes if the registry rejects a file.

Environment: REGISTRY_URL (default http://localhost:8091), CONTRACTS_DIR (default /contracts).
"""
import json
import os
import pathlib
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

REGISTRY = os.environ.get("REGISTRY_URL", "http://localhost:8091").rstrip("/") + "/apis/registry/v3"
CONTRACTS = pathlib.Path(os.environ.get("CONTRACTS_DIR", "/contracts"))
RULES = {"COMPATIBILITY": "FORWARD_TRANSITIVE", "VALIDITY": "FULL"}
# HTTP APIs evolve the other way round: a new version must still serve the clients of every earlier one, so new
# endpoints and optional fields are fine and a removed endpoint is not. The group rule overrides the global one.
GROUP_RULES = {"api": {"COMPATIBILITY": "BACKWARD_TRANSITIVE"}}


def call(method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(REGISTRY + path, data=data, method=method,
                                     headers={"Content-Type": "application/json", "Accept": "application/json"})
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            text = response.read().decode()
            return response.status, json.loads(text) if text else None
    except urllib.error.HTTPError as error:
        text = error.read().decode()
        try:
            return error.code, json.loads(text)
        except ValueError:
            return error.code, {"detail": text}


def wait_for_registry():
    for _ in range(60):
        try:
            if call("GET", "/system/info")[0] == 200:
                return
        except OSError:
            pass
        time.sleep(2)
    sys.exit(f"Schema registry at {REGISTRY} did not answer")


def set_global_rules():
    for rule, config in RULES.items():
        status, _ = call("PUT", f"/admin/rules/{rule}", {"ruleType": rule, "config": config})
        if status == 404:
            status, _ = call("POST", "/admin/rules", {"ruleType": rule, "config": config})
        if status not in (200, 204):
            sys.exit(f"Could not set the global rule {rule}={config} (HTTP {status})")


def set_group_rules():
    for group, rules in GROUP_RULES.items():
        for rule, config in rules.items():
            path = f"/groups/{urllib.parse.quote(group)}/rules"
            status, _ = call("PUT", f"{path}/{rule}", {"ruleType": rule, "config": config})
            if status == 404:
                # The group does not exist yet: create it, then the rule.
                call("POST", "/groups", {"groupId": group})
                status, _ = call("POST", path, {"ruleType": rule, "config": config})
            if status not in (200, 204):
                sys.exit(f"Could not set the rule {rule}={config} on group {group} (HTTP {status})")


def contracts():
    """(group, artifactId, artifactType, contentType, file) for every contract, in a stable order."""
    for kind in ("events", "commands"):
        for file in sorted((CONTRACTS / kind).glob("*/*.json")):
            yield f"{kind}.{file.parent.name}", file.stem, "JSON", "application/json", file
    for file in sorted((CONTRACTS / "openapi").glob("*.yaml")):
        yield "api", file.stem, "OPENAPI", "application/x-yaml", file
    yield "api", "asyncapi", "ASYNCAPI", "application/x-yaml", CONTRACTS / "asyncapi.yaml"


def register(group, artifact, artifact_type, content_type, file):
    return call("POST", f"/groups/{urllib.parse.quote(group)}/artifacts?ifExists=FIND_OR_CREATE_VERSION", {
        "artifactId": artifact,
        "artifactType": artifact_type,
        "firstVersion": {"content": {"content": file.read_text(encoding="utf-8"), "contentType": content_type}},
    })


def main():
    wait_for_registry()
    set_global_rules()
    set_group_rules()
    rejected = []
    for group, artifact, artifact_type, content_type, file in contracts():
        status, body = register(group, artifact, artifact_type, content_type, file)
        name = f"{group}/{artifact}"
        if status == 200:
            print(f"{name}: version {body['version']['version']}")
        else:
            causes = [f"{c.get('description')} at {c.get('context')}" for c in (body or {}).get("causes") or []]
            reason = "; ".join(causes) or (body or {}).get("detail") or "no details"
            print(f"{name}: REJECTED (HTTP {status}) {reason}")
            rejected.append(name)
    if rejected:
        print(f"{len(rejected)} contract(s) rejected. A breaking change needs a new versioned file "
              f"(<name>.v<n+1>.json), see ADR 0016.")
        sys.exit(1)
    print("All contracts are registered")


if __name__ == "__main__":
    main()
