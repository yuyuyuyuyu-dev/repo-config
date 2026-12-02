# repo-config

Configuration and workflows shared by my repositories.

## Table of contents

- [Why it was built](#why-it-was-built)
- [What it provides](#what-it-provides)
- [How to use](#how-to-use)
- [License](#license)

## Why it was built

I had been defining the same workflows again and again in each repository, and checking that a new repository does the same as the others had become tedious.

## What it provides

| Name                                                    | For                                | What it does                                                                                                  |
| ------------------------------------------------------- | ---------------------------------- | ------------------------------------------------------------------------------------------------------------- |
| [Biome](#biome)                                         | Every repository but Vite projects | Runs [Biome](https://biomejs.dev/).                                                                           |
| [Oxc](#oxc)                                             | Vite projects                      | Runs [Oxlint](https://oxc.rs/docs/guide/usage/linter) and [Oxfmt](https://oxc.rs/docs/guide/usage/formatter). |
| [Kotlin lint](#kotlin-lint)                             | Kotlin projects                    | Runs Detekt and ktlint, and checks the formatting of the version catalog.                                     |
| [Deploy to GitHub Pages](#deploy-to-github-pages)       | Compose for Web projects           | Builds the app and deploys it to GitHub Pages.                                                                |
| [Set up the JDK and Gradle](#set-up-the-jdk-and-gradle) | Kotlin projects                    | Sets up Gradle on Zulu 25 for a Kotlin project, or on Zulu 21 for a Compose Multiplatform project.            |
| [Detekt config](#detekt-config)                         | Kotlin projects                    | Holds the Detekt rules that every Kotlin project follows.                                                     |
| [Renovate presets](#renovate-presets)                   | Repositories that use Renovate     | Groups and auto-merges minor and patch updates.                                                               |

## How to use

### Workflows

Each workflow is a reusable workflow. Call it from a job in your own workflow, which decides when it runs. The workflows that run Gradle set it up with [Set up the JDK and Gradle](#set-up-the-jdk-and-gradle).

#### Biome

Runs `biome ci` with the version of Biome that the repository pins. The repository has to have `package.json` with Biome in `devDependencies` and a `biome` script, and `package-lock.json`. It runs `npm ci` and then `npm run biome -- ci`. Add them with:

```bash
npm install --save-dev --save-exact @biomejs/biome
npm pkg set scripts.biome=biome
```

Then format the files locally with the same Biome:

```bash
npm run biome -- check --write
```

Run Biome through the script rather than with `npx biome`, which runs a version other than the pinned one when Biome is not installed.

```yaml
jobs:
  biome:
    name: Biome
    permissions:
      contents: read
    uses: yuyuyuyuyu-dev/repo-config/.github/workflows/biome.yml@main
```

#### Oxc

Runs Oxlint and Oxfmt as parallel jobs, with the versions that the repository pins. A Vite project uses it in place of [Biome](#biome). The repository has to have `package.json` with Oxlint and Oxfmt in `devDependencies`, an `oxlint` script, an `oxfmt` script and `packageManager` naming pnpm, and `pnpm-lock.yaml`. It sets up the pnpm that `packageManager` names, runs `pnpm install --frozen-lockfile`, and then `pnpm run oxlint --deny-warnings`, which fails on warnings too, and `pnpm run oxfmt --check`. Add them with:

```bash
pnpm add --save-dev --save-exact oxlint oxfmt
pnpm pkg set scripts.oxlint=oxlint scripts.oxfmt=oxfmt
```

Then lint and format the files locally with the same Oxlint and Oxfmt:

```bash
pnpm run oxlint
pnpm run oxfmt
```

Oxlint reads `.oxlintrc.json` and Oxfmt reads `.oxfmtrc.json` of the repository, if it has them.

```yaml
jobs:
  oxc:
    name: Oxc
    permissions:
      contents: read
    uses: yuyuyuyuyu-dev/repo-config/.github/workflows/oxc.yml@main
```

#### Kotlin lint

Runs three Gradle tasks as parallel jobs: `detekt` of the [Detekt Gradle plugin](https://detekt.dev/docs/gettingstarted/gradle), `ktlintCheck` of [ktlint-gradle](https://github.com/JLLeitschuh/ktlint-gradle), and `versionCatalogFormat` of [version-catalog-update](https://github.com/littlerobots/version-catalog-update-plugin), which fails when the version catalog is not formatted. The project has to apply these three plugins.

Next to `detekt`, the Detekt job runs every task with type resolution that the project has, such as `detektMain` and `detektTest`, or `detektMainJvm` and `detektMainAndroid` in a Kotlin Multiplatform project. Rules that need type resolution run only in these tasks, which Detekt makes only for JVM and Android targets. A project with only JS or Wasm targets is checked by `detekt` alone, without these rules.

Gradle runs on the JDK that [Set up the JDK and Gradle](#set-up-the-jdk-and-gradle) chooses from the inputs. A Kotlin project passes nothing and gets Zulu 25:

```yaml
jobs:
  kotlin-lint:
    name: Kotlin lint
    permissions:
      contents: read
    uses: yuyuyuyuyu-dev/repo-config/.github/workflows/kotlin-lint.yml@main
```

A Compose Multiplatform project says so, and gets Zulu 21:

```yaml
with:
  compose-multiplatform: true
```

| Input                   | Default | Description                                                                          |
| ----------------------- | ------- | ------------------------------------------------------------------------------------ |
| `compose-multiplatform` | `false` | `true` for a Compose Multiplatform project.                                          |
| `jdk-distribution`      |         | Passed to [Set up the JDK and Gradle](#set-up-the-jdk-and-gradle) as `distribution`. |
| `jdk-version`           |         | Passed to [Set up the JDK and Gradle](#set-up-the-jdk-and-gradle) as `version`.      |
| `working-directory`     | `.`     | The directory that has `gradlew`.                                                    |

#### Deploy to GitHub Pages

Builds the Wasm app with `./gradlew :<app-module>:wasmJsBrowserDistribution` and deploys `<app-module>/build/dist/wasmJs/productionExecutable` to GitHub Pages. Anything the build needs, such as the library definitions of [AboutLibraries](https://github.com/mikepenz/AboutLibraries), has to be produced by that Gradle task itself.

When it is called on `workflow_run`, it builds the commit that the triggering run checked, not the latest one.

```yaml
name: Deploy

on:
  workflow_run:
    workflows: [CI]
    types: [completed]
    branches: [main]

permissions: {}

jobs:
  deploy:
    name: Deploy
    if: github.event.workflow_run.conclusion == 'success' && github.event.workflow_run.event == 'push'
    permissions:
      contents: read
      pages: write
      id-token: write
    uses: yuyuyuyuyu-dev/repo-config/.github/workflows/deploy-to-github-pages.yml@main
    with:
      app-module: webApp
```

| Input        | Default | Description                                   |
| ------------ | ------- | --------------------------------------------- |
| `app-module` |         | The name of the Gradle module of the web app. |

The repository has to set the source of GitHub Pages to GitHub Actions in its settings.

### Actions

#### Set up the JDK and Gradle

Sets up Gradle and the JDK it runs on. Use it in the jobs of your own workflows that run Gradle, with the same inputs as the workflows of this repository get, so that every job runs Gradle on the same JDK:

```yaml
steps:
  - name: Set up the JDK and Gradle
    uses: yuyuyuyuyu-dev/repo-config/.github/actions/setup-jdk-and-gradle@main
    with:
      compose-multiplatform: true
```

| `compose-multiplatform` | `distribution` and `version` | JDK                                                                                                 |
| ----------------------- | ---------------------------- | --------------------------------------------------------------------------------------------------- |
| `true`                  | not passed                   | Zulu 21, which `gradle/gradle-daemon-jvm.properties` of the Compose Multiplatform template asks for |
| `true`                  | passed                       | Fails, because a Compose Multiplatform project always runs on the JDK of the template               |
| `false` (default)       | not passed                   | Zulu 25                                                                                             |
| `false` (default)       | passed                       | The one passed, as [actions/setup-java](https://github.com/actions/setup-java) names it             |

Passing only one of `distribution` and `version` fails.

It also caches the dependencies that Gradle downloads, so a job that uses it needs no cache of its own.

### Detekt config

[`detekt.yml`](detekt.yml) holds the rules that every Kotlin project follows, for Detekt 2.0:

- Every argument but a trailing lambda is passed by name, wherever the function allows it.
- A file under a `spec` directory imports nothing from a `nonspec` package.
- A function annotated with `@Composable` may be named in PascalCase.
- Once a chained call is wrapped, every call after it is wrapped too.
- Detekt does not check the line length, which is left to ktlint.

Read it with the commit pinned in the URL, before the configuration of the project itself, which can add to it and override it:

```kotlin
detekt {
    buildUponDefaultConfig = true
    config.from(
        resources.text.fromUri("https://raw.githubusercontent.com/yuyuyuyuyu-dev/repo-config/<commit>/detekt.yml").asFile(),
        rootProject.files("config/detekt/detekt.yml"),
    )
}
```

The [Renovate presets](#renovate-presets) move the commit to the latest one of main.

The wrapping of chained calls conflicts with `chain-method-continuation` of ktlint, so turn it off in `.editorconfig`:

```ini
[*.{kt,kts}]
ktlint_standard_chain-method-continuation = disabled
```

### Renovate presets

| Preset                                                    | What it does                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| --------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `github>yuyuyuyuyu-dev/repo-config`                       | Extends `config:recommended`, groups minor and patch updates of every kind of dependency into one pull request, and auto-merges it once the checks pass. Only one pull request is open at a time, because a pull request must be up to date with main before it merges. Commits start with `build(deps):` and pull requests are labeled `dependencies`, as Dependabot does. No Dependency Dashboard issue is created. It also moves the commit of [Detekt config](#detekt-config) in `build.gradle.kts` to the latest one of main, and auto-merges it once the checks pass. |
| `github>yuyuyuyuyu-dev/repo-config:compose-multiplatform` | Leaves every `gradle/libs.versions.toml` in the repository to [update-compose-multiplatform](https://github.com/yuyuyuyuyu-dev/update-compose-multiplatform).                                                                                                                                                                                                                                                                                                                                                                                                               |

Extend them from `renovate.json` of your repository:

```json
{
	"$schema": "https://docs.renovatebot.com/renovate-schema.json",
	"extends": [
		"github>yuyuyuyuyu-dev/repo-config",
		"github>yuyuyuyuyu-dev/repo-config:compose-multiplatform"
	]
}
```

## License

[MIT](LICENSE)
