# Scenario for GuicedEE/OpenAPI#5

- Issue: https://github.com/GuicedEE/OpenAPI/issues/5
- Author: Codex (scenario author)
- Base revision: 2f8ae9372632e04bd8f36eee6209ee0c576eedc6
- Issue body read: 2026-12-15 07:33:53 UTC

Run as an independent verifier after implementation. Inspect the issue evidence and the default-branch SonarCloud analysis at https://sonarcloud.io/dashboard?id=GuicedEE_OpenAPI; correlate every claim with the analysis revision and the delivered revision. Do not count inaccessible or stale analysis as a pass. A maintainer-approved disposition must be evidenced, not assumed.

| # | Acceptance item (verbatim) | Command or inspection | Success observation | Negative observation |
| --- | --- | --- | --- | --- |
| S1 | Refresh the default-branch analysis and confirm the revision and project key GuicedEE_OpenAPI. Report any material change to the baseline or estimate. | Inspect the default-branch analysis metadata and issue evidence; compare its revision to `git rev-parse HEAD` in the delivered default-branch checkout and compare counts with the 2026-03-13 baseline of 23 issues and 0 hotspots. | Fresh analysis identifies project key and exact default-branch revision; material baseline or estimate changes are reported. | Missing, stale, wrong-project or wrong-revision analysis, or an unexplained material change. |
| S2 | Reconcile all open issues by rule and severity against the refreshed scan. Fix confirmed defects and document evidence for any proposed false positives. | Inspect the refreshed issue inventory grouped by rule and severity, including java:S3740, java:S112, java:S1905 and higher severities, and compare each issue with the issue's reconciliation, code and regression-test evidence. | Every open finding is accounted for by rule and severity; confirmed defects have root-cause fixes and regression evidence; proposed false positives have specific supporting evidence. | An unaccounted finding, unsupported false-positive claim, or confirmed defect without a fix and regression evidence. |
| S3 | Review every hotspot with supporting evidence. Escalate any disposition needing maintainer approval and keep the issue open pending resolution. | Inspect the refreshed hotspot inventory, each review and supporting evidence, and the issue's status and escalation evidence. | Every hotspot has an evidenced review; any disposition requiring approval is escalated and the issue remains open until resolved. An evidenced zero-hotspot inventory satisfies the review. | An unreviewed hotspot, unsupported disposition, or closure while required approval remains unresolved. |
| S4 | Verify zero actionable issues, no new issues and passing reliability, security and maintainability conditions. Attach before and after counts. | Compare before and after analysis inventories, new-issue results and quality-gate condition details against the issue evidence. | Counts are attached and traceable to analyses; no actionable or new issues remain and all three named conditions pass. | Missing counts or analysis, any actionable or new issue, or a failed or unavailable named condition. |
| S5 | Run the owning module's Maven verify lifecycle and all existing tests. Record exact revisions, commands, results, analysis URL and limitations on this issue. Separate local results from CI evidence and report blocked checks explicitly. | In the delivered repository root run `mvn verify` with tests enabled; inspect test reports and issue evidence, including exact revisions, commands, results, analysis URL, limitations and separately identified local and CI results. | Verify succeeds, all existing tests run and pass, and the issue records the requested evidence and any blocked checks explicitly. | Verify fails, tests are skipped or fail, or requested evidence is absent, conflated or falsely reported as passed. |

## Fixtures

None.

## Result at the base revision

`git rev-parse HEAD` in the repository root returned `2f8ae9372632e04bd8f36eee6209ee0c576eedc6`. S1–S4 could not be evaluated: anonymous requests to the SonarCloud issue API using PowerShell `Invoke-RestMethod` failed with an unexpected connection close, and `curl.exe` failed with Schannel `SEC_E_NO_CREDENTIALS` and HTTP 000. The supplied issue body contains no refreshed analysis or reconciliation evidence. S5 was not run: Maven verify may create build output or modify files outside the only authorized scenario paths. Therefore no row passed at base; these are blocked observations, not demonstrated failures or proof of the intended change.

## Gaps

All five rows require post-implementation issue and SonarCloud evidence, which was unavailable at base. S5 additionally requires running Maven verify in an environment authorized to write build outputs and dependencies. CI evidence, maintainer approvals and live SonarCloud results cannot be established by local source inspection. The supplied repository instruction file `AGENTS.md` does not exist at the base revision.
