#!/usr/bin/env python3
"""Tests for tools/agent-guard.py. Run: python3 tools/agent-guard-test.py"""
import json, os, subprocess, sys

ROOT = os.path.realpath(os.path.join(os.path.dirname(__file__), ".."))
GUARD = os.path.join(ROOT, "tools", "agent-guard.py")

def bash(c): return {"tool_name": "Bash", "tool_input": {"command": c}}
def tool(t, **kw): return {"tool_name": t, "tool_input": kw}

HEREDOC_GITIGNORE = "cat > .gitignore <<'EOF'\n.env\nproton.env\n*.jks\nlocal.properties\nEOF\necho done"
HEREDOC_TO_SECRET = "cat > infra/.env <<'EOF'\nSECRET_KEY=abc\nEOF"

cases = [
    # (expected, label, payload)
    ("deny", "cat infra/.env", bash("cat infra/.env")),
    ("deny", "head proton.env", bash("head -5 infra/proton.env")),
    ("deny", "grep in local.properties", bash("grep sdk.dir local.properties")),
    ("deny", "keytool on .jks", bash("keytool -list -keystore app/release.jks")),
    ("deny", "echo into .env", bash("echo X=1 >> infra/.env")),
    ("deny", "heredoc written to .env", bash(HEREDOC_TO_SECRET)),
    ("deny", "ls then cat in chain", bash("ls infra && cat infra/.env")),
    ("deny", "pipe from .env", bash("cat infra/.env | grep KEY")),
    ("deny", "ls redirected over .env", bash("ls > infra/.env")),
    ("deny", "python reads .env", bash("python3 -c \"print(open('infra/.env').read())\"")),
    ("deny", "cp .env elsewhere", bash("cp infra/.env /tmp/x")),
    ("allow", "heredoc .gitignore mentioning secrets", bash(HEREDOC_GITIGNORE)),
    ("allow", "git check-ignore", bash("git check-ignore -q infra/.env && echo ignored")),
    ("allow", "test -e .env", bash("test -e infra/.env && echo present")),
    ("allow", "ls -la .env", bash("ls -la infra/.env")),
    ("allow", "cat .env.example", bash("cat infra/.env.example")),
    ("allow", "cat proton.env.example", bash("cat infra/proton.env.example")),
    ("allow", "gradlew check", bash("./gradlew spotlessApply check")),
    ("allow", "git status", bash("git status --porcelain")),
    ("deny", "Edit third_party", tool("Edit", file_path=ROOT + "/third_party/aiostreams-playback/a.kt")),
    ("deny", "Write .claude/skills", tool("Write", file_path=ROOT + "/.claude/skills/x/SKILL.md")),
    ("deny", "Edit global google skill (claude)", tool("Edit", file_path=os.path.expanduser("~/.claude/skills/adaptive/SKILL.md"))),
    ("deny", "Write global google skill (copilot)", tool("Write", file_path=os.path.expanduser("~/.copilot/skills/navigation-3/references/x.md"))),
    ("deny", "Edit google skill copied into repo", tool("Edit", file_path=ROOT + "/.agents/skills/adaptive/SKILL.md")),
    ("allow", "Edit other global skill", tool("Edit", file_path=os.path.expanduser("~/.claude/skills/dev-cleanup/SKILL.md"))),
    ("allow", "Edit velvet skill", tool("Edit", file_path=ROOT + "/.agents/skills/velvet-verify/SKILL.md")),
    ("deny", "Write infra/.env", tool("Write", file_path=ROOT + "/infra/.env")),
    ("allow", "Write .gitignore", tool("Write", file_path=ROOT + "/.gitignore")),
    ("deny", "Read proton.env", tool("Read", file_path=ROOT + "/infra/proton.env")),
    ("allow", "Read .env.example", tool("Read", file_path=ROOT + "/infra/.env.example")),
    ("deny", "Grep local.properties", tool("Grep", pattern="sdk", path="local.properties")),
]

fails = 0
for expected, label, payload in cases:
    out = subprocess.run([sys.executable, GUARD], input=json.dumps(payload), capture_output=True, text=True,
                         env={**os.environ, "CLAUDE_PROJECT_DIR": ROOT}).stdout
    got = "deny" if out.strip() else "allow"
    ok = got == expected
    fails += not ok
    print(f"{'ok  ' if ok else 'FAIL'} {expected:5} {label}")
print(f"\n{len(cases) - fails}/{len(cases)} passed")
sys.exit(1 if fails else 0)
