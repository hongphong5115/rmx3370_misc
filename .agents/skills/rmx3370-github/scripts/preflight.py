"""Check upstream RMX3370 main branches with read-only requests via GitHub CLI."""

import argparse
import json
import os
import re
import subprocess
import sys
from datetime import datetime, timezone

PROJECTS = {
    "kernel": ("hongphong5115/kernel_rmx3370", ("Sphinx compatibility", "Kernel Image"), "c-cpp"),
    "toolkit": ("hongphong5115/rmx3370_misc", ("NoMount modules", "Vector APK"), "java-kotlin"),
}
ACTIONS_APP = 15368
SHA = re.compile(r"[a-f0-9]{40}")


def get(repo, endpoint):
    """Only fixed github.com repository paths and HTTP GET. Never echo gh diagnostics."""
    result = subprocess.run(
        ["gh", "api", "--hostname", "github.com", "--method", "GET", f"repos/{repo}/{endpoint}"],
        env={**os.environ, "GH_PROMPT_DISABLED": "1", "GH_PAGER": "cat"},
        stdin=subprocess.DEVNULL, capture_output=True, timeout=35,
    )
    if result.returncode:
        status = re.search(rb"HTTP ([0-9]{3})", result.stderr)
        reason = "HTTP " + status[1].decode() if status else "check gh authentication and network access"
        raise RuntimeError(f"GET {endpoint.split('?')[0]} failed ({reason})")
    return json.loads(result.stdout)


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def main_sha(repo):
    value = get(repo, "git/ref/heads/main")
    sha = value["object"]["sha"]
    require(value["ref"] == "refs/heads/main" and value["object"]["type"] == "commit"
            and SHA.fullmatch(sha), "Unexpected main reference")
    return sha


def tag_rule(repo, checks, kernel):
    items = get(repo, "rulesets?targets=tag&per_page=100")
    rulesets = [s for s in items if s["target"] == "tag" and s["enforcement"] == "active"]
    require(len(items) < 100 and len(rulesets) == 1, "Review active tag rules manually")
    number = int(rulesets[0]["id"])
    data = get(repo, f"rulesets/{number}")
    refs = {"include": ["refs/tags/v*"], "exclude": ["refs/tags/v*-rc*"] if kernel else []}
    require(data["target"] == "tag" and data["source"] == repo and data["enforcement"] == "active"
            and data["conditions"] == {"ref_name": refs}, "Tag coverage or enforcement changed")
    require(data.get("bypass_actors") == [], "Rule bypasses exist or cannot be verified")
    rules = data["rules"]
    require(len(rules) == 1 and rules[0]["type"] == "required_status_checks", "Review changed tag rules")
    params = rules[0]["parameters"]
    actual = sorted((c["context"], c["integration_id"]) for c in params["required_status_checks"])
    require(params["do_not_enforce_on_create"] is False
            and actual == sorted((name, ACTIONS_APP) for name in checks),
            "Required checks, source or tag creation policy changed")
    print(f"  Tag rule matched    https://github.com/{repo}/rules/{number}")


def workflow(repo, sha, name, checks):
    data = get(repo, f"actions/workflows/{name}.yml/runs?head_sha={sha}&per_page=100")
    require(data["total_count"] == len(data["workflow_runs"]), "Incomplete workflow history")
    events = {"push", "workflow_dispatch"}
    if name == "codeql":
        events.add("schedule")
    candidates = [r for r in data["workflow_runs"]
                  if r["head_sha"] == sha and r["head_branch"] == "main" and r["event"] in events
                  and r["path"] == f".github/workflows/{name}.yml"
                  and r["repository"]["full_name"] == repo and r["head_repository"]["full_name"] == repo]
    require(candidates, "No matching main run on this SHA")
    run = max(candidates, key=lambda r: int(r["run_number"]))
    number = int(run["id"])
    state = run["conclusion"] or run["status"]
    print(f"  {name} {state}    https://github.com/{repo}/actions/runs/{number}")
    require(run["status"] == "completed" and state == "success", "Latest matching run has not passed")
    result = get(repo, f"actions/runs/{number}/jobs?filter=latest&per_page=100")
    jobs = result["jobs"]
    require(result["total_count"] == len(jobs) and sorted(j["name"] for j in jobs) == sorted(checks),
            "Expected jobs are missing, duplicated or changed")
    for job in jobs:
        require(job["run_id"] == number and job["head_sha"] == sha
                and job["status"] == "completed" and job["conclusion"] == "success",
                f"Check {job['name']} is incomplete, skipped, unsuccessful or on a different revision")
    print("    Passed    " + " | ".join(checks))


def snapshot(key, expected):
    repo, builds, language = PROJECTS[key]
    print(f"\n{repo}   main")
    sha = main_sha(repo)
    print(f"  Commit    {sha}")
    require(not expected or expected == sha, "Requested SHA differs from main. Check the intended candidate")
    checks = ("Documentation", *builds)
    scans = ("Analyze actions", "Analyze python", "Analyze " + language)
    problems = []
    for label, check, args in (
        ("Tag rule", tag_rule, (repo, checks, key == "kernel")),
        ("CI", workflow, (repo, sha, "ci", checks)),
        ("CodeQL", workflow, (repo, sha, "codeql", scans)),
    ):
        try:
            check(*args)
        except RuntimeError as error:
            problems.append(f"{label} - {error}")
    print(f"  Review alerts    https://github.com/{repo}/security")
    require(main_sha(repo) == sha, "main changed during the check. Discard this snapshot")
    if problems:
        raise RuntimeError(" | ".join(problems))


def main():
    parser = argparse.ArgumentParser(
        description=__doc__,
        epilog="Uses gh authenticated to github.com. Local changes and feature branches are outside this snapshot.",
    )
    parser.add_argument("--repo", choices=[*PROJECTS, "both"], default="both", help="Default is both")
    parser.add_argument("--expect", type=str.lower, help="Require one project's main to equal this full commit SHA")
    args = parser.parse_args()
    if args.expect is not None and (args.repo == "both" or not SHA.fullmatch(args.expect)):
        parser.error("--expect needs --repo kernel or --repo toolkit and a full 40-character commit SHA")
    print("Read-only GitHub snapshot   " + datetime.now(timezone.utc).isoformat(timespec="seconds"))
    failed = False
    for key in PROJECTS if args.repo == "both" else [args.repo]:
        try:
            snapshot(key, args.expect)
            continue
        except FileNotFoundError:
            print("  REVIEW    GitHub CLI (gh) is unavailable. Review the checks in a browser.")
        except (RuntimeError, OSError, subprocess.TimeoutExpired, KeyError, TypeError, ValueError) as exc:
            reason = str(exc) if isinstance(exc, RuntimeError) else (
                type(exc).__name__ + " - check gh access and API responses"
            )
            print(f"  REVIEW    {reason}")
        failed = True
        repo = PROJECTS[key][0]
        print(f"  Actions    https://github.com/{repo}/actions")
        print(f"  Rules      https://github.com/{repo}/rules")
    print("\nSnapshot incomplete." if failed else "\nExpected CI, CodeQL jobs and tag rules matched.")
    print("Review alerts, release artifacts, signing and owner approval separately. Nothing was published.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
