# ProceduralMotion Agent & Development Guidelines

## Multi-Version Branch & Development Workflow
Always follow this strict workflow for any feature, refactor, bugfix, or test:

1. **Prototype on `mc-26.2`**:
   - Always implement, iterate, and verify changes on `mc-26.2` first.
   - Run `./gradlew check` and headless smoke test (`python3 scripts/run_smoke_test.py --loader both`) on `mc-26.2` to confirm behavior.

2. **Commit to `main`**:
   - `main` is the shared, canonical trunk containing version-agnostic code.
   - Never commit version-divergent files to `main`.
   - Commit the verified shared changes directly to `main`.

3. **Merge `main` to ALL Version Branches**:
   - **NEVER cherry-pick** commits from `main` to version branches. Always use `git merge main`.
   - When additional version branches are created, merge `main` into all of them in a single loop command and run `./gradlew check` on each:
     ```bash
     for branch in mc-26.2; do echo "=== Merging and verifying $branch ===" && git checkout "$branch" && git merge main -m "Merge main into $branch" && ./gradlew check || exit 1; done && git checkout mc-26.2
     ```
   - When merging `main` into a version branch:
     - Retain branch-specific adaptations (`gradle.properties`, Loom/NeoForge configurations, version-specific model/renderer/screen adapters).
     - Integrate all shared feature changes from `main`.

4. **Architecture Rules**:
   - Keep `com.drinfonty.proceduralmotion.animation.*` 100% pure Java (zero Minecraft imports) so all procedural physics and kinematics remain JUnit-testable and trivially portable across MC versions.
   - Never inject client mixins into shared/common Minecraft classes without an `isClientSide()` guard (`ClientMixinServerSafetyTest` enforces this).
   - Run `./gradlew check` across all branches to verify clean builds and passing tests.
