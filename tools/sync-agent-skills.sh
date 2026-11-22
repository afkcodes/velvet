#!/usr/bin/env bash
# Velvet's own skills live in .agents/skills/ (the single source) and are mirrored to the other
# agents' project skill folders. Google's Android skills are installed globally per machine.
#   tools/sync-agent-skills.sh            copy .agents/skills to .claude/skills and .android-studio/skills
#   tools/sync-agent-skills.sh --check    fail if a mirror differs or a skill is malformed;
#                                         warn if Google's skills are missing on this machine
#   tools/sync-agent-skills.sh --google   install or refresh Google's skills globally
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
src="$root/.agents/skills"
mirrors=("$root/.claude/skills" "$root/.android-studio/skills")
google_list="$root/tools/google-skills.txt"
# Agents Google's skills are installed for: Claude Code (~/.claude/skills), Copilot
# (~/.copilot/skills) and the shared folder other agents read (~/.config/agents/skills).
google_agents="claude-code,github-copilot,universal"
global_dirs=("$HOME/.claude/skills" "$HOME/.copilot/skills" "$HOME/.config/agents/skills")
mode="${1:-sync}"

google_skills() { grep -v '^\s*#' "$google_list" | grep -v '^\s*$'; }

android_cli() {
  if command -v android >/dev/null 2>&1; then echo android; return; fi
  for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
    [[ -n "$sdk" && -x "$sdk/cmdline-tools/latest/bin/android" ]] && { echo "$sdk/cmdline-tools/latest/bin/android"; return; }
  done
  echo "android CLI not found; install cmdline-tools (see https://developer.android.com/tools/agents)" >&2; exit 1
}

validate() {
  local bad=0 dir name
  for dir in "$src"/*/; do
    dir="${dir%/}"; name="$(basename "$dir")"
    if [[ ! -f "$dir/SKILL.md" ]]; then echo "missing SKILL.md: .agents/skills/$name" >&2; bad=1; continue; fi
    if ! sed -n '1,10p' "$dir/SKILL.md" | grep -q "^name: *$name *$"; then
      echo "frontmatter name must equal folder name: .agents/skills/$name" >&2; bad=1
    fi
    if ! sed -n '1,10p' "$dir/SKILL.md" | grep -q '^description: *.\{20,\}'; then
      echo "missing or too short description: .agents/skills/$name" >&2; bad=1
    fi
    if google_skills | grep -qx "$name"; then
      echo "Google's skill $name belongs in the global install, not in .agents/skills" >&2; bad=1
    fi
  done
  return $bad
}

warn_missing_google() {
  local missing=() g d found
  while read -r g; do
    found=0
    for d in "${global_dirs[@]}"; do [[ -f "$d/$g/SKILL.md" ]] && found=1; done
    [[ $found -eq 1 ]] || missing+=("$g")
  done < <(google_skills)
  if [[ ${#missing[@]} -gt 0 ]]; then
    echo "warning: Google skills not installed on this machine: ${missing[*]} (run tools/sync-agent-skills.sh --google)" >&2
  fi
}

copy() {
  local m
  for m in "${mirrors[@]}"; do
    mkdir -p "$m"
    rsync -a --delete --exclude '.DS_Store' "$src/" "$m/"
  done
}

case "$mode" in
  sync)
    validate; copy; echo "Velvet skills mirrored to .claude/skills and .android-studio/skills" ;;
  --check)
    validate
    drift=0
    for m in "${mirrors[@]}"; do
      if [[ ! -d "$m" ]] || ! diff -rq -x .DS_Store "$src" "$m" >/dev/null; then
        echo "drift: ${m#"$root"/} differs from .agents/skills (run tools/sync-agent-skills.sh)" >&2; drift=1
      fi
    done
    warn_missing_google
    [[ $drift -eq 0 ]] && echo "skills in sync"; exit $drift ;;
  --google)
    cli="$(android_cli)"
    while read -r g; do
      echo "installing $g"
      "$cli" skills add "$g" --agent="$google_agents" >/dev/null
    done < <(google_skills)
    warn_missing_google; echo "Google skills installed globally for $google_agents" ;;
  *)
    echo "usage: $0 [--check|--google]" >&2; exit 2 ;;
esac
