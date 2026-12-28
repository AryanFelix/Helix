# Helix everyday design

The user-supplied WHOOP mobile aesthetic is the visual brief. Helix keeps its original H monogram, existing navigation and verified metric definitions. This is a native Jetpack Compose implementation.

| Role | Token |
|---|---|
| Canvas and navigation | #0A0C0E |
| Overview backdrop | #283339 fading into the canvas |
| Card | #161A1E, 16 dp corners, 8% white hairline |
| Action | #00F19F, dark text |
| Sleep | #7BA1BB |
| Movement | #37B3FF |
| HRV | #00F19F |
| Active energy | #FFBB55 |
| Primary text | White |
| Secondary text | #A0ADBF, adjusted for readable contrast |
| Layout | 16 dp side margins, 12 dp group gaps, 24 dp section gaps |

Use Inter for words, section labels and controls. Use Barlow Condensed for readings, with tabular numerals. Both are bundled under SIL OFL 1.1. Proxima Nova and DIN Pro were not supplied with reuse rights. Hero readings are 56 sp with a smaller treatment at large font settings. Section labels are uppercase and tracked. Body explanations use sentence case.

Keep charts tied to their metric colour. Show scales, missing days and date inspection. Domain limits apply to axes, including SpO2 at 100%. Animate selection and expansion through standard Compose animation, respecting system motion settings. The native launcher and monochrome icon use one simple helix H.

Recovery, strain and sleep-performance percentages in the WHOOP reference require calculations Helix does not have. Do not imitate those gauges with fabricated scores or target rings. A real duration, provider reading or daily total remains the main content. Personal middle-range comparisons are descriptive, with educational guidance. No universal good/bad cutoff is inferred from another person's HRV or from a recovery-score colour scheme.

Diagnostics belongs to the same product. Group useful actions first and disclose detailed technical results on demand. Reference access and source licences are recorded in design/WHOOP-REVIEW.md. Only synthetic records may appear in committed previews.

## Live-first refinement · 2.6

Live heart rate is the first signal after the masthead, with text state and a connect/disconnect action. Horizon keeps its time-aware sleep/movement focus below it. Metric detail leads with a value/date/age and dated chart, then compact average/reference and week rows. Keep technical windows/stages and calculation/habit explanations behind labelled disclosures. Preserve visible import freshness separately. Use familiar language and the same 16 dp grid; values align to the trailing edge and enlarged text can wrap. Week mini-plots stay readable; month views open the full chart.

One 900 ms brand moment uses eased draw-layer movement and a brief fade into already composed content. Remove routine card-size and background transitions that add layout work. Disabled system animations skip the sequence. The mark is reduced within the adaptive icon. Frame-rate quality still needs release-profile phone evidence. See the native review and synthetic previews.

## Activities destination · 2.7

Four navigation destinations: Home, Activities, Trends, Diagnostics. Home keeps live HR first and four compact quick starts below it; recent and suggested types are distinguished. Activities puts recording and provider-labelled daily energy before Recent/Automatic/Supported views. Keep source, save/sharing status and error actions visible; methods and connection details use disclosure. No fake calorie gauge, unsupported strap-mode catalogue, exertion score or definitive automatic-detection claim. See design/UI-REVIEW-2.7.md.
