# Multi-Version Workflow Rule

- **Step 1**: Prototype, iterate, and verify changes on `mc-26.2` first.
- **Step 2**: Commit verified shared changes to `main`. Never commit version-divergent files to `main`.
- **Step 3**: Merge `main` into all version branches using `git merge main` (NEVER cherry-pick).
  - Active version branches: `mc-26.2`.
- **Step 4**: Run `./gradlew check` across all branches to verify everything compiles and tests pass.
