---
name: compose-custom-ui
description: >
  Practical playbook for building and debugging custom, hand-drawn Compose UI —
  tree/graph views, connector lines, custom indicators, anything beyond stock
  Material components. Grew out of a real multi-hour debugging session in this
  repo (nested task-tree connector lines) where the naive approaches failed
  repeatedly for specific, identifiable reasons. Use this whenever you're about
  to draw custom geometry (lines, connectors, indicators, custom indentation)
  in a Compose screen, or whenever a "simple" visual layout change isn't
  rendering the way the code implies it should.
---

# Compose custom UI: building and debugging it without going in circles

This skill exists because a real task (rendering parent/child connector lines in
a nested task-tree editor) burned many iterations on visually-plausible but wrong
fixes before landing on the right one. The failure pattern is general — it will
recur for any "draw custom geometry relative to laid-out content" problem. Read
this before writing that kind of code, not after it's already broken.

## The core lesson

**When a custom-drawn visual element isn't appearing/positioned as the code
implies, the bug is almost never in the drawing color/width/coordinates you're
staring at — it's in one of three specific places.** Check them in this order
before changing any numbers:

1. **Modifier chain order** — did a `padding`/`offset` get placed *inside* a
   `size`/`width`/`height` in the chain, so it's silently absorbed instead of
   shifting position?
2. **Does the "decoration" affect layout, or does layout affect the "decoration"?**
   — if you used `fillMaxHeight()`/`fillMaxWidth()` inside a layout-affecting
   modifier chain (not `drawBehind`/`drawWithContent`), the decoration can
   itself blow up the size of the row/column it's supposed to just paint over.
3. **Is position sourced from a measurement that can go stale?** — anything
   built on `onGloballyPositioned` + `remember(someKey)` state is only as fresh
   as the last time that specific composable's layout position *changed*.
   Compose does not re-fire the callback just because a sibling recomposed.

Work through these three before touching visual constants. In the real session
that produced this skill, all three actually occurred, at different points:

### 1. Modifier order absorbed the padding

```kotlin
// WRONG — padding is applied AFTER size fixes the box's dimensions, so it just
// shrinks the inner content instead of shifting the box's position.
Box(
    Modifier
        .size(iconSize)          // size locked in here
        .align(Alignment.CenterEnd)
        .padding(end = depthOffset),  // has no effect on final screen position
)

// RIGHT — padding is OUTSIDE size, so it pushes the whole (still-fixed-size) box.
Box(
    Modifier
        .align(Alignment.CenterEnd)
        .padding(end = depthOffset)  // shifts position
        .size(iconSize)              // size fixed after the shift
)
```

Modifiers wrap left-to-right, outer-to-inner. A modifier placed *before*
`size()`/`width()`/`height()` in the chain operates on the outer box (can move/
resize it as seen by its parent). A modifier placed *after* operates inside an
already-fixed box (can only affect content within that fixed area). This is
the single most common cause of "I set padding/offset and nothing visibly moved."

**How to confirm:** if changing a padding/offset value produces literally zero
visible change even at 10x the value, suspect chain order before anything else.

### 2. Decoration modifiers must not participate in layout

If you're drawing connector lines / guides / backgrounds that should be purely
visual, don't build them out of `Box(Modifier.fillMaxHeight().background(...))`
placed as a sibling inside a `Row`/`Column` — that Box is a real layout
participant. If its "natural" height/width resolves against the wrong container
(e.g. the remaining space in a scrollable-turned-non-scrollable list), it can
balloon the row it's inside to fill the whole screen, silently. In the session
this turned four ~80dp rows into three ~500dp rows spread across the entire
window — the connector lines were "gone" only because everything scaled up
around them.

**Fix: use `Modifier.drawBehind { ... }` (or `drawWithContent`) for anything
that's purely visual.** `drawBehind` draws using the *already-resolved* size of
the composable it's attached to, and cannot itself influence layout/measurement.
This makes an entire class of bugs (decoration changing size, decoration racing
layout) structurally impossible.

```kotlin
Box(
    Modifier
        .width(laneAreaWidth)
        .drawBehind {
            // size here is the box's actual measured size — always correct,
            // never causes a layout feedback loop.
            drawLine(color, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth)
        },
)
```

If a line needs to visually bridge the gap between two adjacent rows (e.g. a
tree trunk spanning multiple list items with their own vertical padding),
overdraw a fixed "bleed" amount past the row's own bounds in the `drawBehind`
call rather than trying to coordinate positions across rows. `drawBehind`
content isn't clipped to the exact next-pixel by default at these small bleed
scales, and every row runs the same deterministic logic, so segments always
meet.

### 3. Prefer deterministic geometry over measured positions

For anything whose true position is a **pure function of data you already
have** (list index, nesting depth, item order), compute the geometry from that
data directly. Do not reach for `onGloballyPositioned` + a `mutableStateMapOf`
of screen coordinates unless you truly cannot express the relationship any
other way (e.g. connecting to something in a totally different composable
subtree with no shared coordinate data).

