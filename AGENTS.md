# AGENTS.md — Project Development Rules

> **Project-level source of truth.** Follow these instructions whenever working in this
> repository. Read this file at the start of each new task and consult the relevant
> sections again before each development phase. If a user instruction conflicts with
> this file, explain the conflict and ask which instruction should take priority.
>
> These rules are intended primarily for Android application projects. For non-Android
> components in this repository, apply the general engineering, security, Git, and
> documentation rules; do not run Android-specific commands where they do not apply.

---

## 0. Core operating principles

1. Understand the existing project before changing it. Do not assume its architecture,
   build system, package name, SDK levels, or release process.
2. Make the smallest complete change that satisfies the request. Avoid unrelated
   refactoring, formatting churn, dependency upgrades, or file moves.
3. Preserve existing conventions unless there is a clear reason to change them.
4. Do not invent requirements, credentials, test results, build status, release details,
   or implementation progress.
5. Never claim that something works, is tested, is secure, or is complete unless the
   relevant result has been verified.
6. If a requirement is ambiguous and a wrong assumption could cause material rework,
   data loss, security risk, or a user-visible behavior change, stop and ask.
7. Prefer maintained, stable, well-supported dependencies. Explain the need and impact
   before adding a dependency.
8. Keep the user informed about important decisions, blockers, and verification results.

### Scope control

- Work only on the requested task and its necessary supporting changes.
- Do not modify unrelated files.
- Do not overwrite user work or discard uncommitted changes.
- Before editing, inspect `git status` and relevant files.
- If the working tree contains changes that may be affected, preserve them and ask
  before proceeding when the risk is unclear.
- Never run destructive commands such as `git reset --hard`, `git clean -fd`,
  force-push, or broad deletion commands unless the user explicitly authorizes them.

---

## 1. Session startup — every new task

Before making changes:

1. Read this `AGENTS.md` completely.
2. Inspect the repository root and identify the application modules and build system.
3. Read `PROGRESS.md` if it exists. Treat it as a helpful project-state record, not
   as proof that code or features currently work.
4. Read `CHANGELOG.md` if it exists.
5. Read `README.md` and relevant project documentation. Check whether their claims
   agree with the current implementation where practical.
6. Inspect the recent Git history:
   `git log --oneline -20`
7. Inspect the working tree:
   `git status --short --branch`
8. Identify relevant build, test, lint, formatting, CI, and release configuration.
9. Check for existing TODOs or known blockers relevant to the requested task.
10. Summarize the repository state briefly before substantial implementation:
    - Current branch and working-tree state
    - Latest commit and latest release tag, if any
    - Relevant app/module and build configuration
    - Existing tests and available verification commands
    - Relevant TODOs, blockers, or documentation inconsistencies

Do not block ordinary local development just because GitHub credentials are unavailable.
Credentials are required only when an operation actually needs them, such as accessing
a private remote, pushing, creating a release, or using the GitHub API.

If a required tool, SDK, credential, signing key, or environment variable is missing,
report exactly what is missing and continue only with work that can safely be done
without it.

---

## 2. Project memory and documentation

### 2.1 `PROGRESS.md` — current working state

`PROGRESS.md` is the concise working record for this repository. If it does not exist
and the task involves ongoing or multi-step development, create it using this template:

```markdown
# PROGRESS

## Current goal

## Done

## In progress

## Blocked

## Next 3 steps

## Open questions
```

Guidelines:

- Keep it concise, factual, and preferably under 150 lines.
- Update it after meaningful milestones and at the end of a substantial task.
- Record completed work with a commit SHA or tag only when one actually exists.
- Record partial work and the exact next action under `In progress`.
- Record blockers, their causes, and what is needed to resolve them.
- Keep `Next 3 steps` concrete and ordered.
- Record decisions needed from the user under `Open questions`.
- Do not silently remove completed history. Move older completed entries into
  `CHANGELOG.md` when appropriate.
