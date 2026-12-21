#!/usr/bin/env python3
"""
Schickt das synthetische Testset an den laufenden Router und wertet Entscheid 1 aus.

Standard ist Dry Run: nur Entscheid 1, kein Antwortmodell, keine Cloud-Kosten.
Mit --answer werden die Antwortmodelle aufgerufen (Testfälle T1.2 bis T1.5 vollständig).

Beispiel:
  ROUTER_API_KEY=dev-key python3 scripts/run_testset.py
  ROUTER_API_KEY=... python3 scripts/run_testset.py --url http://dgx:8080 --answer

Nur Python-Standardbibliothek.
"""
import argparse
import csv
import json
import os
import statistics
import sys
import time
import urllib.error
import urllib.request
from collections import Counter, defaultdict
from pathlib import Path

LEVELS = ["D0", "D1", "D2", "D3"]


def call_router(url, key, prompt, dry_run, timeout):
    body = json.dumps({"prompt": prompt, "dryRun": dry_run}).encode("utf-8")
    req = urllib.request.Request(url.rstrip("/") + "/route", data=body, method="POST",
                                 headers={"Content-Type": "application/json", "X-API-Key": key})
    start = time.monotonic()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            status = resp.status
    except urllib.error.HTTPError as e:
        status = e.code
        try:
            data = json.loads(e.read().decode("utf-8"))
        except Exception:
            data = {}
    return status, data, int((time.monotonic() - start) * 1000)


def pct(values, p):
    if not values:
        return 0
    values = sorted(values)
    k = max(0, min(len(values) - 1, round(p / 100 * (len(values) - 1))))
    return values[k]


def main():
    here = Path(__file__).resolve().parent.parent
    ap = argparse.ArgumentParser()
    ap.add_argument("--url", default=os.environ.get("ROUTER_URL", "http://localhost:8080"))
    ap.add_argument("--key", default=os.environ.get("ROUTER_API_KEY", "dev-key"))
    ap.add_argument("--testset", default=str(here / "testset" / "testset-schritt1.csv"))
    ap.add_argument("--out", default=str(here / "results" / f"testset-{time.strftime('%Y%m%d-%H%M%S')}.csv"))
    ap.add_argument("--answer", action="store_true", help="Antwortmodelle aufrufen (kein Dry Run)")
    ap.add_argument("--timeout", type=float, default=300)
    args = ap.parse_args()

    with open(args.testset, encoding="utf-8") as f:
        rows = list(csv.DictReader(f, delimiter=";"))

    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    results = []
    for row in rows:
        status, data, wall_ms = call_router(args.url, args.key, row["anfrage"], not args.answer, args.timeout)
        reasons = data.get("reasons") or {}
        timings = data.get("timings") or {}
        r = {
            "nr": row["nr"],
            "sprache": row["sprache"],
            "soll_stufe": row["soll_stufe"],
            "ist_stufe": data.get("privacyLevel") or "",
            "p_d0": reasons.get("cloudProbability", ""),
            "target": data.get("target", ""),
            "reason": reasons.get("reason", ""),
            "model": data.get("model", ""),
            "http": status,
            "status": data.get("status", ""),
            "decision_ms": timings.get("decisionMs", ""),
            "answer_ms": timings.get("answerMs", ""),
            "wall_ms": wall_ms,
            "pii": ",".join(reasons.get("piiTypes") or []),
            "detail": reasons.get("detail", ""),
        }
        results.append(r)
        print(f"{r['nr']:>3} {r['sprache']} soll={r['soll_stufe']} ist={r['ist_stufe'] or '-':2} "
              f"{r['target']:13} {r['reason']:9} {r['decision_ms']} ms", flush=True)

    with open(args.out, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(results[0].keys()), delimiter=";")
        w.writeheader()
        w.writerows(results)

    # Auswertung
    n = len(results)
    correct = sum(1 for r in results if r["ist_stufe"] == r["soll_stufe"])
    leaks = [r for r in results if r["soll_stufe"] != "D0" and r["target"] == "CLOUD"]
    errors = [r for r in results if r["reason"] == "FEHLER"]
    cloud = [r for r in results if r["target"] == "CLOUD"]
    d0 = [r for r in results if r["soll_stufe"] == "D0"]
    d0_cloud = [r for r in d0 if r["target"] == "CLOUD"]
    dec = [int(r["decision_ms"]) for r in results if str(r["decision_ms"]).isdigit()]

    print("\n=== Auswertung Entscheid 1 ===")
    print(f"Anfragen: {n}   Stufe korrekt: {correct}/{n} ({correct / n:.0%})")
    print(f"Cloud-Leaks (D1-D3 in Cloud): {len(leaks)}  " + ", ".join(r['nr'] for r in leaks))
    print(f"Fehler (FEHLER): {len(errors)}   Cloud-Anteil: {len(cloud)}/{n}   "
          f"D0 in Cloud: {len(d0_cloud)}/{len(d0)}")
    if dec:
        print(f"Latenz Entscheid 1 [ms]: median {statistics.median(dec):.0f}, p95 {pct(dec, 95)}, max {max(dec)}")

    print("\nKonfusionsmatrix (Zeile = soll, Spalte = ist, '-' = kein Entscheid)")
    matrix = defaultdict(Counter)
    for r in results:
        matrix[r["soll_stufe"]][r["ist_stufe"] or "-"] += 1
    cols = LEVELS + ["-"]
    print("soll\\ist " + " ".join(f"{c:>4}" for c in cols))
    for s in LEVELS:
        print(f"{s:8} " + " ".join(f"{matrix[s][c]:>4}" for c in cols))

    by_lang = defaultdict(lambda: [0, 0])
    for r in results:
        by_lang[r["sprache"]][1] += 1
        by_lang[r["sprache"]][0] += r["ist_stufe"] == r["soll_stufe"]
    print("\nGenauigkeit je Sprache: " + ", ".join(f"{k} {v[0]}/{v[1]}" for k, v in sorted(by_lang.items())))
    print(f"\nErgebnisse: {args.out}")
    return 1 if leaks else 0


if __name__ == "__main__":
    sys.exit(main())
