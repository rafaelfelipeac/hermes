# Isolated Hermes work

From the repository root, fetch and inspect main before choosing a base. For example, run the following in a dedicated terminal.

```sh
./hermes task /tmp/hermes-example --create --branch chore/example --base origin/main \
  --owner worker-a --objective 'Audit checks' --minutes 45 \
  --path scripts/harness/runner --action edit --action verify
```

Omit `--create` to claim an existing linked checkout. Supply an immutable base when resuming. Repeat paths and actions as needed. The declared scope and budget are supervision records. Stop at the budget and review scope changes. The task reserves its checkout for cooperative writers. Declare shared Gradle, schema, workflow and policy paths explicitly so overlapping edits serialize. Keep edits in that checkout. Use dedicated AVD data, emulator and ADB ports per worker and reserve the disposable serial with `--device emulator-NNNN`. Keep the same TMPDIR for compatibility with earlier runners.

The printed directory holds owner and checkpoint JSON. Type `save` and Enter for an atomic snapshot. Stop editors and press Enter to checkpoint and release before launching verification. The runner claims the checkout and any required device itself. It queues each Gradle command across worktrees on the same host with a shared /tmp. Lightweight work can proceed in other trees. Direct Gradle calls and other tools must coordinate separately.

After interruption inspect `./hermes status` in the task tree. Pass an explicit task directory to inspect older work. Heartbeats are observations. Never delete locks, worktrees or files to reclaim them. A successful exclusive kernel lock proves the prior holders released their descriptors. Check for surviving external editors or daemons before continuing.

Resume from the task worktree using the printed directory and a fresh owner and budget.

```sh
./hermes task . --resume /absolute/task/directory --owner worker-b --minutes 30
```

The checkpoint restores the original base, branch, objective, paths, actions, device and notes. Confirm the device is still disposable before resuming. Scope changes require a new task. Use `--completed`, `--decision`, `--blocker` and `--next` to update the handoff. A checkpoint grants no permissions. Preserve earlier directories and reconcile stale inputs before starting a fresh record. Older checkpoints without an index fingerprint show as stale because staged content cannot be reconstructed reliably.

Each save reviews the latest report. Only a successful full review updates `lastGreen`, which records the revision, input fingerprint and report path. The separate `verification` field captures the latest observation. Status checks the current evidence again. A historical pass can outlive an interrupted run or a deleted report. Rerun incomplete verification before relying on it.

Fetch main again before integration. Inspect shared edits together in a fresh integration worktree. Rerun incomplete checks from the start. Require `./hermes verify --full` and `./hermes review --profile full` there. Status revalidates the latest report against the current checkout. Independent passes cannot certify combined changes. Approval remains separate.

For the filtered migration runner, set `HERMES_DISPOSABLE_SERIAL` explicitly and use an isolated ADB server shared with Gradle. Leave `ANDROID_SERIAL` unset or set it to the same value. The runner holds the device lease across all three classes and checks the ADB device list after each wait for Gradle. If another device appears, verification stops before the next class.

## Integration review

After full verification, run `./hermes integration` in the clean linked worktree. The command holds the checkout lease and compares live remote main with the fetched base before and after reviewing the latest evidence. It requires the candidate to include that base and the full run to belong to this worktree. An unreachable remote blocks integration review. Local checks remain available offline.

If main moved, fetch and inspect the changes, refresh the candidate and repeat full verification. If the tree is dirty, preserve the edits and use a fresh linked worktree for the combined revision. The result covers the printed revisions at review time. Check hosted requirements separately before requesting approval.
