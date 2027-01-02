# Harness recovery

## Find the current state

Start in the primary checkout. Preserve local edits and untracked files.
Read the serial handoff at `hermes-harness/latest.md` under the absolute
Git common directory returned by `git rev-parse --path-format=absolute --git-common-dir`.
Use the task checkpoint for concurrent work. If no handoff exists, inspect
`git worktree list` and the merged deliverables before starting a new task.
Fetch `origin/main` and compare the handoff with the live GitHub revision,
CI, branch, HEAD, index and working tree. Resolve drift before writing.

In the recorded linked worktree, check the current inputs and evidence.

```sh
git status --short --branch --untracked-files=all
git rev-parse HEAD origin/main
./hermes status
python3 -B scripts/harness/runner/guidance.py
```

A historical pass may refer to older inputs. Check the latest run,
profile, fingerprint and remaining approvals. If interrupted, verify
the old owner and its subprocesses have stopped. Follow [task setup and
resume](../superpowers/h4a.md) with the original checkpoint, a new owner
and a fresh budget. Let the launcher acquire locks. Never delete locks
or clear another worker's files. Release the edit lease before verification.

## Recover a failed run

Keep the entire `.superpowers/runs/<run-id>/` directory, including
`result.json`, logs, XML and images. Record the first blocker, exit code,
unrun checks and any external reruns. Start with the named log. A zero
exit with missing or stale evidence still blocks sign-off.

| Observation | Next check |
| --- | --- |
| Main moved or inputs changed | Preserve the patch, including new files. Compare revisions and rebuild the combined candidate in a clean linked checkout. |
| Build queued or interrupted | Check ownership and wait for the build lease. Keep the same temporary directory across workers. For a slow build, record cache state and compare a [separate control](../superpowers/h9o.md). |
| Inventory or test counts disagree | Compare source roots, discovered IDs, fresh XML and executed IDs per lane. Investigate omissions, duplicates, skips and failures. Check the three migration suites against the workflow filter. |
| Device missing or offline | Check the private ADB endpoint used by both Gradle and the launcher. Confirm one leased serial. Preserve failed transfers and start a fresh guest. |
| Smoke failed | Inspect `smoke.log`, installed and built hashes, launch activity, Home observations and crash buffer. A failed pull gives no identity credit. See [runtime proof](../superpowers/h2b.md). |
| Screenshot or journey failed | Check the [pinned renderer and images](../../scripts/harness/screenshots/README.md). Compare expected, actual and diff. Read the journey's events and numbered XML before and after the action. Preserve restart and Activity assertions. |
| Property failed or mutant survived | Replay the [seed](../superpowers/h8a.md). Check the [mutation site and intended assertion](../superpowers/h8b.md) in a disposable copy. Require the original and restored controls to pass. |

Use the [negative controls](../superpowers/h9a.md) to reproduce a specific
failure. Keep injected faults out of the candidate. Resolve the issue
before rerunning the whole requested profile. Keep unresolved causes
visible even when a later attempt passes.

## Verify and hand off

Use the [profile guide](../superpowers/h1.md) for focused work. For full
verification prepare a fresh leased English API 32 ARM64 guest using the
pinned renderer above. Set `HERMES_DISPOSABLE_SERIAL` explicitly. Leave
`ANDROID_SERIAL` unset or identical. Isolate guest data, ports and ADB.
Allow the runner to create its separate single-use journey guests.

```sh
./hermes doctor && ./hermes verify --full && ./hermes review --profile full
```

Doctor checks prerequisites only. Review the actual run directory against
[required checks](../../scripts/harness/policy/profiles.json), source IDs,
reports and digests. Account for skips, retries and cached work. A hosted
job, changed run or compact summary cannot establish full coverage.

Save a checkpoint and a short handoff with the absolute worktree, branch,
base, HEAD, changed paths, report paths, blockers, approvals and next step.
Show `git diff HEAD` plus `git diff --no-index /dev/null PATH` for each
new untracked file before commit approval. The latter exits 1 for a diff.
For integration, fetch main again and run the full sequence above on the
clean combined candidate, then run `./hermes integration`. If main moves,
reconcile and verify again. After H9 merges, repeat doctor and fresh full
verification on clean main. Record the exact SHA and CI evidence before
refreshing the migration inventory. Migration requires separate approval.
