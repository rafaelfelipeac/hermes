# Isolated Hermes work

From the repository root, fetch and inspect main before choosing a base. For example, run the following in a dedicated terminal.

```sh
./hermes task /tmp/hermes-example --create --branch chore/example --base origin/main \
  --owner worker-a --objective 'Audit checks' --minutes 45 \
  --path scripts/harness/runner --action edit --action verify
```

Omit `--create` to claim an existing linked checkout. Supply an immutable base when resuming. Repeat paths and actions as needed. The declared scope and budget are supervision records. Stop at the budget and review scope changes. The task reserves its checkout for cooperative writers. Declare shared Gradle, schema, workflow and policy paths explicitly so overlapping edits serialize. Keep edits in that checkout. Use dedicated AVD data, emulator and ADB ports per worker and reserve the disposable serial with `--device emulator-NNNN`. Keep the same TMPDIR for compatibility with earlier runners.

The printed directory holds owner and checkpoint JSON. Type `save` and Enter for an atomic snapshot. Stop editors and press Enter to checkpoint and release before launching verification. The runner claims the checkout and any required device itself. It queues each Gradle command across worktrees on the same host with a shared /tmp. Lightweight work can proceed in other trees. Direct Gradle calls and other tools must coordinate separately.

After interruption inspect `./hermes status` in the task tree. Pass an explicit task directory to inspect older work. Heartbeats are observations. Never delete locks, worktrees or files to reclaim them. A successful exclusive kernel lock proves the prior holders released their descriptors. Check for surviving external editors or daemons before continuing. Repeat the task command with `--resume /absolute/task/directory` and the reviewed scope. Use `--completed`, `--decision`, `--blocker` and `--next` to record progress, rationale, evidence paths and remaining commands. Reconcile stale inputs manually and start a fresh record. Preserve every earlier directory.

Fetch main again before integration. Inspect shared edits together in a fresh integration worktree. Rerun incomplete checks from the start. Require `./hermes verify --full` and `./hermes review --profile full` there. Status revalidates the latest report against the current checkout. Independent passes cannot certify combined changes. Approval remains separate.
