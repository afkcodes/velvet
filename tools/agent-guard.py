#!/usr/bin/env python3
"""PreToolUse guard for coding agents (wired up in .claude/settings.json).

Blocks, with the reason shown to the agent:
  - edits to vendored code (third_party/), skill mirrors and Google's skills;
  - reading, searching or shell commands that touch the owner's secret files.
Reads the hook payload as JSON on stdin; prints a deny decision or nothing.
"""

import json
import os
import re
import sys

ROOT = os.path.realpath(os.environ.get("CLAUDE_PROJECT_DIR") or os.path.join(os.path.dirname(__file__), ".."))

SECRET_NAMES = re.compile(r"(^|/)(\.env|proton\.env|local\.properties|[^/]+\.jks|[^/]+\.keystore)$")
SECRET_IN_COMMAND = re.compile(
    r"(?<![\w.-])(?:\.env|proton\.env)(?![\w.])"  # .env, proton.env (not .env.example)
    r"|local\.properties|\.jks\b|\.keystore\b"
)
HEREDOC_BODY = re.compile(r"<<-?\s*(['\"]?)(\w+)\1[^\n]*\n.*?\n\s*\2\s*(?=\n|$)", re.S)
SEGMENT_SPLIT = re.compile(r"&&|\|\||[;|\n]")
# Commands that only name a file without reading it; allowed unless they redirect output.
NAME_ONLY = re.compile(r"^\s*(git\s+(check-ignore|status|ls-files|add\s+-n)|test|\[|ls)\b")
SECRET_REASON = (
    "Secret file: agents never read, print or write infra/.env, infra/proton.env, local.properties "
    "or keystores (AGENTS.md rule 6). Use the *.example files; for the SDK path set ANDROID_HOME."
)


def google_skills():
    path = os.path.join(ROOT, "tools", "google-skills.txt")
    try:
        with open(path, encoding="utf-8") as f:
            return {line.strip() for line in f if line.strip() and not line.lstrip().startswith("#")}
    except OSError:
        return set()


def rel(path):
    if not path:
        return ""
    full = os.path.realpath(path if os.path.isabs(path) else os.path.join(ROOT, path))
    return os.path.relpath(full, ROOT).replace(os.sep, "/")


def google_skill_reason(path):
    # Google's skills are installed globally (~/.claude/skills, ~/.copilot/skills, ...): never edit.
    parts = os.path.realpath(os.path.expanduser(path)).split(os.sep)
    for i, part in enumerate(parts[:-1]):
        if part == "skills" and parts[i + 1] in google_skills():
            return (
                f"{parts[i + 1]} is Google's official skill and is never edited (refresh with "
                "tools/sync-agent-skills.sh --google). Put Velvet-specific guidance in a Velvet skill "
                "or in 'Deliberate departures' in docs/ENGINEERING_STANDARDS.md."
            )
    return None


def edit_reason(path):
    if not path:
        return None
    google = google_skill_reason(path)
    if google:
        return google
    r = rel(path)
    if r.startswith("../"):
        return None
    if SECRET_NAMES.search(r):
        return SECRET_REASON
    if r == "third_party" or r.startswith("third_party/"):
        return (
            "third_party/ holds vendored native library sources: change them only through their build "
            "scripts, and ask the owner first (ADR 0011). Adapt behaviour in :core:playback instead."
        )
    for mirror in (".claude/skills/", ".android-studio/skills/"):
        if r.startswith(mirror):
            name = r[len(mirror):].split("/", 1)[0]
            return (
                f"{mirror} is a generated mirror. Edit .agents/skills/{name}/ and run "
                "tools/sync-agent-skills.sh."
            )
    return None


def command_touches_secret(command):
    # Heredoc bodies are data being written (a .gitignore, a doc); the redirect target stays in
    # the command line and is still checked.
    text = HEREDOC_BODY.sub("<<heredoc", command)
    for segment in SEGMENT_SPLIT.split(text):
        if not SECRET_IN_COMMAND.search(segment):
            continue
        if NAME_ONLY.match(segment) and ">" not in segment:
            continue
        return True
    return False


def main():
    try:
        payload = json.load(sys.stdin)
    except ValueError:
        return 0
    tool = payload.get("tool_name", "")
    args = payload.get("tool_input") or {}
    reason = None
    if tool in ("Edit", "Write", "MultiEdit", "NotebookEdit"):
        reason = edit_reason(args.get("file_path") or args.get("notebook_path"))
    elif tool in ("Read", "Grep"):
        r = rel(args.get("file_path") or args.get("path"))
        if r and SECRET_NAMES.search(r):
            reason = SECRET_REASON
    elif tool == "Bash":
        if command_touches_secret(args.get("command", "")):
            reason = SECRET_REASON
    if reason:
        json.dump(
            {
                "hookSpecificOutput": {
                    "hookEventName": "PreToolUse",
                    "permissionDecision": "deny",
                    "permissionDecisionReason": reason,
                }
            },
            sys.stdout,
        )
    return 0


if __name__ == "__main__":
    sys.exit(main())
