# Design system and Figma reference

## Design evidence

The source design is [MORALITY in Figma](https://www.figma.com/design/PXkRMYOjxLtOeDQGCfr4eu). When implementing a page, inspect the relevant screen through the Figma integration if available. Use the file key `PXkRMYOjxLtOeDQGCfr4eu` and the node ID below when the tool needs identifiers.

If Figma is unavailable, search for local exported maquettes and existing design documentation, then use the repository's established styles and the requirements here. At skill creation, [docs/](../../../../docs/) contained only a placeholder and no exported maquettes were found. Recheck rather than assuming that remains true. State unavailable design access and any visual assumptions; this reference records user-provided screen IDs, not a claim that the designs were inspected.

| Morality Experiences screen | Figma node |
| --- | --- |
| Landing page | `4:17` |
| Experience library | `4:72` |
| Experience details | `4:127` |
| Narrative player | `4:156` |
| Decision scene | `4:172` |
| Philosophical reflection | `4:190` |
| Community analytics | `4:216` |
| Moral Mirror | `4:260` |
| History | `4:291` |

| Authentication / Morality Studio screen | Figma node |
| --- | --- |
| Login | `5:17` |
| Registration | `5:35` |
| Studio dashboard | `5:60` |
| Experience workspace | `5:114` |
| Chapters | `5:181` |
| Character manager | `5:253` |
| Story graph | `5:339` |
| Scene designer | `5:419` |
| Media library | `5:511` |
| Moral rule editor | `5:577` |
| Publishing | `5:648` |
| Writer analytics | `5:722` |

## Visual identity

The public platform is cinematic, philosophical, editorial, atmospheric and minimal. Studio is a professional dark creative workspace. Preserve cinematic imagery, restrained surfaces and clear hierarchy; avoid generic SaaS aesthetics, excessive rounded cards and bright gradients.

Reuse the tokens in [tokens.css](../../../../frontend/src/styles/tokens.css):

| Role | Color | Existing CSS variable |
| --- | --- | --- |
| Obsidian | `#0D0D0D` | `--color-obsidian` |
| Charcoal | `#1C1C1C` | `--color-charcoal` |
| Ivory | `#E9E4DA` | `--color-ivory` |
| Crimson | `#8B3030` | `--color-crimson` |
| Muted gold | `#A89B85` | `--color-gold` |
| Studio background | `#161719` | `--color-studio` |
| Studio panels | `#212226` | `--color-panel` |
| Borders | `#383A3D` | `--color-border` |
| Secondary text | `#AAA39A` | `--color-muted` |

Prefer semantic tokens such as `--background`, `--surface`, `--text-primary`, `--text-secondary` and `--accent` for themed UI. The existing `.studio-theme` switches the background, surface and heading font. Reuse spacing, radius, container, sidebar, navbar and transition tokens instead of introducing duplicate literal scales.

Use **Cormorant Garamond** for editorial headings (`--font-heading`) and **Inter** for body text and Studio interfaces (`--font-body`). Studio's theme uses the body font for headings. Preserve existing font loading and fallbacks; do not add an unrelated font system.

## Existing CSS to reuse

[frontend/src/styles.css](../../../../frontend/src/styles.css) imports these global files:

| Source | Existing reusable rules |
| --- | --- |
| [tokens.css](../../../../frontend/src/styles/tokens.css) | Colors, themes, typography scale, spacing, borders, layout dimensions and transitions |
| [reset.css](../../../../frontend/src/styles/reset.css) | Base reset; inspect before overriding element defaults |
| [typography.css](../../../../frontend/src/styles/typography.css) | Heading styles, `.hero-title`, `.eyebrow`, `.text-muted`, `.text-accent` |
| [components.css](../../../../frontend/src/styles/components.css) | `.btn` with `.btn-primary`, `.btn-outline`, `.btn-danger`; `.form-group`, `.form-label`, `.form-control`, `.form-error`; `.card`, `.choice-btn` |
| [layouts.css](../../../../frontend/src/styles/layouts.css) | `.container`, `.page`, `.section`, `.grid`, `.grid-2`, `.grid-3`, `.flex-center` and responsive behavior |
| [animations.css](../../../../frontend/src/styles/animations.css) | `.fade-in`, `.fade-up`, `.cinematic-reveal` and reduced-motion overrides |

Reuse shared rules before adding styles. Keep genuinely reusable additions in the appropriate global file; keep page-specific composition in component CSS. Do not duplicate the design system inside individual components or add a UI framework to approximate the Figma screens.

## Accessibility and responsive behavior

Use semantic headings and controls, keyboard-accessible interactions, visible focus, associated form labels and understandable errors. Check contrast in context, particularly imagery overlays and muted text. Preserve responsive layouts and ensure Studio navigation and authoring controls remain usable on smaller screens. Existing grids collapse at `768px`; inspect surrounding layout before choosing additional breakpoints.

Preserve `prefers-reduced-motion` support when adding animations or transitions. Cinematic effects must not prevent navigation, obscure choices or become necessary to understand the narrative.
