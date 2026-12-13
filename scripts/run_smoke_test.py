#!/usr/bin/env python3
import argparse
import os
import shutil
import subprocess
import sys
import tarfile
import time

ALL_BRANCHES = [
    "mc-26.2",
]


def get_mc_version(project_root):
    props = os.path.join(project_root, "gradle.properties")
    if os.path.exists(props):
        with open(props, "r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if line.startswith("minecraft_version="):
                    return line.split("=", 1)[1].strip()
    return "unknown"


def prepare_test_world(project_root, loader, mc_slug, world):
    if world != "auto":
        return world

    world_name = f"smoke_{mc_slug}"
    run_dir = os.path.join(project_root, loader, "run")
    saves_dir = os.path.join(run_dir, "saves")
    os.makedirs(saves_dir, exist_ok=True)
    options_path = os.path.join(run_dir, "options.txt")
    if not os.path.exists(options_path):
        with open(options_path, "w", encoding="utf-8") as f:
            f.write("onboardAccessibility:false\n")
            f.write("skipMultiplayerWarning:true\n")
            f.write("tutorialStep:none\n")
    world_path = os.path.join(saves_dir, world_name)
    if os.path.exists(world_path):
        shutil.rmtree(world_path)

    template_tar = os.path.join(project_root, "scripts", "smoke_test_world.tar.gz")
    if not os.path.exists(template_tar):
        raise FileNotFoundError(f"Smoke test world template not found: {template_tar}")

    with tarfile.open(template_tar, "r:gz") as tar:
        tar.extractall(saves_dir)

    extracted_path = os.path.join(saves_dir, "smoke_test_world")
    if extracted_path != world_path:
        os.rename(extracted_path, world_path)

    return world_name


def run_single_test(project_root, loader, world):
    mc_version = get_mc_version(project_root)
    mc_slug = mc_version.replace(".", "_")
    world = prepare_test_world(project_root, loader, mc_slug, world)

    screenshot_dir = os.path.join(project_root, loader, "run", "screenshots")
    os.makedirs(screenshot_dir, exist_ok=True)
    before_files = set(os.listdir(screenshot_dir))

    task = f":{loader}:runClient"
    cmd = [
        "xvfb-run", "-a", "-s", "-screen 0 1024x768x24",
        "./gradlew", task,
    ]
    if loader == "neoforge":
        cmd.append(f"-PquickPlaySingleplayer={world}")
    else:
        cmd.extend(["-x", "downloadAssets"])
        cmd.append(f'--args=--quickPlaySingleplayer "{world}"')
    cmd.append("-Dproceduralmotion.smokeTest=true")

    env = os.environ.copy()
    env["PROCEDURALMOTION_SMOKE_TEST"] = "true"

    print("\n========================================================")
    print(f" Running in-game smoke test: MC {mc_version} ({loader})")
    print("========================================================")
    print("Command:", subprocess.list2cmdline(cmd))

    start_time = time.time()
    res = subprocess.run(cmd, env=env)
    elapsed = time.time() - start_time

    if res.returncode != 0:
        print(f"--> FAILED: {loader} on MC {mc_version} exited with code {res.returncode}")
        return False, None

    print(f"--> SUCCESS: {loader} on MC {mc_version} passed in {elapsed:.1f}s")

    after_files = set(os.listdir(screenshot_dir))
    new_files = [f for f in (after_files - before_files) if f.endswith(".png")]
    if not new_files and after_files:
        new_files = sorted(
            [f for f in after_files if f.endswith(".png")],
            key=lambda f: os.path.getmtime(os.path.join(screenshot_dir, f)),
            reverse=True,
        )

    dest_path = None
    if new_files:
        src_path = os.path.join(screenshot_dir, new_files[0])
        release_screenshots_dir = os.path.join(project_root, "release", "screenshots")
        os.makedirs(release_screenshots_dir, exist_ok=True)
        dest_path = os.path.join(release_screenshots_dir, f"mc_{mc_slug}_{loader}.png")
        shutil.copy2(src_path, dest_path)
        print(f"--> Screenshot saved: {dest_path}")
    else:
        print("--> WARNING: No screenshot file found in", screenshot_dir)

    return True, dest_path


def main():
    parser = argparse.ArgumentParser(description="Run automated in-game smoke test in headless Xvfb")
    parser.add_argument("--branch", default="current", help="Git branch to test: 'current', 'all', or branch name")
    parser.add_argument("--loader", choices=["fabric", "neoforge", "both"], default="fabric", help="Mod loader to test")
    parser.add_argument("--world", default="auto", help="Singleplayer world name or 'auto'")
    args = parser.parse_args()

    project_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    os.chdir(project_root)

    loaders = ["fabric", "neoforge"] if args.loader == "both" else [args.loader]
    branches = ALL_BRANCHES if args.branch == "all" else ([None] if args.branch == "current" else [args.branch])

    results = []
    for branch in branches:
        if branch is not None:
            subprocess.run(["git", "checkout", branch], check=True)
        for loader in loaders:
            ok, shot = run_single_test(project_root, loader, args.world)
            results.append((branch or "current", get_mc_version(project_root), loader, ok, shot))
            if not ok:
                sys.exit(1)

    print("\n" + "=" * 70)
    print(" SMOKE TEST SUMMARY")
    print("=" * 70)
    for branch, mc_ver, loader, ok, shot in results:
        print(f"[{'PASSED' if ok else 'FAILED'}] MC {mc_ver:<8} {loader:<10} -> {shot or 'No screenshot'}")
    print("=" * 70)


if __name__ == "__main__":
    main()
