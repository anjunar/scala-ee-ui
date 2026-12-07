# XR-UI8: what live validation costs per change

| | |
|---|---|
| From | Scala EE UI, phase UI4, 2026-12-07 (`docs/ui4/report.md`, section 5) |
| To | Scala EE Validation: `scala-ee-validation-property` (`LiveValidation`) and the core's `internal.Interpolator` |
| Needed for | B-U5, the keystroke of a form with 50 fields (Scala EE UI 17.2; scalajs-ui 2.0, section 16) |
| Validation's revision | `393c8d5` (Phase V5), as published to the local repository and used by Scala EE UI's build |

Scala EE UI's forms keep one `LiveValidation` per form level and model instance, and every control shows
`violations(name)` of its member (UI4, D7). B-U5 types into a form of 50 `Property[String]` fields, each with
`@NotBlank` and `@Size(min = 2, max = 40)`: one `input` event on one field per keystroke, alternately emptying the field
and filling it again. 1.1.7, with its own validators, does the same DOM work per keystroke (five class writes and one
text write to empty a field, three and one to fill it), so the difference is script.

## Measurements

`u0/bench/tools/browser.mjs`, Chromium 153 and Firefox 161, the medians of six runs alternating in one session, pinned to
the P-cores. "Script" is the event alone, "with layout" adds the layout it causes. A and C are Scala EE UI's bench with
a patched copy of `LiveValidation.scala` linked in its place, made to measure what a change would bring; neither is a
proposal of code.

| Per keystroke | 1.1.7 | 2.0, Validation as it is | A: publish the affected fields only | C: A, and no gathering per change |
|---|---|---|---|---|
| Chromium, script | 11–12 µs | 112–116 µs | 41–42 µs | 25–28 µs |
| Chromium, with layout | 50–55 µs | 155–170 µs | 90 µs | 70–75 µs |
| Firefox, script | 20–21 µs | 225–245 µs | 80–96 µs | 51–64 µs |
| Firefox, with layout | 80 µs | 300–360 µs | 180–240 µs | 140–160 µs |

## 1. `publish` updates every field on every change

`changed` re-runs the changed property's constraints and its dependents', as 5.9 says, and then `publish()` gathers
every violation and calls `update(fv, fm, under(name, vs))` for **every** field that has been asked for; `under` filters
every violation by its first path node. A change therefore costs fields × violations: in Chromium's profiler 79 % of a
keystroke is `publish`, most of it the filter.

`changed` knows which fields a change can touch: at the root, the changed property and the properties with a
cross-property constraint that reads it; below a cascade, the root property the node hangs under. Publishing those only
is variant A.

## 2. `current` gathers every violation per change

Even then, every change walks every node and applies `FirstPerProperty` through a `HashSet` of paths, to set
`violations` and `isValid`: in variant A that is 34 % of the keystroke. Variant C keeps `isValid` by a walk that
allocates nothing and does not keep `violations` at all, which the forms do not read; it measures the floor and is not
a design. A design could count the failing properties per change, and derive `violations` only while someone observes
it.

## 3. Whole numbers take the `Float` path on Scala.js

`Interpolator.formatDefault` tests `case f: Float` before `Double`. On Scala.js every whole number a `Float` can hold
passes that test, so `@Size`'s `{min}` and `{max}`, `Int`s, are printed by `Shortest.float` with `BigDecimal`: 7 % of
variant C's keystroke. It is also a difference between the platforms, which 8.5 rules out: an `Int` that a `Float`
holds only approximately prints the `Float`'s shortest decimal.

| `@Size(min = 2, max = …)` rendered in English | JVM | Scala.js |
|---|---|---|
| 40 | size must be between 2 and 40 | size must be between 2 and 40 |
| 16777217 | … and 16777217 | … and 16777217 |
| 2147483520 | … and 2147483520 | … and **2147483500** |

(`FormSupport.default.render("{scalaee.validation.Size.message}", …)`, which interpolates through `Violations.render`,
on the JVM and on Node.js, 2026-12-07.) A whole number within ±2^53 printed as its digits would fix both.

## What is left

With 1 and 2 the keystroke is 2.3 times 1.1.7's in Chromium's script time, 1.4 times with layout; in Firefox 2.8 and
1.9. Of variant C's keystroke Validation is still about 40 %: `validateAffected` of one property with two constraints,
with its paths, violations and messages, against 1.1.7's two hand-written checks. Scala EE UI's own part is about a
quarter, which is about what all of 1.1.7's keystroke costs. Scala EE UI's owner set B-U5's keystroke ceiling to 3 times 1.1.7's, to be met once this request is in
(Q-UI12 (b), 2026-12-07).

## Answer

Applied in Validation on the owner's word of 2026-12-07, in Validation's `e85ce7a` (draft 0.16) and published to the
local repository: points 1 and 3 as asked, point 2 by keeping the list of every violation only from the first call of
`violations` on and `isValid` by a walk that allocates nothing. Validation's suites pass on the JVM and Node.js, with a
new check of every field against `validate` after each of 400 random steps and one of `Int` printing. B-U5 measured
again: a keystroke 1.8 times 1.1.7's in Chromium and 2.5 times in Firefox, within the ceiling of 3 (`docs/ui4/report.md`,
section 5.1).
