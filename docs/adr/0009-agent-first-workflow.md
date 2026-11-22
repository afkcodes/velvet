# 0009 Agent-first workflow

Status: Accepted (2026-11-22)

## Context
Most code will be written by LLM agents (Claude Code, Codex, Gemini, Cursor, Copilot, Android
Studio). They need one set of rules, the same skills, fast feedback and guardrails.

## Decision
- `AGENTS.md` is the single source of agent instructions; `CLAUDE.md` and `GEMINI.md` import it.
- Velvet's own skills live in the repo in `.agents/skills/` (read by Codex, Gemini, Cursor and
  Copilot) and are mirrored to `.claude/skills/` and `.android-studio/skills/` by
  `tools/sync-agent-skills.sh`; `--check` fails on drift. Project skills: `velvet-design-system`,
  `stremio-addon-protocol`, `tv-focus-and-dpad`, `velvet-verify`.
- Google's official Android skills are generic, so they are installed globally per machine with the
  `android` CLI (`tools/sync-agent-skills.sh --google`, for Claude Code, Copilot and the shared
  `~/.config/agents/skills`), not committed. `tools/google-skills.txt` lists the ones we rely on.
  They are never edited.
- Claude Code: `.claude/settings.json` allows routine commands, denies secret files, and a
  PreToolUse hook blocks edits to vendored code, mirrors and Google skills.
- `./gradlew check` is the single gate every agent runs before finishing.

## Consequences
- Adding or changing a Velvet skill means editing `.agents/skills/` and running the sync script.
- The repo stays small (28 KB of skills instead of 1.3 MB), and Google's skills update once per
  machine for every project.
- Agents that run from a fresh clone (cloud sessions, CI) don't have Google's skills unless that
  environment runs `--google`; the rules in `AGENTS.md` and `docs/` still apply there. Google
  updates can change guidance without a commit here; `docs/ENGINEERING_STANDARDS.md` wins where they
  conflict.
