# UI completion

- Player cards follow actual board corners: red/green above, blue/yellow below, including rotated first-seat selections. Inactive corners remain empty. Wide windows (720dp or wider and at least 480dp high) and landscape use a dedicated board pane and scrollable controls; compact layouts scroll as needed.
- Seven scripted interactive practice exercises use the same pure rules and board renderer but never create a real match or call the normal RNG or persistence. The practice dialog is intentionally ephemeral.
- Results can be shared as text through the Android chooser, only on explicit user action. The app itself declares no network permissions; any receiving app controls subsequent transmission.
- Settings support system default, English, Bengali and Hindi. API 33+ uses platform per-app locale; older Android uses a configuration context and activity recreation.
- Dialog surfaces and dark text/control theme updated; existing theme preview, destination indicators, confetti, speed settings and token symbols retained.

Physical-device layout, TalkBack and locale recreation verification remain pending. No audio or network implementation changes.

## Startup and avatar completion

- Cold starts at the home screen display a short, skippable icon/name animation over the already initialized UI. It respects reduced motion, supported system animation settings and the selected speed. It does not delay save loading, reappear on configuration recreation or survive backgrounding.
- Each seat can select a default colour avatar or one of 12 original bundled SVG designs with a live preview. Presets are available completely offline and are independent of player colour. Rematches and saved slots retain the selections. Snapshot version 5 reads versions 1–4 with the original colour avatar as fallback. Arbitrary photo imports are not supported.
- Existing native adaptive icons, dialog themes, practice, sharing, corner panels and wide layout remain intact. Device visual and accessibility testing is still required.

Avatar pickers announce both the localized seat label and selected avatar name, including when a stored avatar is selected programmatically. The profile list uses the existing neutral person icon for automatic seat-colour avatars. The animated intro retains touch-to-dismiss but excludes the overlay itself from accessibility focus, leaving the labelled Skip button available to keyboard and screen-reader users. Physical-device TalkBack verification remains pending.

## Current UI

The December 2026 [UI overhaul](ui-overhaul.md) supersedes the earlier setup and appearance layout, while retaining the practice, startup, profile and accessibility functionality described above.

## Hybrid rendering

The optional High-quality GPU path is described in [libGDX integration](libgdx-integration.md). Existing practice and appearance previews retain native Canvas; the results dialog can use GPU particles without changing native trophy or result controls. Physical-device parity remains pending.
