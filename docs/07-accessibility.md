# 07 — Accessibility

Target: WCAG 2.2 AA-equivalent for mobile · Date: 2026-12-08

| Area | Implementation | Status |
|---|---|---|
| Contrast | Design tokens verified ≥ 4.5:1 body / ≥ 3:1 large & UI (scripts/contrast.py, Phase 3) in light and dark | ✅ |
| Touch targets | `QuireSpacing.minTouch` 48 dp for icon buttons, rows, chips, checks | ✅ |
| Font scale | All text uses `sp` type scale; layouts are scrollable columns/lists; tested in design catalog at 200 % | ✅ (re-check on device) |
| TalkBack labels | Every icon button has a content description; colour swatches announce name + selected; event blocks announce title + time; task rows expose "Open task" / "Select" actions | ✅ |
| Order | Visual order = composition order; no custom traversal needed | ✅ |
| State announcements | Snackbars (undo) are announced by the system; switches/checks use semantic toggles | ✅ |
| Motion | Short fades/crossfades only; no parallax; respects system animator scale | ✅ |
| Colour alone | Priority uses bars + label; overdue uses section title + icon; sync state uses icon + text | ✅ |
| Diary | Fonts include a clean sans option and size/line-spacing sliders | ✅ |
| Alarm ring | Large buttons (Snooze / Dismiss), 72 sp time, works over lock screen | ✅ |
| Gestures | Every swipe action has a non-gesture alternative (detail screen, multi-select, buttons) | ✅ |

Manual checks for the owner (emulator → Settings › Accessibility): TalkBack on Home, Tasks, Task detail, Calendar month; Display size + Font size max.
