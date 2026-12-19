#!/usr/bin/env python3
"""Identity guard: fails if NEW commits or NEWLY ADDED lines reference a blocked
domain. Blocked domains are stored only as SHA-256 hashes of domain suffixes, so
this file never contains the unwanted address or domain. History is not scanned."""
import hashlib
import os
import re
import subprocess
import sys

BLOCKED_SUFFIX_HASHES = {
    "d48d61bc57409e06f178130acbfb9fb893565e26a8e0d6ed5492f24da2c8d727",
}
DOMAIN_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9.-]*\.[A-Za-z]{2,}")
ZERO_SHA = "0" * 40


def git(*args):
    result = subprocess.run(["git", *args], capture_output=True, text=True)
    return result.stdout if result.returncode == 0 else ""


def is_blocked(domain):
    parts = domain.lower().strip(".").split(".")
    for i in range(len(parts) - 1):
        digest = hashlib.sha256(".".join(parts[i:]).encode()).hexdigest()
        if digest in BLOCKED_SUFFIX_HASHES:
            return True
    return False


def commit_range():
    if os.environ.get("EVENT") == "pull_request":
        return os.environ.get("BASE_SHA", ""), os.environ.get("HEAD_SHA", "")
    before = os.environ.get("PUSH_BEFORE", "")
    after = os.environ.get("PUSH_AFTER", "")
    if not before or before == ZERO_SHA:
        before = after + "~1"
    return before, after


def main():
    base, head = commit_range()
    if not base or not head:
        print("Identity guard: no commit range to check.")
        return 0
    bad_commits = []
    log = git("log", "--format=%H%x09%ae%x09%ce", f"{base}..{head}")
    for line in log.splitlines():
        sha, *emails = line.split("\t")
        for email in emails:
            if "@" in email and is_blocked(email.rsplit("@", 1)[1]):
                bad_commits.append(sha[:10])
                break
    bad_lines = []
    current_file = ""
    diff = git("diff", "--unified=0", base, head)
    for line in diff.splitlines():
        if line.startswith("+++ "):
            current_file = line[6:] if line.startswith("+++ b/") else line[4:]
        elif line.startswith("+") and not line.startswith("+++"):
            if any(is_blocked(m) for m in DOMAIN_RE.findall(line)):
                bad_lines.append(current_file)
    if bad_commits or bad_lines:
        print(f"Identity guard FAILED: {len(bad_commits)} commit(s) and {len(bad_lines)} added line(s) match a blocked identity.")
        for sha in sorted(set(bad_commits)):
            print(f"  commit {sha}")
        for path in sorted(set(bad_lines)):
            print(f"  file {path}")
        print("Fix git user.name/user.email on the committing device or tool. No address is printed here by design.")
        return 1
    print("Identity guard passed: no blocked identity in new commits or added lines.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
