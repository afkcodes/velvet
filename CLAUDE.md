@AGENTS.md

## Claude Code notes

- Velvet's skills are mirrored into `.claude/skills/`; edit them only in `.agents/skills/` and run
  `tools/sync-agent-skills.sh`. Google's Android skills are global, in `~/.claude/skills/`. A hook
  blocks edits to the mirrors, to Google's skills and to `third_party/`.
- `.claude/settings.json` allows routine build, adb and git read commands and denies reading the
  owner's secret files.
- Use subagents for broad searches across modules; keep the main thread on the change itself.
