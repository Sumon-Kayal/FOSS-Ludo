# UI completion

- Player cards follow actual board corners: red/green above, blue/yellow below, including rotated first-seat selections. Inactive corners remain empty. Wide windows (720dp or wider and at least 480dp high) and landscape use a dedicated board pane and scrollable controls; compact layouts scroll as needed.
- Seven scripted interactive practice exercises use the same pure rules and board renderer but never create a real match or call the normal RNG or persistence. The practice dialog is intentionally ephemeral.
- Results can be shared as text through the Android chooser, only on explicit user action. The app itself declares no network permissions; any receiving app controls subsequent transmission.
- Settings support system default, English, Bengali and Hindi. API 33+ uses platform per-app locale; older Android uses a configuration context and activity recreation.
- Dialog surfaces and dark text/control theme updated; existing theme preview, destination indicators, confetti, speed settings and token symbols retained.

Physical-device layout, TalkBack and locale recreation verification remain pending. No audio or network implementation changes.