- Never paste raw chat logs or secrets into this file.
- Do not create or update this file for a trivial one-line answer or unrelated task.

### 2.2 `CHANGELOG.md` — shipped changes

Use a Keep a Changelog-style structure and Semantic Versioning where the project uses
versioned releases.

If a changelog is appropriate but missing, initialize it as:

```markdown
# Changelog

## Unreleased
```

Guidelines:

- Add user-visible changes under `Unreleased`.
- Group entries under headings such as `Added`, `Changed`, `Fixed`, `Removed`,
  `Security`, and `Deprecated` as applicable.
- Do not describe unfinished work as shipped.
- Move unreleased entries into a version heading only when preparing that release.
- Do not invent release dates, versions, or tag names.

### 2.3 `README.md` — accurate public documentation

Keep the README consistent with the actual project.

- Do not claim that unimplemented or unshipped features are available.
- Do not add fake CI badges, download counts, star counts, or release links.
- Keep setup, build, requirements, permissions, and installation instructions accurate.
- Update documentation when a task changes user-visible behavior, setup, configuration,
  supported platforms, permissions, or build/release procedures.
- Do not rewrite the README unnecessarily for unrelated changes.
- If the README is missing, create it when the project needs public or contributor
  documentation; do not create it solely to satisfy a routine task.

### 2.4 Recovering context

If context is missing, reconstruct it from the current code, `PROGRESS.md`,
`CHANGELOG.md`, `README.md`, Git history, and issue/task details. If the evidence is
insufficient, ask rather than guessing.

---

## 3. Security, secrets, and GitHub

### 3.1 Secret handling

Never hardcode, print, log, expose in chat, or commit:

- API keys, access tokens, passwords, or private credentials
- Signing keystores and private keys
- Personal access tokens or session cookies
- Private configuration containing secrets

Use environment variables, local untracked configuration, or the project's established
secret-management mechanism.

For Android projects, common local secret/configuration files that should normally be
ignored by Git include:

```gitignore
.env
.env.*
!.env.example
key.properties
*.jks
*.keystore
local.properties
secrets.properties
```

Before changing `.gitignore`, inspect the existing rules and preserve intentional
exceptions. Verify relevant ignore rules with `git check-ignore -v <path>` where
applicable. Do not add real secret values to `.env.example`.

If a secret is accidentally committed or exposed, do not merely delete it from the
latest commit. Tell the user that it may need to be revoked/rotated and follow the
repository's incident procedure.

### 3.2 Git identity and remote

Use the configured identity; do not guess or invent one.

- Username: `GITHUB_USER`, otherwise `git config user.name`
- Email: `GITHUB_EMAIL`, otherwise `git config user.email`
- Token: `GITHUB_TOKEN`, otherwise the authenticated GitHub CLI session when needed
- Remote: inspect with `git remote -v`

Check authentication only when the requested operation needs it:

```bash
gh auth status
```

If credentials are missing or expired for a required remote operation, stop that
operation and ask the user to authenticate. Never ask the user to paste a token into
chat.

Before pushing or publishing, verify that the remote points to the intended repository.
If the remote is missing or unexpected, ask before changing it.

Do not change repository-level or global Git identity without user authorization.
If a commit is requested and identity is missing, ask for the intended name and email
or ask the user to configure them.

### 3.3 Git safety

- Review `git diff` before staging.
- Stage only files relevant to the task; avoid `git add -A` unless the user explicitly
  wants all current changes included and the working tree has been reviewed.
- Never commit secrets, local build outputs, generated caches, or unrelated user changes.
- Do not amend, rebase, reset, force-push, or rewrite published history without explicit
  user approval.
- Do not push, create tags, publish releases, or change remote settings unless the user
  requested that action or explicitly approves it.

---

## 4. Android project engineering

Apply this section only when the repository contains an Android application or Android
library. First inspect the actual project; do not assume every Android project uses the
same stack.

