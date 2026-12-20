"""Reuse only the owner's tested squash candidate. A miss always falls back to Gradle."""
import hashlib
import json
import os
import re
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile


def api(path, **kwargs):
    repo = os.environ["GITHUB_REPOSITORY"]
    result = subprocess.run(["gh", "api", f"repos/{repo}/{path}"], check=True,
                            timeout=20, **kwargs)
    if result.stdout is not None:
        return json.loads(result.stdout)


def candidate(repo, sha, parent, tree, code):
    # Direct pushes, forks, other authors, stale bases and unrelated workflows never qualify.
    owner = repo.split("/")[0]
    prs = api(f"commits/{sha}/pulls", stdout=subprocess.PIPE)
    head = next((p["head"]["sha"] for p in prs
                 if p["merged_at"] and p["merge_commit_sha"] == sha
                 and p["base"]["ref"] == "main" and p["base"]["sha"] == parent
                 and p["user"]["login"] == owner and p["head"]["repo"]
                 and p["head"]["repo"]["full_name"] == repo), None)
    if not head:
        return None
    name = f"debug-{tree}-{code}"
    artifacts = api(f"actions/artifacts?name={name}&per_page=10", stdout=subprocess.PIPE)
    for artifact in artifacts["artifacts"]:
        source = artifact["workflow_run"]
        if (artifact["name"] != name or artifact["expired"] or source["head_sha"] != head
                or source["repository_id"] != source["head_repository_id"]):
            continue
        run = api(f"actions/runs/{source['id']}", stdout=subprocess.PIPE)
        if (run["path"] == ".github/workflows/ci.yml" and run["event"] == "pull_request"
                and run["conclusion"] == "success" and run["actor"]["login"] == owner
                and run["head_repository"]["full_name"] == repo and run["head_sha"] == head
                and run["head_commit"]["tree_id"] == tree):
            return artifact
    return None


def signer_digests(output):
    # Build tools 37 label certificates by signature scheme, older releases by signer number.
    return {match.group(1).lower() for line in output.splitlines()
            if (match := re.fullmatch(
                r"(?:Signer #\d+|V\d+(?:\.\d+)? Signer): certificate SHA-256 digest: ([0-9a-fA-F]{64})",
                line.strip()))}


def validate(archive, artifact, apk, code, version):
    with archive.open("rb") as stream:
        digest = "sha256:" + hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != artifact["digest"]:
        raise ValueError("Artifact digest mismatch")
    # Never extract archive paths or execute artifact content.
    with zipfile.ZipFile(archive) as bundle:
        if bundle.namelist() != ["app-debug.apk"] or bundle.infolist()[0].file_size > 200_000_000:
            raise ValueError("Unexpected artifact contents")
        with bundle.open("app-debug.apk") as src, apk.open("wb") as dst:
            shutil.copyfileobj(src, dst)
    tools = max(p.parent for p in (Path(os.environ["ANDROID_HOME"]) / "build-tools").glob("*/aapt")
                if (p.parent / "apksigner").is_file())
    badging = subprocess.check_output([tools / "aapt", "dump", "badging", apk], timeout=12).decode()
    expected = f"package: name='com.bettertick' versionCode='{code}' versionName='{version}'"
    if not badging.startswith(expected):
        raise ValueError("APK package or version mismatch")
    signature = subprocess.check_output(
        [tools / "apksigner", "verify", "--print-certs", apk], timeout=12).decode()
    cert = subprocess.check_output(["keytool", "-exportcert", "-keystore", "app/debug.keystore",
                                    "-alias", "androiddebugkey", "-storepass", "android"], timeout=10)
    if signer_digests(signature) != {hashlib.sha256(cert).hexdigest()}:
        raise ValueError("Unexpected debug signer")


def main():
    repo, sha = os.environ["GITHUB_REPOSITORY"], os.environ["GITHUB_SHA"]
    code, version = os.environ["CI_VERSION_CODE"], os.environ["CI_VERSION_NAME"]
    identities = subprocess.check_output(
        ["git", "show", "-s", "--format=%P %T", "HEAD"], text=True).split()
    if len(identities) != 2:
        return
    parent, tree = identities
    artifact = candidate(repo, sha, parent, tree, code)
    if not artifact:
        print("No matching squash candidate. Building the current checkout.")
        return
    with tempfile.TemporaryDirectory() as tmp:
        archive, apk = Path(tmp) / "candidate.zip", Path(tmp) / "candidate.apk"
        with archive.open("wb") as stream:
            api(f"actions/artifacts/{artifact['id']}/zip", stdout=stream)
        validate(archive, artifact, apk, code, version)
        shutil.copyfile(apk, "Daydrift.apk")
    run_id = artifact["workflow_run"]["id"]
    message = f"Reused validated Debug APK for {sha} from https://github.com/{repo}/actions/runs/{run_id}"
    print(message)
    Path("build.log").write_text(message + "\n")
    Path("build.exit").write_text("exit=0\n")
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        print(f"run={run_id}", file=out)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError, zipfile.BadZipFile) as exc:
        print(f"Candidate unavailable ({type(exc).__name__}). Building the current checkout.")
