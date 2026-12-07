# Liquid Eye

![Build](https://github.com/loopmanuel/liquid-eye/workflows/Build/badge.svg)

Shopify Liquid support for WebStorm and other JetBrains IDEs, powered by Shopify's official theme language server.

## Features

| Feature | Provided by |
|---|---|
| Syntax highlighting in `.liquid`, with WebStorm's HTML/CSS/JS support kept around the Liquid | plugin |
| `.css.liquid`, `.scss.liquid`, `.js.liquid` (the inner extension picks the surrounding language) | plugin |
| JSON in `{% schema %}`, JS in `{% javascript %}`, CSS in `{% stylesheet %}` | plugin |
| Liquid (and HTML) highlighting in ``liquid`…` `` template literals in JS/TS | plugin |
| Reformat Code with Prettier + `@shopify/prettier-plugin-liquid` | plugin |
| Live templates: `if`, `unless`, `case`, `for`, `capture`, `form`, `paginate`, `render`, `section`, `liquid`, `raw`, `comment`, `stylesheet`, `javascript`, `schema` | plugin |
| Completions for tags, filters, objects and properties, translation keys, `render` snippet names, `{% schema %}` and theme JSON | Shopify language server |
| Hover docs with shopify.dev links, Theme Check diagnostics and quick fixes, go to definition, document links, auto-closing `{{ }}` / `{% %}` | Shopify language server |

The language server downloads the latest [theme-liquid-docs](https://github.com/Shopify/theme-liquid-docs) on its own,
so tag, filter, object and schema data stays current without plugin updates.

## Requirements

- WebStorm 2026.2 or newer, or another JetBrains IDE with JavaScript and LSP support (IntelliJ IDEA Ultimate,
  PhpStorm, RubyMine, …).
- [Node.js](https://nodejs.org) 22.12 or newer (required by the Shopify CLI).
- **Shopify CLI**, for completions, hovers and diagnostics.
- **Prettier with the Liquid plugin**, only for formatting.

### 1. Install the Shopify CLI (globally)

Install it once per machine, with whichever package manager you use:

```sh
npm install -g @shopify/cli@latest
# or
yarn global add @shopify/cli@latest
# or
pnpm install -g @shopify/cli@latest
# or, on macOS
brew tap shopify/shopify && brew install shopify-cli
```

Check it with `shopify version`, then **restart the IDE** so it picks up the new PATH.

Liquid Eye starts `shopify theme language-server` in the background. You don't need to log in to Shopify or connect a
store for this.

**Global or per project?** Use the global install. It's what [Shopify recommends](https://shopify.dev/docs/api/shopify-cli),
and the global CLI upgrades itself, which keeps Theme Check and the Liquid docs current.

A per-project install also works: `npm i -D @shopify/cli` in the theme. Liquid Eye uses
`node_modules/.bin/shopify` ahead of the global one, but only in [trusted projects](https://www.jetbrains.com/help/webstorm/project-security.html).
That's useful for pinning one CLI version across a team. It doesn't upgrade itself, so update it like any other dependency.

If you use nvm (or nvm-windows), global packages belong to one Node version: install the CLI under the version your
shell uses by default.

### 2. Install Prettier for formatting (per theme, optional)

Formatting runs the theme's own Prettier, so add it to each theme:

```sh
npm i -D prettier @shopify/prettier-plugin-liquid
```

Then add a `.prettierrc` in the theme root:

```json
{
  "plugins": ["@shopify/prettier-plugin-liquid"]
}
```

**Code | Reformat Code** (and "Reformat on save") then gives the same result as `npx prettier --write` and CI.
`.prettierrc` and `.prettierignore` are respected. A globally installed Prettier isn't used.

## Configuration

**Settings | Languages & Frameworks | Shopify Liquid** has one field, **Shopify CLI executable**. Leave it empty to
auto-detect, in this order:

1. the path set here;
2. the project's `node_modules/.bin/shopify` (trusted projects only);
3. `shopify` on PATH. The page shows which one was found.

Set it if the IDE can't find the CLI, or to choose between several installs. Typical paths:

| Install | Path |
|---|---|
| npm on Windows | `%APPDATA%\npm\shopify.cmd` |
| nvm-windows | `C:\nvm4w\nodejs\shopify.cmd` |
| Homebrew, Apple silicon | `/opt/homebrew/bin/shopify` |
| Homebrew, Intel Mac | `/usr/local/bin/shopify` |

Run `where shopify` (Windows) or `which shopify` (macOS, Linux) to find yours. Saving the setting restarts the language
server.

Theme Check reads its rules from `.theme-check.yml` in the theme root, as the CLI does.

## Troubleshooting

- **No completions or diagnostics.** Open the theme root as the project: the folder containing `assets/` and
  `snippets/` (or `.theme-check.yml`). The language server looks for that folder to find the theme.
- **"Shopify CLI not found".** Install the CLI as above and restart the IDE, or click **Configure…** and set the path.
- **Formatting reports "Prettier not found".** Run `npm i -D prettier @shopify/prettier-plugin-liquid` in the theme.
  For "Node.js not found", set an interpreter in Settings | Languages & Frameworks | Node.js.
- **Plugin won't enable.** JetBrains' "Liquid" plugin and Liquid Hero also handle `.liquid` files. Disable them first.

## Development

- `./gradlew test` runs the lexer, PSI, injection and CLI-detection tests in `src/test/kotlin/.../LiquidTest.kt`.
- `./gradlew runIde` starts a sandbox IDE with the plugin. Open a theme (for example from `shopify theme init`) to try it.
- `./gradlew verifyPlugin` checks compatibility against the IDE versions in `build.gradle.kts`.

## Releasing

**First release (1.0.0).** JetBrains Marketplace only accepts the first upload through its website:

1. `./gradlew patchChangelog buildPlugin`, then commit the updated `CHANGELOG.md`.
2. Optional: [sign the plugin](https://plugins.jetbrains.com/docs/intellij/plugin-signing.html). Unsigned plugins
   install with a warning.
3. On [plugins.jetbrains.com](https://plugins.jetbrains.com), choose **Upload plugin** and upload
   `build/distributions/liquid-eye-1.0.0.zip`. Set the license to MIT, and the source code and issue tracker URLs to
   this repository. Your vendor profile needs a website and a contact email.
4. Delete the `1.0.0` draft release that the Build workflow creates on GitHub. Publishing it would upload 1.0.0 again
   and fail.

**Later releases.**

1. Add a `PUBLISH_TOKEN` secret to the GitHub repository, using a token from
   [Marketplace › My Tokens](https://plugins.jetbrains.com/author/me/tokens). To sign, also add `CERTIFICATE_CHAIN`,
   `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD`.
2. Bump `version` in `gradle.properties`, add notes under `[Unreleased]` in `CHANGELOG.md`, and push to `main`.
3. Publish the draft release that the Build workflow creates. The Release workflow uploads the plugin and opens a pull
   request with the patched changelog. New versions go through Marketplace review before they're listed.

## License

[MIT](LICENSE). Liquid Eye is an independent project, not affiliated with or endorsed by Shopify Inc. Shopify is a
trademark of Shopify Inc.

---
Plugin based on the [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).
