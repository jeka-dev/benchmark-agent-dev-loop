"""Dependencies kept between two builds of the images, in `android/downloads`, which the workflows keep in the GitHub cache.

Maven Central limits the downloads of an address, and the GitHub runners share theirs: it refused some builds of the images.
Only the preparation of the machines uses these files, before any measure. Without them, the images are the same, longer to build."""
import pathlib
import shutil
import subprocess

FOLDER = pathlib.Path(__file__).resolve().parent / "downloads"
# Where the files are in the images. The Gradle one can be copied without its locks: 'Copying and reusing the cache', in its user guide
JEKA_BUILD = "/tmp/jeka-home/cache/maven-repo"
ANTENNAPOD = {"jeka": "/home/node/.jeka/cache/maven-repo", "gradle": "/home/node/.gradle/caches/modules-2"}
# JeKa and its plugins are built from a commit under a fixed version: they must never come from a previous build
NOT_KEPT = ["./dev/jeka", "*.lock", "gc.properties"]


def folder(name):
    path = FOLDER / name
    path.mkdir(parents=True, exist_ok=True)
    return path


def save(image, source, name):
    """Replaces the folder by the files of the image."""
    target = FOLDER / name
    shutil.rmtree(target, ignore_errors=True)
    folder(name)
    excluded = [f"--exclude={x}" for x in NOT_KEPT]
    with subprocess.Popen(["docker", "run", "--rm", "--entrypoint", "tar", image, "-C", source, *excluded, "-cf", "-", "."], stdout=subprocess.PIPE) as p:
        subprocess.run(["tar", "-C", str(target), "-xf", "-"], stdin=p.stdout, check=True)
    if p.returncode:
        raise SystemExit(f"Cannot read {source} in {image}")
