---
name: feature-docs
description: Read and keep QR Scanner's feature docs (docs/features/<feature>/requirements.md and solution.md), which describe only the current state. Use at the START of every job (read the docs of the features it touches) and at the END of every job that changes files (rewrite requirements and solution to match). Also use when asked to document a feature.
---

# Feature docs

Docs are organised by feature: `docs/features/README.md` lists the features and their code. Each folder holds:
`requirements.md` (what the feature must do now) and `solution.md` (how it works now: classes, files, data flow, where the
numbers live, tests, and a short "Why it is built this way" list). **Docs describe the current state only.** No dated rows, no
"was / no longer / changed to" wording, no change log: git history is the history.

## 1. Before the job (always, even for "small" changes)
1. Find the features the request touches in `docs/features/README.md` (the "Main code" column helps).
2. Read their `requirements.md` and `solution.md`.
3. If the request contradicts a requirement, say so to the user before coding (the user may be changing it on purpose).
4. If the docs are wrong or stale compared to the code, fix them as part of the job and say so.

## 2. After the job (before the final message)
1. **requirements.md**: rewrite it so it is true now. Delete what no longer applies.
2. **solution.md**: describe how it works now (classes, files, data flow, numbers, tests). Keep "Why it is built this way" to
   choices a reader would otherwise question.
3. **New feature?** Create `docs/features/<name>/` with both files and add it to `docs/features/README.md`.
4. Also keep the cross-feature docs current: `docs/architecture/modules.md` for new, moved or removed classes,
   `docs/requirements/platforms.md` for permissions/SDK/ad changes, `docs/plans/backlog.md` (delete finished entries, add debt you found and left).
5. Keep each doc under ~150 lines: split a long doc by purpose. Check that every relative link and every class/file name you mention exists (`Grep`).

## Style
Short sentences, present tense. Name classes and files in backticks. Never paste secrets (keystore, passwords, production ad unit IDs)
or personal data.
