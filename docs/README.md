# QR Scanner docs

Small documents, one purpose each (keep each under ~150 lines). **Docs are organised by feature**: before a job, read the feature folders it touches; after it, update them to the current state (CLAUDE.md rule 8, skill `feature-docs`).

| Folder | Purpose | Start with |
|---|---|---|
| [features/](features/) | One folder per feature: `requirements.md` (what it must do now), `solution.md` (how it works now and why) | [features index](features/README.md) |
| [architecture/](architecture/) | Modules, packages, runtime flow, class catalog | [overview](architecture/overview.md), [modules](architecture/modules.md) |
| [requirements/](requirements/) | Store and platform rules: SDK targets, permissions, ads/data | [platforms](requirements/platforms.md) |
| [plans/](plans/) | Known debt and ideas (`TODO(Bn)` entries) | [backlog](plans/backlog.md) |

Related: `../CLAUDE.md` (rules and commands for Claude Code), `../.claude/skills/` (task playbooks), `../store/` (Play listing images and generator script).