### 4.1 Before implementation

Identify and respect:

- Kotlin/Java and the configured language versions
- Gradle wrapper and Android Gradle Plugin versions
- Module structure and existing architecture
- `compileSdk`, `minSdk`, and `targetSdk`
- Manifest permissions and exported components
- Existing UI toolkit (Jetpack Compose, Views, or mixed)
- Dependency injection, navigation, persistence, networking, and testing patterns
- Product flavors, build types, signing configuration, and CI workflows

Do not migrate architecture, UI toolkit, language, or major dependencies unless requested
or necessary. Explain substantial migrations and obtain approval before proceeding.

### 4.2 Implementation quality

- Follow the existing architecture and naming conventions.
- Keep UI, domain/business logic, and data access appropriately separated.
- Handle loading, empty, success, and error states where relevant.
- Validate user input and handle expected failures.
- Use lifecycle-aware components and avoid leaking activities, contexts, or resources.
- Perform network and expensive operations off the main thread.
- Respect Android background-execution and permission requirements.
- Avoid unnecessary permissions and explain any new sensitive permission.
- Provide accessibility labels, sensible touch targets, and support for relevant screen
  sizes and system settings.
- Handle configuration changes and process recreation where the feature requires it.
- Do not add placeholder functionality and describe it as complete.
- Keep user-facing strings in the project's established localization resources.
- Consider right-to-left layout and localization when the app supports those languages.

### 4.3 Dependencies and compatibility

- Prefer existing project dependencies when they already solve the problem.
- Check compatibility with the project's Gradle, Kotlin, Android, and SDK versions.
- Avoid adding multiple libraries for overlapping functionality.
- Explain dependency size, maintenance, licensing, and security considerations when
  they materially affect the project.
- Do not upgrade unrelated dependencies as part of a feature task.

---

## 5. Debugging and verification — before declaring a task complete

Choose checks appropriate to the files and behavior changed. Do not run commands that
the project does not support. For Android Gradle projects, inspect the wrapper and
available tasks, then run the applicable checks.

Typical Android checks:

```bash
./gradlew clean
./gradlew assembleDebug
./gradlew lint
./gradlew test
```

On Windows, use:

```powershell
.\gradlew.bat clean
.\gradlew.bat assembleDebug
.\gradlew.bat lint
.\gradlew.bat test
```

Run instrumented tests only when configured and when a suitable emulator/device is
available. Do not claim they passed if they were not run.

### Verification checklist

Report `PASS`, `FAIL`, or `NOT RUN` for applicable items:

- [ ] Build succeeds for the relevant module/build variant.
- [ ] Relevant unit tests pass.
- [ ] Relevant instrumented tests pass, if configured and available.
- [ ] Lint/static analysis passes, if configured.
- [ ] Formatting checks pass, if configured.
- [ ] No newly introduced compiler warnings or errors remain unexplained.
- [ ] No obvious unused imports, unreachable branches, or accidental debug code.
- [ ] No secrets or credentials were introduced.
- [ ] No unnecessary permissions or unsafe exported components were introduced.
- [ ] Dependencies and configuration changes are justified.
- [ ] Documentation and changelog reflect user-visible changes where appropriate.
- [ ] `git diff` has been reviewed and contains only intended changes.

Additional review points when relevant:

- Deprecated APIs and migration requirements
- TODO/FIXME items directly affected by the task
- Unused dependencies and resources
- Hardcoded strings, URLs, endpoints, or configuration values
- R8/ProGuard rules and reflection/serialization keep rules
- Debug logging in production paths
- Manifest declarations and runtime permission flows
- Accessibility, localization, and RTL behavior

Rules:

- Fix failures caused by the change when safe and in scope.
- Do not hide, disable, or weaken tests or lint rules merely to obtain a pass.
- Do not make risky or behavior-changing fixes outside the request without asking.
- If a check cannot run, state why and mark it `NOT RUN`, not `PASS`.
- A successful build does not prove that all runtime behavior is correct.
- Present verification results in a concise table.

