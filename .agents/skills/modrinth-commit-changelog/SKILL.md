---
name: modrinth-commit-changelog
description: >-
  Guidelines for writing Markdown-formatted git commit messages and preparing
  release pushes from main to the release branch so Modrinth receives thorough,
  well-structured changelogs. Activate whenever committing changes or pushing
  to release.
---

# Markdown Commit & Modrinth Changelog Skill

This repository's [build.yml](file:///Users/tavenharris/IdeaProjects/CreateEasyBelts/.github/workflows/build.yml) automatically builds the mod, creates a GitHub Release, and publishes to **Modrinth** whenever commits are pushed to the `release` branch. The changelog sent to Modrinth is generated directly from git commit messages.

## 1. Commit Message Format (Markdown)

Every commit to `main` should have a concise subject line followed by a thorough **Markdown** body describing user-facing changes:

```text
<Short imperative summary of the change>

### Added
- **Feature Name**: Clear description of what was added and how to use it (including default keybinds if any).

### Changed
- Updated behavior, UI polish, or compatibility improvements.

### Fixed
- Bug fixes and edge cases resolved.
```

### Guidelines
- Omit empty sections (`Added`, `Changed`, `Fixed`).
- Write for **players reading Modrinth** (highlight controls, compatibility, and behavior rather than internal refactors).
- Keep the subject line under ~72 characters.
- Use `git commit -F - <<'EOF' ... EOF` (or multiple `-m` flags) so the Markdown body is preserved cleanly.

## 2. Releasing (`main` → `release`)

Before merging `main` into `release` and pushing:
1. Verify `mod_version` in `gradle.properties` has been bumped for the new release (Modrinth rejects duplicate version numbers).
2. Run `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew test build --no-daemon` to confirm all tests and the build pass.
3. Fast-forward `release` from `main` and push `origin/release`:
   ```bash
   git push origin main && git checkout release && git merge main --ff-only && git push origin release && git checkout main
   ```
