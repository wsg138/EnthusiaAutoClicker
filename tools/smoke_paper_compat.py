"""Pin official Paper binaries and exact-main hosted plugin packages; no player gameplay."""
import hashlib
import io
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import sys
import time
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
import zipfile

DIR = Path(os.environ["RUNNER_TEMP"]) / "enthusia-paper-smoke"
USER_AGENT = "EnthusiaAutoClicker-compat/1.0 (https://github.com/wsg138/EnthusiaAutoClicker)"
JARS = {
    "legacy": (16628334144, "EnthusiaServerAutoClicker.jar",
               "58dcade3b7b17a904f5915f3900654c99ea07016014aa076da140ccd74156017",
               "b8ee12731817c4973ae564e0489b5eddf23c0307978a6381e28336d42c7622a3"),
    "modern": (16628633424, "EnthusiaServerAutoClicker-26.3.jar",
               "af115c2f2751a0995bd09caf7b09bb012eb983ecbb610d7788a96fa259239203",
               "5400e313edf58527070aa7671fbe2c6aaaf816e6c5e33fc441f3b627e17e1da7"),
}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def request(url, **headers):
    return build_opener(NoRedirect).open(
        Request(url, headers={"User-Agent": USER_AGENT, **headers}), timeout=45
    )


def exact_bytes(url, sha, max_bytes):
    with request(url) as response:
        data = response.read(max_bytes + 1)
    if len(data) > max_bytes or hashlib.sha256(data).hexdigest() != sha:
        raise RuntimeError("Download size/digest did not match the published pin")
    return data


def fetch():
    version, build = os.environ["PAPER_VERSION"], int(os.environ["PAPER_BUILD"])
    paper_hash = os.environ["PAPER_SHA256"]
    if not re.fullmatch(r"\d{1,2}\.\d{1,2}(?:\.\d{1,2})?", version):
        raise RuntimeError("Unexpected Paper version")
    with request(f"https://fill.papermc.io/v3/projects/paper/versions/{version}/builds") as response:
        builds = json.load(response)
    download = next(
        x["downloads"]["server:default"] for x in builds
        if x["id"] == build and x["channel"] == "STABLE"
    )
    url = download["url"]
    if urlsplit(url).netloc != "fill-data.papermc.io" or not url.startswith("https://"):
        raise RuntimeError("Unexpected Paper download host")
    if download["checksums"]["sha256"] != paper_hash:
        raise RuntimeError("Paper API digest did not match the workflow pin")
    (DIR / "paper.jar").write_bytes(exact_bytes(url, paper_hash, 100_000_000))
    artifact, filename, zip_hash, jar_hash = JARS[os.environ["PLUGIN_VARIANT"]]
    try:
        with request(
            f"https://api.github.com/repos/wsg138/EnthusiaAutoClicker/actions/artifacts/{artifact}/zip",
            Authorization=f"Bearer {os.environ['GH_TOKEN']}",
            Accept="application/vnd.github+json",
            **{"X-GitHub-Api-Version": "2022-11-28"},
        ):
            raise RuntimeError("GitHub artifact download did not redirect")
    except HTTPError as exc:
        signed_url = exc.headers.get("Location", "")
        error_code = exc.code
        exc.close()
    target = urlsplit(signed_url)
    if (error_code != 302 or target.scheme != "https" or not target.hostname
            or target.username is not None or target.password is not None
            or not target.hostname.endswith((".blob.core.windows.net", ".actions.githubusercontent.com"))):
        raise RuntimeError(f"GitHub returned no expected artifact redirect (HTTP {error_code})")
    try:
        archive = exact_bytes(signed_url, zip_hash, 200_000)
    except Exception:
        raise RuntimeError("Signed artifact ZIP failed download/digest verification") from None
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        if z.namelist() != [filename]:
            raise RuntimeError("Unexpected artifact archive contents")
        jar = z.read(filename)
    if hashlib.sha256(jar).hexdigest() != jar_hash:
        raise RuntimeError("Plugin JAR digest mismatch")
    (DIR / "plugins").mkdir()
    (DIR / "plugins" / filename).write_bytes(jar)
    print(f"Verified Paper {version} build {build} and {filename}; artifact {artifact}")


def smoke():
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
    (DIR / "eula.txt").write_text("eula=true\n", encoding="ascii")
    (DIR / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\n"
        "enable-rcon=false\nenable-query=false\nspawn-protection=0\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\nview-distance=3\nsimulation-distance=3\n",
        encoding="ascii",
    )
    logfile = DIR / "smoke.log"
    with logfile.open("w", encoding="utf-8") as output:
        proc = subprocess.Popen(
            ["java", "-Xms512M", "-Xmx1536M", "-jar", "paper.jar", "--nogui"],
            cwd=DIR, stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT,
            text=True, start_new_session=True,
        )
        def wait_for(needle, timeout=45):
            stop = time.monotonic() + timeout
            while time.monotonic() < stop:
                if needle in logfile.read_text(encoding="utf-8", errors="replace"):
                    return
                if proc.poll() is not None:
                    break
                time.sleep(0.25)
            raise RuntimeError(f"Missing console evidence: {needle}")
        def send(command):
            proc.stdin.write(command + "\n")
            proc.stdin.flush()
        try:
            wait_for("Enabling EnthusiaServerAutoClicker v1.1.1", 240)
            wait_for("For help, type", 90)
            send("autoclick reload")
            wait_for("Enthusia AutoClicker configuration reloaded. Active sessions were stopped.")
            send("autoclick status")
            wait_for("Only players can use this command.")
            send("stop")
            if proc.wait(timeout=60) != 0:
                raise RuntimeError("Paper did not exit successfully")
            wait_for("Disabling EnthusiaServerAutoClicker v1.1.1")
            log = logfile.read_text(encoding="utf-8", errors="replace")
            bad = re.compile(
                r"(?:Error occurred while (?:enabling|disabling)|Could not load).*EnthusiaServerAutoClicker"
                r"|(?:NoClassDefFoundError|NoSuchMethodError|UnsupportedClassVersionError|LinkageError)"
                r"|Unhandled exception executing command.*autoclick",
                re.IGNORECASE,
            )
            if bad.search(log):
                raise RuntimeError("Server log contains a plugin error or JVM linkage failure")
        finally:
            if proc.poll() is None:
                import signal
                try:
                    os.killpg(proc.pid, signal.SIGTERM)
                    proc.wait(timeout=8)
                except subprocess.TimeoutExpired:
                    os.killpg(proc.pid, signal.SIGKILL)
                    proc.wait()
                except ProcessLookupError:
                    pass
    print("Startup, reload, console guard, and clean shutdown passed. Player gameplay not tested.")


if __name__ == "__main__":
    DIR.mkdir(mode=0o700, exist_ok=True)
    {"fetch": fetch, "smoke": smoke}[sys.argv[1]]()
