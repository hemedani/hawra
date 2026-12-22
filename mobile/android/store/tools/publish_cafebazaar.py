#!/usr/bin/env python3
"""Publish Hawraa (حوراء) to CafeBazaar (Pishkhan API v1).

Two kinds of token exist, and they are NOT interchangeable:

  * Publisher token  (Pishkhan → «API ناشر», one per account)
        Creates a NEW app together with its first release:  POST /v1/apps/
        It cannot touch an existing app.
        Env:  CAFEBAZAAR_PUBLISHER_TOKEN   (or file ~/.hawraa/cafebazaar-publisher.token)

  * App token        (Pishkhan → app → «API پیشخان بازار», one per app)
        Manages releases of that app:  POST /v1/apps/releases/,
        POST /v1/apps/releases/upload/, POST /v1/apps/releases/commit/, …
        Env:  CAFEBAZAAR_APP_TOKEN         (or file ~/.hawraa/cafebazaar-app.token)

Both are sent in the header `CAFEBAZAAR-PISHKHAN-API-SECRET`. Base URL:
https://api.pishkhan.cafebazaar.ir/v1  (docs: developers.cafebazaar.ir/fa/document/feature/pishkhan-api/)

Commands
--------
  status                       Show last uncommitted / committed / published release (app token).
  create-app --confirm         Create the app + first release from listing.json (publisher token).
                               Without --confirm it only prints the request it would send.
  release                      Full app-token flow: ensure draft → upload APK → commit.
  create-release | upload | commit | delete-release   Individual steps.

Examples
--------
  python3 store/tools/publish_cafebazaar.py status
  python3 store/tools/publish_cafebazaar.py create-app                 # dry run (prints plan)
  python3 store/tools/publish_cafebazaar.py create-app --confirm --auto-publish
  python3 store/tools/publish_cafebazaar.py release --auto-publish --rollout 100

Environment
-----------
  CAFEBAZAAR_API_BASE   override the API base (default https://api.pishkhan.cafebazaar.ir/v1)
  CAFEBAZAAR_APK        override APK path (default: <repo>/app_release.apk)
"""
from __future__ import annotations

import argparse
import json
import mimetypes
import os
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STORE = ROOT / "store" / "cafebazaar"
LISTING = STORE / "listing" / "listing.json"
API_BASE = os.environ.get("CAFEBAZAAR_API_BASE", "https://api.pishkhan.cafebazaar.ir/v1").rstrip("/")
HOME = Path.home() / ".hawraa"


# --------------------------------------------------------------------------- tokens


def _token(env_name: str, file_name: str) -> str:
    value = os.environ.get(env_name, "").strip()
    if not value:
        path = HOME / file_name
        if path.exists():
            value = path.read_text(encoding="utf-8").strip()
    if not value:
        sys.exit(
            f"error: no token. Set {env_name} or write it to {HOME / file_name} (chmod 600)."
        )
    return value


def publisher_token() -> str:
    return _token("CAFEBAZAAR_PUBLISHER_TOKEN", "cafebazaar-publisher.token")


def app_token() -> str:
    return _token("CAFEBAZAAR_APP_TOKEN", "cafebazaar-app.token")


# --------------------------------------------------------------------------- http


