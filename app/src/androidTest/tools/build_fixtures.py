"""Builds the AiCoreInstallerTest fixture packages.

The M3a fixtures were built ad hoc and their throwaway test key is
gone; this script makes the whole set reproducible: it generates a
FRESH Ed25519 test keypair (never committed — it is a test-only
key), builds every fixture, and prints the TEST_PUBLIC_KEY_B64
line to sync into AiCoreInstallerTest.kt.

Run: python3 build_fixtures.py   (needs openssl in PATH)
"""
import base64
import hashlib
import json
import os
import subprocess
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "assets")
BASELINE_RULES = os.path.join(
    HERE, "..", "..", "..", "..", "core", "data", "src", "main", "assets",
    "rulepack_baseline.json",
)

TINY_MODEL = {
    "formatVersion": 1,
    "runtime": "pakat-linear-1",
    "featureSchemaVersion": 1,
    "categories": [
        "PERSONAL", "BANKING_OTP", "SERVICE", "PROMOTION",
        "SCAM", "PHISHING", "UNKNOWN",
    ],
    "categoryHead": {
        "bias": [0.0] * 7,
        "weights": [{"indices": [0], "values": [0.1]} for _ in range(7)],
    },
    "riskHead": {"bias": 0.0, "weights": {"indices": [1], "values": [0.2]}},
    "trainedOn": "fixture",
    "trainSamples": 0,
}
BAD_MODEL = dict(TINY_MODEL)
BAD_MODEL["categories"] = [
    "SCAM", "BANKING_OTP", "SERVICE", "PROMOTION",
    "PERSONAL", "PHISHING", "UNKNOWN",
]
TINY_CALIBRATOR = {
    "formatVersion": 1,
    "features": [
        "logitPml", "threat", "weakSum", "strongSum",
        "shortUrl", "optOut", "prizeLang",
    ],
    "bias": 0.0,
    "coefficients": [1.0, 0.0, 0.5, 0.0, 0.0, -1.0, 0.0],
    "tWarning": 0.3,
    "tQuarantine": 0.93,
}
TINY_LIMITS = {
    "formatVersion": 1,
    "dMax": 0.15,
    "profileSchemaVersion": 1,
    "featureSchemaVersion": 1,
    "compatibleFeatureSchemaMin": 1,
    "compatibleFeatureSchemaMax": 1,
}

MODEL_FILES = {
    "model/model.json": TINY_MODEL,
    "metadata/calibrator-params.json": TINY_CALIBRATOR,
    "metadata/personalization-limits.json": TINY_LIMITS,
}


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


_key_counter = [0]


def make_keypair(tmp):
    # Unique names per call: two keypairs share the tmp dir, and
    # reusing "priv.pem" would silently swap the signing key.
    _key_counter[0] += 1
    tag = _key_counter[0]
    priv = os.path.join(tmp, f"priv{tag}.pem")
    pub = os.path.join(tmp, f"pub{tag}.pem")
    subprocess.run(
        ["openssl", "genpkey", "-algorithm", "ED25519", "-out", priv],
        check=True, capture_output=True,
    )
    subprocess.run(
        ["openssl", "pkey", "-in", priv, "-pubout", "-out", pub],
        check=True, capture_output=True,
    )
    der = subprocess.run(
        ["openssl", "pkey", "-in", priv, "-pubout", "-outform", "DER"],
        check=True, capture_output=True,
    ).stdout
    return priv, base64.b64encode(der[-32:]).decode()


def sign(priv, data: bytes) -> bytes:
    # pkeyutl wants real files, not stdin.
    with tempfile.NamedTemporaryFile(delete=False) as fh:
        fh.write(data)
        msg_path = fh.name
    sig_path = msg_path + ".sig"
    try:
        subprocess.run(
            ["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", priv,
             "-in", msg_path, "-out", sig_path],
            check=True, capture_output=True,
        )
        return open(sig_path, "rb").read()
    finally:
        os.unlink(msg_path)
        if os.path.exists(sig_path):
            os.unlink(sig_path)


def build_package(path, version_code, payloads, priv, tamper=None):
    manifest = {
        "changelog": [f"fixture v{version_code}"],
        "files": sorted(payloads.keys()),
        "keyId": "test-1",
        "minAppVersionCode": 1,
        "product": "PAKAT_AI_CORE",
        "version": f"1.0.{version_code}",
        "versionCode": version_code,
    }
    manifest_bytes = json.dumps(
        manifest, sort_keys=True, separators=(",", ":"),
    ).encode()
    entries = {"manifest.json": manifest_bytes}
    entries.update(payloads)
    digests = "".join(
        f"{sha256_hex(entries[name])}  {name}\n"
        for name in ["manifest.json"] + sorted(payloads.keys())
    ).encode()
    signature = sign(priv, manifest_bytes)
    if tamper is not None:
        entries[tamper] = entries[tamper] + b" "
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as zf:
        for name, data in entries.items():
            zf.writestr(name, data)
        zf.writestr("signatures/digests.sha256", digests)
        zf.writestr("signatures/manifest.sig", signature)


def main():
    rules = open(BASELINE_RULES, "rb").read()
    model_payloads = {
        name: json.dumps(obj, separators=(",", ":")).encode()
        for name, obj in MODEL_FILES.items()
    }
    bad_model_payloads = dict(model_payloads)
    bad_model_payloads["model/model.json"] = json.dumps(
        BAD_MODEL, separators=(",", ":"),
    ).encode()

    with tempfile.TemporaryDirectory() as tmp:
        priv, pub_b64 = make_keypair(tmp)
        other_priv, _ = make_keypair(tmp)

        def out(name):
            return os.path.join(ASSETS, name)

        build_package(out("aicore_v7.pakat-ai"), 7,
                      {"rules/rules.json": rules}, priv)
        build_package(out("aicore_v8.pakat-ai"), 8,
                      {"rules/rules.json": rules}, priv)
        build_package(out("aicore_badsig.pakat-ai"), 7,
                      {"rules/rules.json": rules}, other_priv)
        build_package(out("aicore_tampered.pakat-ai"), 8,
                      {"rules/rules.json": rules}, priv,
                      tamper="rules/rules.json")
        build_package(out("aicore_v9_model.pakat-ai"), 9,
                      {"rules/rules.json": rules, **model_payloads}, priv)
        build_package(out("aicore_v10_partial.pakat-ai"), 10,
                      {"rules/rules.json": rules,
                       "model/model.json": model_payloads["model/model.json"]},
                      priv)
        build_package(out("aicore_v11_badmodel.pakat-ai"), 11,
                      {"rules/rules.json": rules, **bad_model_payloads}, priv)

    print("fixtures written to", ASSETS)
    print("sync into AiCoreInstallerTest.kt:")
    print(f'    const val TEST_PUBLIC_KEY_B64 = "{pub_b64}"')


if __name__ == "__main__":
    main()