Why: `remember(key) { mutableStateMapOf<...>() }` gets nuked and rebuilt every
time `key`'s identity changes (e.g. a new list instance from a StateFlow tick).
`onGloballyPositioned` only re-fires for a given node when *that node's* final
layout position changes — not on every recomposition. Combine those two facts
and you get entries that were correctly captured once, during an early
transient layout pass (e.g. before a window finished resizing), and then never
updated again — because in the *next* map's lifetime, that row's position
happened not to change, so the callback simply never fired again. The result
looks exactly like "sometimes works, sometimes shows garbage at (0,0)" and is
very hard to diagnose by staring at the drawing code, because the drawing code
is correct — the input data is stale.

In the tree-connector case, every needed value (which lane a row's icon sits
in, whether a trunk line should run through a given row, where a row's own
branch elbow points) was fully determined by `(row.depth, row.index)` in the
already-available list. Zero pixel measurement was actually required. The
final, correct implementation computed all of it with a single pure function
over `List<Row>` — no `Canvas`, no `onGloballyPositioned`, no state map.

```kotlin
// Deterministic: purely a function of (index, depth) already known from data.
private fun buildConnectorMap(rows: List<Row>): Map<Int, Map<Int, Segment>> {
    // For each row with depth > 0, its parent is the *next* row (by index)
    // whose depth is exactly one less. This works because depth is computed
    // by real tree recursion — trust it instead of re-deriving via pixels.
    ...
}
```

**Rule of thumb:** if you catch yourself writing `onGloballyPositioned` for
something whose relationship to its neighbors is already expressible via list
index/depth/order, stop — there's a pure-function version, and it will not
have a staleness class of bug at all.

## Debugging method that actually worked (use this before more code changes)

When a custom visual doesn't look right and you're not sure why:

1. **Get a real screenshot loop working first**, before making more code
   changes. Guessing from the code without seeing the render wastes many
   iterations — in this session, several "fixes" were shipped and described as
   done before ever looking at a screenshot, and were wrong.
2. **When the screenshot is still wrong after a plausible-looking fix, stop
   guessing and instrument.** Two things that worked:
   - Print the actual computed values (`println` reaching stdout/log file) for
     the specific geometry you're drawing — endpoints, offsets, depths — for
     the specific rows that look wrong. Comparing printed numbers against what
     you *expect* narrows the bug to a specific line of math almost instantly.
   - Give each independently-drawn segment a distinct debug color (e.g. pure
     `Color.Red` vs `Color.Green`) temporarily. This turns "the tree looks
     wrong" into "segment B specifically is going to x=0", which is a
     concrete, checkable claim instead of a vibe.
3. **Don't keep changing constants (padding values, dp amounts) hoping the
   geometry "settles."** If a value change produces zero visible effect, that
   is itself the signal — it means the value isn't the thing controlling what
   you're looking at (see modifier-order and layout-participation issues
   above). Chasing constants when the *structure* is wrong just burns cycles.
4. **When a fix works, remove the debug instrumentation deliberately** (colors,
   printlns) — don't leave it half-cleaned-up in what you report as final.

## When the user says "this is too complex, find a simpler way"

That is real signal, not just impatience — take it as a design instruction, not
a request to try harder at the same design:

- Ask: does this visual actually need continuous multi-row connector geometry,
  or would per-row-local decoration (indentation + a short elbow confined to
  that row's own bounds, no cross-row coordination at all) satisfy the request?
  Most tree/list UIs (VS Code's file explorer, Android Studio's project tree)
  get away with far less than a fully continuous trunk line.
- If continuous cross-row lines really are wanted (as they were in this
  session, after clarifying with the user), the answer is still "no
  measurement" — use the deterministic index/depth approach in `drawBehind`,
  not a library. There generally isn't a solid off-the-shelf tree-view library
  for Compose Multiplatform that fits custom app styling; recommend simplifying
  the design over reaching for a dependency unless one genuinely fits.
- State the simpler option and what it gives up, and let the user pick —
  don't unilaterally downscope a feature they asked for without checking.

## Quick checklist before shipping custom-drawn Compose UI

- [ ] Any `padding`/`offset`/`align` meant to move something is placed *before*
      `size`/`width`/`height` in that modifier chain (or use `.offset()` which
      is placement-only regardless of position in the chain).
- [ ] Anything purely visual (lines, guides, backgrounds that shouldn't affect
      layout) is drawn with `drawBehind`/`drawWithContent`, not built from
      layout-participating `Box`es with `fillMaxHeight`/`fillMaxWidth`.
- [ ] Geometry that's a pure function of already-known data (index, depth,
      order) is computed directly — no `onGloballyPositioned` state map unless
      genuinely unavoidable.
- [ ] Verified against an actual screenshot, not just "the code looks right."
- [ ] Debug instrumentation (debug colors, printlns) removed from the final diff.
