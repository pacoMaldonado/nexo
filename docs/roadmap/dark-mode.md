# Dark mode (planned)

Nexo's redesign (Material 3 Expressive, "option C") ships light only. Dark mode is planned for a later version and is
designed into the palette system so it needs no new tokens.

## What already supports it

- Every screen reads colour roles from `com.maldolabs.nexo.design.NexoColors` (Material 3 roles plus Nexo's own:
  task states, editor chrome, desk, selection). No screen writes hex values once the migration is done.
- A palette is ten key colours (`PaletteKeys`). Tones are generated in OKLCH (`ColorMath.tone`), so a dark scheme is
  the same keys at other lightness values; "on" colours are contrast checked (`ColorMath.readable`).

## Plan

1. `NexoColors.dark(keys)`: surfaces at lightness 0.14–0.24 with a little of the primary's chroma, primary at 0.80,
   containers at 0.30, on-colours at 0.90; task states at 0.78 with containers at 0.28.
2. A `theme` preference: Light, Dark or Follow the system (HarmonyOS has a scheduled dark mode). `FolioTheme` picks
   `from` or `dark` and Material's `darkColorScheme`.
3. Custom palettes keep their ten keys; the dark tones are derived, never edited separately.
4. Pages stay as they are: paper colour, templates and ink are content, not theme. The desk around the page darkens.
   An optional "dim white paper" setting can be added later, drawn as an overlay, without changing notes.
5. Check every screen in both themes with the device tests; add screenshot checks for the library, editor and reader.

## Out of scope

- Inverting ink or paper colours.
- A separate dark palette editor.
