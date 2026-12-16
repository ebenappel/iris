# Wattle Google Bridge

This folder holds the Google Apps Script source files (`Code.gs` and `appsscript.json`) for the **Wattle Google Bridge**.

Changes merged to `main` under `bridge/**` (or triggered manually via **Actions → Deploy Wattle Google Bridge**) are pushed and redeployed automatically at $0 cost by [`.github/workflows/deploy-bridge.yml`](../.github/workflows/deploy-bridge.yml) using `@google/clasp`.

## Required GitHub Actions secrets

Add these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Purpose |
| --- | --- |
| `CLASPRC_JSON` | Full JSON contents of your local `~/.clasprc.json` created by `npx @google/clasp login`. |
| `BRIDGE_SCRIPT_ID` | The Apps Script project **Script ID** (from Apps Script **Project Settings → IDs → Script ID**). Used at run time to generate `bridge/.clasp.json` dynamically so the ID is never committed. |
| `BRIDGE_DEPLOYMENT_ID` | The existing Web App **Deployment ID** (from Apps Script **Deploy → Manage deployments**, or `npx @google/clasp deployments`) so redeploys update the existing Web App URL in place. |

An optional `NTFY_TOPIC` repository secret (shared with the Iris release workflow) sends a short `ntfy.sh` notification (`Wattle Google Bridge deployed`) after a successful run.

If `CLASPRC_JSON` or `BRIDGE_SCRIPT_ID` is not set, or if `bridge/appsscript.json` has not been pulled yet, the workflow skips cleanly with exit code `0`.

## One-time initial pull (`Code.gs` and `appsscript.json`)

Run these steps once on a local machine with Node.js 20+:

1. Enable the Google Apps Script API at <https://script.google.com/home/usersettings>.
2. Authorise `clasp` with the Google account that owns the Bridge script:

   ```bash
   npx @google/clasp login
   ```

   Copy the contents of `~/.clasprc.json` into the `CLASPRC_JSON` GitHub Actions secret.

3. From the `bridge/` folder, create a local `.clasp.json` (git-ignored) pointing to your Script ID:

   ```bash
   cd bridge
   printf '{"scriptId":"YOUR_SCRIPT_ID","rootDir":"."}\n' > .clasp.json
   ```

4. Pull the current Apps Script project files into `bridge/`:

   ```bash
   npx @google/clasp pull
   ```

   This downloads `Code.gs` (or `Code.js`) and `appsscript.json` into `bridge/`.

5. Confirm `.clasp.json` is ignored (`git status`), then commit `Code.gs` and `appsscript.json` on a branch and open a pull request.

Once automated deployment is active, treat `bridge/` in this repository as the source of truth rather than editing directly in the Apps Script web editor, as `clasp push --force` overwrites remote changes.
