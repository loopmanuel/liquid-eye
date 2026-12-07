<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Liquid Eye Changelog

## [Unreleased]
### Added
- Liquid file type with syntax highlighting, keeping HTML/CSS/JS support around Liquid code
- `.css.liquid`, `.scss.liquid` and `.js.liquid` files
- JSON, JavaScript and CSS injection in `{% schema %}`, `{% javascript %}` and `{% stylesheet %}`
- Liquid highlighting in JavaScript and TypeScript template literals tagged `liquid`
- Completions, hovers, Theme Check diagnostics and quick fixes through Shopify's theme language server (`shopify theme language-server`)
- Reformat Code with Prettier and `@shopify/prettier-plugin-liquid`
- Live templates for common tags and a section `{% schema %}` skeleton
- Settings page (Settings | Languages & Frameworks | Shopify Liquid) for the Shopify CLI path
- Shopify CLI auto-detection: the configured path, then the project's `node_modules/.bin` (trusted projects only), then PATH
- "Shopify CLI not found" notification with Configure… and Installation guide actions
- Plugin and file icons

### Security
- The project's own Prettier and Shopify CLI only run in trusted projects
- Node.js and the Shopify CLI are started by absolute path, so a `node.exe` in the project folder can't take their place on Windows
