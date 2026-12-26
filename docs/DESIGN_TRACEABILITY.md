# Design Traceability

This file keeps player-facing features tied to an explicit design decision.

## Status values

- `REQUESTED` means the user explicitly asked for the feature.
- `APPROVED` means the user confirmed a proposed design.
- `IMPLEMENTATION` means the feature is required to support an approved design.
- `EXPERIMENTAL` means the feature is only a test and must not become part of the release by accident.
- `REVIEW` means the feature exists in code but its design source is unclear.
- `REMOVED` means the feature was rejected or replaced. Compatibility code may remain when old saves require it.

## Rules

1. A new player-facing mechanic, item, reward, route, prompt, title or persistent world rule needs an entry here or in `docs/DECISIONS.md` before implementation.
2. An implementation detail must not create a new player-facing concept without an approved design entry.
3. Replacing a decision requires the date, the reason, the affected files and the older decision's new status.
4. Internal save keys may remain stable after a rename, but player-facing text must follow the current approved name.
5. Suggestions from research, subagents, references or test scripts are proposals until the user approves them.
6. A feature found during an audit with no clear source is `REVIEW` and must not be expanded until its status is decided.

## Current audit candidates

These entries are being checked against the user conversation, `docs/DECISIONS.md` and the implementation.

| Candidate | Current location | Status | Action |
| --- | --- | --- | --- |
| “个人破封” wording | `assets/pyrion/lang/zh_cn.json` | `REMOVED` | Replaced with “沉城挑战”. Save keys remain unchanged |
| “全服回流” wording | `assets/pyrion/lang/zh_cn.json` | `REVIEW` | Check whether the return route is an approved player-facing feature |
| Encrypted release resource package | `docs/DECISIONS.md` | `REVIEW` | Reconcile with the later release decision before the next release |
| “潮盾 · 换目标破盾” | `assets/pyrion/lang/zh_cn.json` | `REVIEW` | Confirm whether this is the intended name and mechanic for the current double-boss design |

## Release gate

Before a public build:

- scan player-facing translation keys and HUD prompts
- scan persistent progress and world-route code
- compare every candidate against this file and `docs/DECISIONS.md`
- remove or rename unresolved concepts
- record the evidence used for the decision

