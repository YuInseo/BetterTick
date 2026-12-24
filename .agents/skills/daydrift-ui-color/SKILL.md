---
name: daydrift-ui-color
description: Use for Daydrift Android palette, skin, and calendar color changes in Jetpack Compose.
---

# Daydrift Android color

Adapted for Jetpack Compose from the [UI Skills color guide](https://www.ui-skills.com/skills/raphaelsalaja/color).

- Start with an existing Daydrift screen and its current hierarchy. Keep large surfaces quiet and spend the accent on selection, focus, and primary actions. Treat each skin's illustrations as small details.
- Reuse the role tokens in `ui/theme/Color.kt` and `ui/theme/StyleSkin.kt`. Tune light and dark palettes separately; in dark mode use a slightly lighter raised surface, not a colored glow.
- Keep list, tag, shift, and leave choices intact. Blend decorative fills over the page rather than changing stored colors or making meaning depend on color alone. Preserve the dedicated dark Lavender focused-task highlight.
- Check text against its actual background after alpha compositing (at least 4.5:1 for ordinary text), and check meaningful icons or control outlines against adjacent colors (at least 3:1). Extend `StyleSkinTest` for the roles touched.
- Verify the affected Android entry point in light and dark mode when an emulator or phone is available. For calendar changes check the full month, selected-day week strip and legend/leave labels, not just the theme preview. Report clearly if visual verification wasn't possible.