def _request(method: str, path: str, token: str, *, json_body=None, multipart=None, timeout=120):
    url = f"{API_BASE}{path}"
    headers = {"CAFEBAZAAR-PISHKHAN-API-SECRET": token, "Accept": "application/json"}
    data = None
    if json_body is not None:
        data = json.dumps(json_body, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    elif multipart is not None:
        data, content_type = _encode_multipart(multipart)
        headers["Content-Type"] = content_type
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", "replace")
            return resp.status, _maybe_json(raw)
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        return e.code, _maybe_json(raw)
    except urllib.error.URLError as e:
        return 0, {"type": "network_error", "message": str(e)}


def _maybe_json(raw: str):
    try:
        return json.loads(raw)
    except Exception:
        return raw


def _encode_multipart(parts):
    """parts: list of (name, value) for fields or (name, Path, content_type) for files."""
    boundary = f"----hawraa{uuid.uuid4().hex}"
    out = bytearray()
    for part in parts:
        out += f"--{boundary}\r\n".encode()
        if isinstance(part[1], Path):
            name, path = part[0], part[1]
            ctype = part[2] if len(part) > 2 and part[2] else (
                mimetypes.guess_type(path.name)[0] or "application/octet-stream"
            )
            out += f'Content-Disposition: form-data; name="{name}"; filename="{path.name}"\r\n'.encode()
            out += f"Content-Type: {ctype}\r\n\r\n".encode()
            out += path.read_bytes()
        else:
            name, value = part[0], part[1]
            out += f'Content-Disposition: form-data; name="{name}"\r\n\r\n'.encode()
            out += str(value).encode("utf-8")
        out += b"\r\n"
    out += f"--{boundary}--\r\n".encode()
    return bytes(out), f"multipart/form-data; boundary={boundary}"


def _show(status: int, body) -> bool:
    ok = 200 <= status < 300
    print(("OK " if ok else "!! ") + f"HTTP {status}")
    print(json.dumps(body, ensure_ascii=False, indent=2) if not isinstance(body, str) else body)
    return ok


# --------------------------------------------------------------------------- app-token flow


def cmd_status(_args) -> int:
    token = app_token()
    for path in (
        "/apps/releases/last-published/",
        "/apps/releases/last-committed/",
        "/apps/releases/last-uncommitted/",
    ):
        print(f"\n== GET {path}")
        status, body = _request("GET", path, token, timeout=30)
        _show(status, body)
    return 0


def ensure_draft(token: str) -> None:
    status, body = _request("GET", "/apps/releases/last-uncommitted/", token, timeout=30)
    if status == 200 and isinstance(body, dict) and body.get("type") == "success":
        print("draft release already exists — reusing it")
        return
    print("no uncommitted release — creating one")
    status, body = _request("POST", "/apps/releases/", token, timeout=30)
    if not _show(status, body):
        sys.exit("error: could not create a draft release")


def cmd_create_release(_args) -> int:
    status, body = _request("POST", "/apps/releases/", app_token(), timeout=30)
    return 0 if _show(status, body) else 1


def cmd_delete_release(_args) -> int:
    status, body = _request("DELETE", "/apps/releases/", app_token(), timeout=30)
    return 0 if _show(status, body) else 1


def cmd_upload(args) -> int:
    apk = Path(args.apk or os.environ.get("CAFEBAZAAR_APK") or ROOT / "app_release.apk")
    if not apk.exists():
        sys.exit(f"error: APK not found: {apk}")
    parts = [
        ("architecture", args.architecture),
        ("apk", apk, "application/vnd.android.package-archive"),
    ]
    print(f"uploading {apk.name} ({apk.stat().st_size // 1024} KB), architecture={args.architecture}")
    status, body = _request("POST", "/apps/releases/upload/", app_token(), multipart=parts, timeout=900)
    return 0 if _show(status, body) else 1


def cmd_commit(args) -> int:
    listing = json.loads(LISTING.read_text(encoding="utf-8"))
    payload = {
        "changelog_fa": args.changelog_fa or listing["changelog_fa"],
        "changelog_en": args.changelog_en or listing["changelog_en"],
        "developer_note": args.developer_note or listing["developer_note"],
        "staged_rollout_percentage": int(args.rollout),
        "auto_publish": bool(args.auto_publish),
    }
    print("committing release:")
    print(json.dumps(payload, ensure_ascii=False, indent=2))
    status, body = _request("POST", "/apps/releases/commit/", app_token(), json_body=payload, timeout=60)
    return 0 if _show(status, body) else 1


def cmd_release(args) -> int:
    token = app_token()
    ensure_draft(token)
    rc = cmd_upload(args)
    if rc != 0:
        return rc
    return cmd_commit(args)


# --------------------------------------------------------------------------- publisher flow


def build_create_parts(listing: dict) -> list:
    apk = Path(os.environ.get("CAFEBAZAAR_APK") or ROOT / listing.get("apk", "app_release.apk"))
    if not apk.exists():
        sys.exit(f"error: APK not found: {apk}")
    icon = STORE / listing["icon"]
    screenshots = [STORE / s for s in listing["screenshots"]]
    for f in [icon, *screenshots]:
        if not f.exists():
            sys.exit(f"error: missing asset: {f}")

    fields = [
        ("package_name", listing["package_name"]),
        ("name_fa", listing["app_name_fa"]),
        ("name_en", listing["app_name_en"]),
        ("short_description_fa", listing["short_description_fa"]),
        ("short_description_en", listing["short_description_en"]),
        ("description_fa", listing["description_fa"]),
        ("description_en", listing["description_en"]),
        ("category", listing["category"]),
        ("price", str(listing.get("price_irr", 0))),
        ("issue_api_agent", "true"),
    ]
    support = listing.get("support") or {}
    if support.get("email"):
        fields.append(("email", support["email"]))
    if support.get("website"):
        fields.append(("homepage", support["website"]))
    parts = fields + [
        ("apk", apk, "application/vnd.android.package-archive"),
        ("icon", icon, "image/png"),
    ]
    parts += [("screenshots", s, "image/png") for s in screenshots]
    return parts


def cmd_create_app(args) -> int:
    listing = json.loads(LISTING.read_text(encoding="utf-8"))
    parts = build_create_parts(listing)
    print("POST /apps/  (publisher token → creates the app and its first release)")
    print("fields:")
    for p in parts:
        if isinstance(p[1], Path):
            print(f"  {p[0]:24s} file  {p[1].relative_to(ROOT)} ({p[1].stat().st_size // 1024} KB)")
        else:
            preview = p[1] if len(p[1]) <= 70 else p[1][:67] + "…"
            print(f"  {p[0]:24s} {preview}")
    if not args.confirm:
        print("\nDry run. Re-run with --confirm to actually create the app and submit its first release.")
        print("(The exact field names of POST /apps/ are not published yet; if the server answers 400,")
        print(" check the message and adjust build_create_parts() in this script.)")
        return 0

    status, body = _request("POST", "/apps/", publisher_token(), multipart=parts, timeout=900)
    if not _show(status, body):
        return 1

    # Persist the app token returned by issue_api_agent, for later releases.
    if isinstance(body, dict):
        api_agent = body.get("api_agent") or (body.get("app") or {}).get("api_agent")
        token = None
        if isinstance(api_agent, dict):
            token = api_agent.get("token") or api_agent.get("api_secret")
        if token:
            HOME.mkdir(mode=0o700, parents=True, exist_ok=True)
            dest = HOME / "cafebazaar-app.token"
            dest.write_text(token, encoding="utf-8")
            dest.chmod(0o600)
            print(f"\nSaved app token to {dest} — use it for every future release.")
        else:
            print("\nNo app token in the response (api_agent is null or has a warning).")
            print("Create one in Pishkhan → the app → «API پیشخان بازار» and save it to")
            print(f"  {HOME / 'cafebazaar-app.token'}")
    return 0


# --------------------------------------------------------------------------- cli


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)

    sub.add_parser("status", help="show the latest releases (app token)").set_defaults(func=cmd_status)
    sub.add_parser("create-release", help="create a draft release (app token)").set_defaults(func=cmd_create_release)
    sub.add_parser("delete-release", help="delete the uncommitted release (app token)").set_defaults(func=cmd_delete_release)

    p = sub.add_parser("upload", help="upload the APK to the draft release (app token)")
    p.add_argument("--apk")
    p.add_argument("--architecture", default="all", choices=["all", "armeabi-v7a", "arm64-v8a"])
    p.set_defaults(func=cmd_upload)

    p = sub.add_parser("commit", help="commit the draft release for review (app token)")
    p.add_argument("--changelog-fa")
    p.add_argument("--changelog-en")
    p.add_argument("--developer-note")
    p.add_argument("--rollout", type=int, default=100)
    p.add_argument("--auto-publish", action="store_true")
    p.set_defaults(func=cmd_commit)

    p = sub.add_parser("release", help="draft → upload APK → commit (app token)")
    p.add_argument("--apk")
    p.add_argument("--architecture", default="all", choices=["all", "armeabi-v7a", "arm64-v8a"])
    p.add_argument("--changelog-fa")
    p.add_argument("--changelog-en")
    p.add_argument("--developer-note")
    p.add_argument("--rollout", type=int, default=100)
    p.add_argument("--auto-publish", action="store_true")
    p.set_defaults(func=cmd_release)

    p = sub.add_parser("create-app", help="create app + first release (publisher token)")
    p.add_argument("--confirm", action="store_true")
    p.add_argument("--auto-publish", action="store_true")
    p.set_defaults(func=cmd_create_app)

    args = ap.parse_args()
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