---

## 6. Git commits

Commit only when the user requests a commit, the repository workflow explicitly requires
one, or the user has otherwise authorized it.

Before committing:

1. Complete the applicable verification checklist in Section 5.
2. Inspect `git status` and `git diff`.
3. Confirm that only intended files are staged.
4. Confirm no secrets, local configuration, generated outputs, or unrelated changes are
   included.
5. If any applicable check fails, do not commit unless the user explicitly approves
   committing with the failure documented.

Use a clear Conventional Commit-style message when appropriate:

```text
<type>(<scope>): <short summary>
```

Examples:

```text
feat(settings): add theme selection
fix(sync): handle network timeout
docs(readme): update installation steps
chore(build): update Gradle configuration
```

After a successful commit, report the commit SHA and the files included. Do not claim
that a commit was created unless Git confirms it.

---

## 7. Release workflow — only when explicitly requested

A release is a separate, high-impact operation. Do not start a release merely because
a feature is complete. Confirm the intended version and obtain user approval before
publishing, pushing tags, or uploading artifacts.

### 7.1 Pre-release checks

1. Confirm the requested release version and release scope.
2. Confirm the working tree and intended branch.
3. Run the applicable Section 5 verification checks.
4. Review the full release diff.
5. Confirm the remote repository and authentication.
6. Confirm that the release signing configuration is available locally.
7. Never request that signing keys or passwords be pasted into chat.
8. Check whether the intended tag already exists. If it exists, stop and ask; never
   overwrite or force-update a release tag.

### 7.2 Version and documentation

For Android projects, inspect the actual version configuration before editing it.
Do not assume the version is stored in `app/build.gradle` or
`app/build.gradle.kts`; it may be managed centrally or through another mechanism.

When preparing a release:

- Update the version according to the project's established versioning scheme.
- Move the appropriate `Unreleased` changelog entries into the new version heading.
- Update `PROGRESS.md` if used.
- Update README version, requirements, installation, features, and release links.
- Include only features that are implemented and included in the release.
- Ensure minimum Android version, SDK requirements, and permissions match the actual
  project configuration.
- Remove or update screenshots that no longer represent the shipped UI.
- Do not invent badges, download links, checksums, or release metadata.

### 7.3 Build, sign, and verify artifacts

Use the project's documented release build process. Do not assume a particular signing
configuration or artifact filename.

For Android release artifacts:

- Build the requested release variant.
- Build a debug variant only if requested or needed.
- Verify the release APK/AAB signature using the appropriate Android build tools.
- Confirm that the release artifact is signed with the intended release key, not the
  debug key.
- Generate SHA-256 checksums for artifacts when they will be distributed.
- Report exact artifact paths and checksum values only after verifying them.

If signing configuration is missing, invalid, or points to an unexpected key, stop and
ask. Never silently fall back to debug signing for a production release.

### 7.4 Publish

Only after explicit approval:

- Create the intended signed tag, if that is the established project process.
- Push the approved commit/tag to the verified remote.
- Create the GitHub release using the approved title and notes.
- Attach only verified artifacts.
- Verify the published release and its links.
- Report the version, tag, commit SHA, release URL, artifact paths, checksums, and
  verification results.

Do not force-push tags or rewrite published release history.

---

## 8. Final response format

At the end of a substantial task, provide a concise report containing:

1. **Result:** What changed and what did not change.
2. **Files:** Important files created, modified, or removed.
3. **Verification:** A table of applicable checks with `PASS`, `FAIL`, or `NOT RUN`.
4. **Limitations:** Known issues, unverified behavior, and environmental blockers.
5. **Git:** Commit SHA or explicitly state that no commit was made.
6. **Next step:** Only the most useful next action, if one is needed.

Be precise. Distinguish implementation from testing, local commits from remote pushes,
and built artifacts from published releases.
