# E-UI4 — The owner's decisions of 2026-12-07

Kind: record. The owner writes German; his words are quoted as written.

## 1. The question put to him

Through the project's coordinator, after draft 0.1, in German: the most urgent question is Q-UI1, whether scalajs-ui
2.0 becomes the browser module of scala-ee-ui so that U1 to U7 are its browser track (recommended: yes); each of the
other ten has a recommendation, for example one repository `scala-ee-ui`, scala-jfx absorbed into it, and 1.0 with the
browser, SSR and JavaFX and with Android and iOS as experimental. It closed with: "Gilt alles wie empfohlen?"

## 2. His answers

> Alles okay. scalajs-ui und scala-jfx werden aber eine komplette neuimplementation oder?

A few minutes later:

> Mach mal bitte nur scala-ee-ui vorantreiben und das wir für scala-ee-ui den jaxrs proxy client haben

## 3. How this project reads them

* **Q-UI1 to Q-UI11 are decided as recommended**, each with the condition its recommendation carries (21.3): Q-UI1
  holds if the spike S2 passes; Q-UI3 is C if S1 passes and B′ if not; Q-UI6 and Q-UI8 are settled by the reports of S3
  and S4.
* "Alles okay" answers the question that was put, about the recommendations. It is not read as an approval of every
  proposal of the draft; the decision records that no question names stay *Proposed* (section 20).
* **His question about a reimplementation** is answered in the document (section 19, at its head) and in the thread:
  no, a new common kernel replaces the two old ones, scalajs-ui's cursors are rebuilt into hosts, and everything above
  the kernel is carried over and adapted. If he wants a reimplementation instead, that is a new question.
* **"Nur scala-ee-ui vorantreiben"** is read as: this project goes first, and UI0 starts at once instead of on
  2026-12-08 (22.5). The JAX-RS proxy client he names is built in Scala EE JAX-RS's own thread; for this project it is
  the client that `scala-ee-ui-rest` stands on (11.4, XR-U5).

## 4. Q-U11, the ceiling of a form page's bundle (2026-12-07, later)

U0's second part measured B-U1b (E-UI8): U0's form page with Validation and the mapper adds 238.5 KiB gzip to a page
without a form, minified by Vite. The proposal put to him through the coordinator was 1.1 times that, about 262 KiB, as
a guard against growth. His answer, in his words:

> nein sie kann doppelt so groß sein

How this project reads it: **B-U1b's ceiling is twice U0's number, 477 KiB gzip**, measured as U0 measures it: what U0's
form page with validator and mapper (`u0/family`, page `mapper`) adds to its page without a form, after Vite's
minification (`tools/sizes.mjs`). The ceiling is on that program, so a later core is compared on the same page; how a
page with more models grows is not part of it. Q-U11 is decided; it is 2.0's question, and recording it in 2.0's own
document is a step in scalajs-ui's repository on his word.

## 5. Q-UI12, B-U5's keystroke (2026-12-07, after UI4)

Put to him through the coordinator: a keystroke in the 50-field form costs 10 to 12 times 1.1.7's, because Validation
publishes every field on every change; with a change in Validation about 2.3 times. The recommendation: the mount keeps
1.25, the keystroke after Validation's change at most 3 times (about 60 µs). His answer, verbatim:

> ja ist in ordnung, kannst du mir nochmal genauer sagen, was validation genau macht, damit wir auf das 10 fache kommen?

How this project reads it: **Q-UI12 is decided as (b)**. B-U5's mount keeps 2.0's ceiling of 1.25; its keystroke, script
and with layout, in Chromium and Firefox, may cost at most 3 times 1.1.7's, as the ratio of the medians of runs
alternating in one session, measured after Validation has answered XR-UI8, which goes to Validation
(`docs/ui4/xr-ui8.md`).
