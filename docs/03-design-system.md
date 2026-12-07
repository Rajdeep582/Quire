# 03 — Design System

Status: **Draft — awaiting owner approval** · Date: 2026-12-08 · Product: **Quire**
Roles: UI/UX Design Architect (lead), Android Architect, Performance Engineer, QA.
Code: `core/designsystem` (tokens + components), `catalog` (debug-only showcase app). Screenshots: `docs/screenshots/`.

## 1. Brand principles

| Principle | Means in practice |
|---|---|
| **Paper, not glass** | Matte tone surfaces, no gradients, no glow, no heavy shadows. Elevation = tone step. |
| **Ink on paper** | Monochrome UI. Primary actions are *inverse* (light-on-dark / dark-on-light), not coloured. One accent for selection, today, links, focus, "now". |
| **Editorial calm** | Serif (Newsreader) for titles and reading; grotesk (Inter) for everything operational. |
| **Meaning never by colour alone** | Priority = bars + label; overdue = clock icon + colour; selected chip = fill + check. |
| **Quiet motion** | Short, eased, purposeful. Removed entirely when the system says so. |

## 2. Colour

Neutrals are warm-grey (slight yellow undertone) so dark mode reads as ink, light mode as paper.

| Token | Dark | Light | Use |
|---|---|---|---|
| background | `#0E0E0D` | `#FBFAF7` | Screen base (near-black, not `#000`) |
| surface1 | `#161615` | `#F4F2EE` | Cards, sheets, fields |
| surface2 | `#1D1D1B` | `#ECEAE5` | Secondary buttons, segmented track |
| surface3 | `#252523` | `#E3E0DA` | Selected pills, skeletons |
| outline | `#2E2D2A` | `#E2DED7` | Dividers (decorative) |
| outlineStrong | `#6B6963` | `#8F8B83` | Input borders, unchecked rings (≥3:1) |
| textPrimary | `#ECEAE4` | `#1B1A18` | Body, titles |
| textSecondary | `#B3B0A8` | `#55524C` | Supporting text |
| textTertiary | `#959289` | `#66635C` | Meta, timestamps |
| textDisabled | `#5E5C57` | `#A9A59E` | Disabled only (WCAG-exempt) |
| accent (Ink, default) | `#8FA9CF` | `#3D5A84` | Selection, today, focus, links, now-line |
| priority1 / overdue / danger | `#D88A7C` | `#A64B3C` | Clay |
| priority2 / warning | `#D2AE6C` | `#86621C` | Ochre |
| priority3 | `#93A3B8` | `#53637A` | Slate |
| success | `#8FB38F` | `#4B7350` | Sage |
| paper / paperText | `#1B1916` / `#E7E0D3` | `#F6F1E7` / `#2A2520` | Diary page only |

**Accent options** (Settings › Appearance; default Ink): Ink `#8FA9CF`/`#3D5A84`, Sage `#93AE95`/`#4D6B52`, Stone `#C2AE90`/`#7A6448`.
**Dynamic colour:** off by default; if user opts in, only the accent is replaced — neutrals never change.

### Contrast (WCAG AA, computed)
| Pair | Min | Dark | Light |
|---|---|---|---|
| textPrimary | 4.5:1 | 16.05 | 16.66 |
| textPrimary on surface3 | 4.5:1 | 12.76 | 13.20 |
| textSecondary | 4.5:1 | 8.91 | 7.46 |
| textTertiary | 4.5:1 | 6.21 | 5.74 |
| textTertiary on surface3 | 4.5:1 | 4.94 | 4.55 |
| accent (text/links) | 4.5:1 | 8.04 | 6.72 |
| priority1 / overdue | 4.5:1 | 7.22 | 5.45 |
| priority2 / warning | 4.5:1 | 9.21 | 5.33 |
| priority3 | 4.5:1 | 7.52 | 5.86 |
| success | 4.5:1 | 8.29 | 5.20 |
| outlineStrong (input borders) | 3.0:1 | 3.52 | 3.25 |
| Primary button text (bg on textPrimary) | 4.5:1 | 16.05 | 16.66 |
| paperText on paper | 4.5:1 | 13.36 | 13.48 |
| paperTextSecondary on paper | 4.5:1 | 6.70 | 5.31 |

## 3. Typography

Bundled, subset (Latin + Latin Ext-A + punctuation + ₹), variable where available. All SIL OFL 1.1 (licences in `core/designsystem/src/main/assets/licences/`). No runtime font downloads.

| Role | Family | Size / line | Weight | Tracking |
|---|---|---|---|---|
| display | Newsreader | 40 / 46 | 400 | −1.5% |
| headlineLarge | Newsreader | 30 / 36 | 400 | −1% |
| headlineMedium | Newsreader | 24 / 30 | 500 | −0.5% |
| titleLarge | Inter | 20 / 26 | 600 | −1% |
| titleMedium | Inter | 16 / 22 | 600 | −0.5% |
| titleSmall | Inter | 14 / 20 | 600 | 0 |
| bodyLarge | Inter | 16 / 24 | 400 | 0 |
| bodyMedium | Inter | 14 / 20 | 400 | 0 |
| bodySmall | Inter | 12 / 16 | 400 | +0.5% |
| labelLarge / Medium / Small | Inter | 14/20 · 12/16 · 11/14 | 500 | 0 · +1% · +3% |
| overline | Inter | 11 / 14 | 600 | +8%, uppercase |
| reading | Newsreader | 17 / 28 | 400 | 0 |

Diary fonts: Classic serif = **EB Garamond**, Modern serif = **Newsreader**, Clean sans = **Inter**, Handwriting = **Caveat**, Typewriter = **Courier Prime**. Per-font size scale normalises optical size. Size 14–26 sp, line spacing 1.3–2.0.
Font scaling: layouts tested to 200%; no fixed-height text containers.

## 4. Space, shape, elevation

- **Grid:** 4 dp. Scale: 2 · 4 · 8 · 12 · 16 · 20 · 24 · 32 · 48. Screen padding 20 dp (compact), 32 dp (medium/expanded).
- **Radius:** 4 (xs) · 8 (buttons, fields) · 12 (cards, event cards) · 16 (large cards, capture button) · 24 (sheets, dialogs) · full (chips, pills).
- **Elevation:** Level0 background → Level3 surface3. No shadows except system-drawn sheet scrim.
- **Touch:** ≥ 48 dp for every interactive element (visual glyph may be smaller).
- **Adaptive:** compact < 600 dp single pane; medium 600–840 list-detail where useful (Tasks, Notes); expanded > 840 two panes + nav rail.

## 5. Iconography

**Lucide** (ISC licence), outlined, stroke **1.6** at 24 dp (lighter than stock to match the calm type). Converted to vector drawables by `scripts/lucide2vd.py` (kept in repo). Sizes: 20 (default), 16 (inline meta), 13–14 (dense meta), 24 (empty state). One set only; no Material icons.

## 6. Motion

| Token | Value | Use |
|---|---|---|
| instant | 90 ms | Pressed states |
| short | 150 ms | Exits, fades |
| medium | 240 ms | Colour/size changes, list item enter |
| long | 360 ms | Sheet expand, view switch |
| page | 420 ms | Shared-element (task row → detail, date cell → calendar), diary page turn |
| Standard easing | cubic(0.2, 0, 0, 1) | Most transitions |
| Decelerate | cubic(0.05, 0.7, 0.1, 1) | Entering |
| Accelerate | cubic(0.3, 0, 0.8, 0.15) | Exiting |
| Responsive spring | damping 0.78, stiffness medium-low | Check, toggles, indicators |

Patterns: completion = ring fades, fill grows, check stroke draws (spring) + `CONFIRM` haptic, title fades to tertiary + strike; list add/remove = fade + height (medium); reorder = lift 1.02 scale + `LONG_PRESS` haptic; tab switch = cross-fade 150 ms (no slide); diary entry open = fade-through on paper (no 3D page curl).
**Reduced motion:** when *Remove animations* is on, every spec becomes `snap()`; skeleton pulse becomes static.

## 7. Haptics

| Event | Constant |
|---|---|
| Complete task / subtask | `CONFIRM` |
| Reorder start | `LONG_PRESS` |
| Picker detents, slider steps | `CLOCK_TICK` |
| Invalid action | `REJECT` |
| Alarm dismiss | `CONFIRM` |

## 8. Components (implemented in `core/designsystem/component`)

States legend: D default · P pressed · F focused (2 dp accent ring) · X disabled · L loading · E error · S selected.

| Component | States | Notes |
|---|---|---|
| QuireButton (Primary/Secondary/Ghost/Destructive) | D P F X L | 48 dp; primary = inverse; pressed scale 0.98 |
| QuireIconButton | D P F X | 48 dp target, 20 dp glyph, content description required |
| QuickCaptureButton | D P F | Inverse 56 dp, optional label |
| QuireTextField | D F X E | Label above, accent border on focus, error message + semantics |
| QuireChip | D S X | Selected = inverse fill + check |
| QuireSwitch | D S X | Inverse track when on |
| QuireSegmentedControl | D S | Sliding indicator (spring) |
| PriorityBadge | — | 1–3 bars + label; P4 hidden |
| CompletionCheck | D S | Priority-tinted ring, animated check, haptic |
| TaskRow | D P S(done) | Meta: time (overdue icon), subtasks, repeat, reminder, list |
| EventCard | D P S(emphasised) | Colour rail, time, location, repeat |
| TimelineItem / NowIndicator | — | Unified stream of tasks + events |
| SectionHeader | D (collapsible) | Overline title, count, chevron |
| QuireCard | Level0–3 | Tone elevation |
| EmptyState / ErrorState (+offline) | — | One action max |
| SkeletonBlock / SkeletonTaskRow | L | Calm pulse, static when reduced motion |
| QuireBottomSheet / SheetSurface | — | 24 dp top radius, custom handle |
| QuireDialog / DialogSurface | — | Serif title, destructive variant |
| QuireSnackbar / Host | — | Inverse, Undo with icon |
| QuireNavBar / QuireTopBar | S | 5 destinations; large serif top bar |
| WeekStrip / MonthGrid / MonthHeader | S, today | Today = accent ring/text; selected = inverse |
| QuireTimeInput | — | M3 engine, Quire colours |
| PageSurface / JournalDateHeader / diaryTextStyle | — | Diary journal look |
| SettingRow | D P | Title, subtitle, icon, trailing control |

## 9. Verification

- Screenshot tests: `DesignSystemScreenshotTest` renders 7 catalog sections × dark/light (Roborazzi + Robolectric, native graphics). Run: `./gradlew :core:designsystem:recordRoborazziDebug`.
- Showcase app: `./gradlew :catalog:installDebug` (debug only, theme switch at top).
- Phase 8 consistency audit: no hard-coded colours/dp/sp outside `core/designsystem`.
