# Phase UI4: forms and validation

| | |
|---|---|
| Status | Done, 2026-12-07. Product code, not a spike. Committed locally; nothing is pushed or published |
| Exit (ARCHITECTURE 22.1) | As 2.0's U2 and U3: the forms' suites, a misspelt field does not compile, `ui.forms.validators` and `scala-reflect` are gone, the pilot's four guards are gone, B-U5 |
| Code | `forms/` (new), `browser-forms/`, `browser-tests/` (the form fixture), `browser-bench/` (B-U5's form); the build in `build.sbt` |
| Working note | `docs/ui4/plan.md` holds every decision (D1 to D16) and every finding (F1 to F7) in full; this report sums them up |
| Answer | Every exit criterion holds. The forms' suites pass on the JVM, Node.js, Chromium and Firefox; a misspelt field does not compile; `ui.forms.validators`, scala-reflect and the guards are gone. B-U5's mount is faster than 1.1.7's, but a keystroke costs 10 times 1.1.7's script time in Chromium, 3 times with layout. The cause is in Validation: `LiveValidation` publishes every field on every change (F5). With that and one more change there (XR-UI8, `docs/ui4/xr-ui8.md`) a keystroke is 2.3 times 1.1.7's, 1.4 times with layout, measured with a patched copy; 1.25 needs more than XR-UI8 asks. The owner set the keystroke's ceiling with Q-UI12 (b): 3 times 1.1.7's after XR-UI8. The owner had XR-UI8 applied in Validation the same day (its `e85ce7a`); measured again, a keystroke costs 1.8 times 1.1.7's in Chromium and 2.5 times in Firefox, 1.25 and 1.75 with layout, and B-U5 is met (section 5.1). On the way a difference between the platforms turned up in Validation, an `Int` that a `Float` holds only approximately printed differently on Scala.js (F6), and XR-UI8 removed it too |

## 1. What was built

| Module | Main code (lines, files) | From | What it is |
|---|---|---|---|
| `scala-ee-ui-forms` (new) | 932, 13; JVM and Scala.js | 1.1.7's form session, rebuilt (2.0, sections 6 to 8) | `Control`, `FieldControl`, `ListControl`, `Formular`, `FormController`, `Editable`, `FieldBinding`, `Converter`, `Check`, `ServerViolation`, `FormSupport`, `ListBinding`, `FormBinding`: the form session with no type of a toolkit (D1) |
| `scala-ee-ui-browser-forms` | 2,939, 22 (was 4,260, 81) | UI2's port of 1.1.7 | `Form`, `SubForm`, `ArrayForm`, `FieldSet`, the inputs, `ComboBox`, `ImageCropper`, `InputContainer` and the DSL, on the neutral module |
| deleted | 913, 49 | `ui.forms.validators` | 25 annotations, their validators, `ValidatorFactory`, `ValidationI18n`; replaced by Scala EE Validation |

scala-reflect 1.1.5 is no longer in the build: models are described by Reflection's sbt plug-in, in the module that
declares them (`reflectionScope := ReflectionScope.Annotated` and `@reflect` on the model). A form takes a
`TypeToken[M]` where it is written.

## 2. Checks

| Check | Result |
|---|---|
| `forms/Test/testFull`, `formsJS/Test/testFull` | 10 tests in 2 suites on the JVM and on Node.js, 0 failed: the converters, and a form on the headless backend (bindings by name and by path, live validation, server violations, a binding failure that throws on the JVM, asynchronous checks on the manual dispatcher) |
| `browser-formsJS/Test/testFull` | 48 tests in 8 suites, 0 failed (was 47 in 9; the validators' suite of 9 went with them) |
| A misspelt field | `FormBindingSpec`: `form(new Account()) { input(_.mail) {} }` does not compile, and the same block with `_.email` does (`typeCheckErrors`) |
| `ui.forms.validators`, scala-reflect | no source, build file or import names them, outside `u0/` and the spike `spikes/s1-cursor`, which are throwaway code of UI0 |
| The four guards | none left in the forms (F4) |
| Playwright, `npm/browser-tests`, Chromium | 38 of 38, among them the two hydration tests of the forms, now with typed fields |
| Playwright, Firefox | 38 of 38, in the installed Firefox (161) through Playwright's BiDi channel, `EMBER_FIREFOX_CHANNEL=moz-firefox` (F2) |
| B-U5 | met: the mount 0.85 to 0.95 of 1.1.7's (ceiling 1.25), a keystroke 1.8 to 2.5 times (ceiling 3, Q-UI12) after XR-UI8 (section 5.1) |

## 3. The DSL

A field names its member with a typed selector, as 2.0 decided (2.0, 7.2 **[D]**), and the name is the member's:

```scala
form(person) {
  input(_.name) {}
  input(_.age) {}                  // Property[Int]: Converter[Int, String] is found here
  subForm(_.address) {
    input(_.street) {}
  }
  arrayForm(_.links) {             // a sub-form per element
    input(_.url) {}
  }
  comboBox(_.owner) { items = members }
}
```

* **The selector takes the holder** (D4): `inline def input[M, V](using Formular[M])(inline selector: M =>
  ReadOnlyProperty[V])(body)(using AbstractComponent, Converter[V, String])`. `M` comes from the form in scope, `V` from
  the selector, so the converter is found where the field is written and a missing one is a compile error. Property's
  macro turns the selector into a `PropertyPath` at compile time; a member that does not exist does not compile.
* **By name stays, as identity** (D5): `input("name")` is for generated forms and pairs only with a holder of the
  control's own type. A `Property[Int]` named by `input("age")` is a binding failure whose message names the typed
  selector as the way.
* **Converters** (D6): `Converter[M, C]` with givens for the numbers, `BigInt`, `BigDecimal`, `java.time`'s dates and
  times and `Option` of each. Text that is no value shows the converter's message, makes the control invalid and leaves
  the model alone; the user's text stays as typed.
* **A typed DSL function has no default block** (D12): `input(_.name) {}`, as 2.0's examples write it.

## 4. Validation and messages

* **`FormSupport`** (D3) is found in the tree: a resolver, a validator and Validation's catalogues. A tree without one
  uses a default with a validator over Property's values. UI5's container will put its own there.
* **One `LiveValidation` per form level and model instance** (D7). A control shows the violations of its own member;
  deeper ones belong to the sub-form that shows them.
* **Messages are one derived value** (D8): the server's violations, then, while the control is dirty or `validate()`
  forced it, and while it is editable (D15), live validation's, the converter's and the checks'. Nothing outside writes
  them. `validate()` answers a `Boolean`. This is what removes the guard `renderingErrors`.
* **In the tree's locale** (D9): Validation renders its template for the locale with its catalogues, and the text goes
  through the tree's resolver as a literal, so an application's catalogue still translates a custom text. A change of
  the locale renders again; `FormValidationI18nSpec` switches between English and German.
* **Server violations** (D10): `ServerViolation(path, message, template, constraint, parameters)` replaces
  `ErrorResponse`, routed by names and indexes as before. A template the catalogues know is rendered in the tree's
  locale; one of 1.x's shape shows its text. They stay until the control's value changes.
* **Checks** (D11) replace a control's validators: `Check[V]` answers at once or with a `Future`; the next value makes
  an answer stale, and a failure goes to the tree's error handler.

One change is visible: Validation's built-in messages have Validation's wording ("must not be blank", "darf nicht leer
sein") where 1.1.7 had its own ("Must not be blank", "Dieses Feld darf nicht leer sein"), and an empty field shows one
message where 1.1.7 showed one per failing constraint (F3).

## 5. B-U5

U0's form on 2.0 (`browser-bench/…/FormBench.scala`): 50 `Property[String]` fields, each with Validation's `@NotBlank`
and `@Size(min = 2, max = 40)`, bound by name in `form(model) { inputContainer(…) { input("f00") {} } … }` as 1.1.7's
are, and validated live. U0's harness (`u0/bench/tools/browser.mjs`) measures both as it measured 1.1.7: a mount is the
call alone, then with the layout it causes; one keystroke is one `input` event, in rounds that empty every field and
fill it again. 1.1.7 (label 117) and 2.0 (label 20) ran alternately in one session, pinned to the P-cores (0xFFFF), six
runs each; Chromium 153, Firefox 161. U0's Firefox numbers for 1.1.7 (63 to 66 µs) came from an older Firefox and are not
compared.

| | 1.1.7 | 2.0 | Ratio | Ceiling 1.25 |
|---|---|---|---|---|
| Chromium, mount | 2.86–3.02 ms | 2.70–2.90 ms | 0.95 | met |
| Chromium, mount with layout | 4.51–4.76 ms | 4.31–4.54 ms | 0.96 | met |
| Firefox, mount | 6.44–7.12 ms | 5.38–5.82 ms | 0.83 | met |
| Firefox, mount with layout | 7.42–8.08 ms | 6.30–6.78 ms | 0.84 | met |
| Chromium, keystroke | 11–12 µs | 112–116 µs | 9.9 | **not met** |
| Chromium, keystroke with layout | 50–55 µs | 155–170 µs | 3.1 | **not met** |
| Firefox, keystroke | 20–21 µs | 225–245 µs | 11.5 | **not met** |
| Firefox, keystroke with layout | 80 µs | 300–360 µs | 4.1 | **not met** |

Both render the same DOM and write the same per keystroke: five class writes and one text write to empty a field, three
and one to fill it (counted with a `MutationObserver`). The empty field shows one message on 2.0, two on 1.1.7 (F3).
The difference is script, and Chromium's profiler (on the `fastLinkJS` build) puts it in one place: **79 % of a keystroke is
`LiveValidation.publish`**, Validation's code, which updates every field the form asked for on every change, so a
change costs fields × violations (F5).

To learn what a change there would bring, a patched copy of `LiveValidation.scala` was linked into the bench in place of
Validation's, measured in the same session, and deleted; Validation's repository was not touched:

| Per keystroke | 1.1.7 | 2.0 | A: publish only the fields a change touches | C: A, and no gathering of every violation |
|---|---|---|---|---|
| Chromium, script | 11–12 µs | 112–116 µs | 41–42 µs (3.6) | 25–28 µs (2.3) |
| Chromium, with layout | 50–55 µs | 155–170 µs | 90 µs (1.7) | 70–75 µs (1.4) |
| Firefox, script | 20–21 µs | 225–245 µs | 80–96 µs (4.3) | 51–64 µs (2.8) |
| Firefox, with layout | 80 µs | 300–360 µs | 180–240 µs (2.6) | 140–160 µs (1.9) |

In C's profile Validation is still about 40 % of a keystroke: `validateAffected` of one property with its paths,
violations and interpolated messages (7 % of it printing `@Size`'s `Int`s through `Float`'s shortest decimal, F6),
against 1.1.7's two hand-written checks. Scala EE UI's own part, the binding, the derived messages and the classes, is
about a quarter, about what all of 1.1.7's keystroke costs. So 1.25 is not reached by XR-UI8 alone; it would need
Validation to check one property about as fast as 1.1.7's validators do. The request to Validation is
`docs/ui4/xr-ui8.md`; the owner set the keystroke's ceiling with Q-UI12 (b): at most 3 times 1.1.7's after XR-UI8 (ARCHITECTURE 21.3, E-UI4).


### 5.1 After XR-UI8

The owner decided Q-UI12 as (b) and had XR-UI8 applied in Validation (its `e85ce7a`, published locally): a change
publishes only the fields it can change, the list of every violation is kept only once someone asks for it, and an
`Int` prints its digits on Scala.js. Validation's suites pass on the JVM and Node.js; this repository's suites and
Playwright (76 of 76 in Chromium and Firefox) pass against it unchanged. B-U5 again, alternating, pinned, six runs each;
the ratios are those of the medians:

| | 1.1.7 | 2.0 | Ratio | Ceiling | |
|---|---|---|---|---|---|
| Chromium, mount | 2.98 ms | 2.80 ms | 0.94 | 1.25 | met |
| Chromium, mount with layout | 4.64 ms | 4.41 ms | 0.95 | 1.25 | met |
| Firefox, mount | 6.58 ms | 5.57 ms | 0.85 | 1.25 | met |
| Firefox, mount with layout | 7.57 ms | 6.59 ms | 0.87 | 1.25 | met |
| Chromium, keystroke | 11.5 µs | 21 µs | 1.83 | 3 | met |
| Chromium, keystroke with layout | 50 µs | 62.5 µs | 1.25 | 3 | met |
| Firefox, keystroke | 20 µs | 49.5 µs | 2.48 | 3 | met |
| Firefox, keystroke with layout | 80 µs | 140 µs | 1.75 | 3 | met |

The keystroke is faster than variant C of section 5 because the formatter no longer takes the `Float` path.
## 6. Findings

* **F1.** Reflection describes public classes only (Refl. 7.4). The tests' models were `private`, and the form's model
  check said so in one message that names the plug-in's settings.
* **F2.** Playwright's own Firefox build does not start from this session (`spawn UNKNOWN`). The installed Firefox does,
  through Playwright's BiDi channel, which the suite and the bench select with `EMBER_FIREFOX_CHANNEL=moz-firefox`, as
  earlier phases did.
* **F3.** `LiveValidation` reports the first violation per property, Validation's default. 1.1.7 showed every failing
  validator's message.
* **F4.** Of 2.0's four guard flags, three were in this project's forms and are gone; the fourth, `MediaCodec.syncing`,
  is in 1.1.7's JSON bridge, which belongs to the mapper (Q-U6) and is not carried over here.
* **F5.** `LiveValidation.publish` updates every field on every change and gathers every violation to do so: a
  keystroke costs fields × violations. It is Validation's code; XR-UI8 asks for the change.
* **F6.** Validation's `Interpolator` tests `Float` before `Double`, and on Scala.js every whole number a `Float` can
  hold passes, so an `Int` parameter goes through `Shortest.float` with `BigDecimal`. That costs time, and it prints
  differently from the JVM where the `Float` is approximate: `@Size(max = 2147483520)` reads "2147483500" on Node.js
  and "2147483520" on the JVM. Part of XR-UI8.
* **F7.** The DOM work per keystroke is the same as 1.1.7's, and the UI's own script is about as fast as all of 1.1.7's
  keystroke; there is nothing in this repository that B-U5 asks to change.
* **XR-UI7 (Validation, optional).** A public interpolation of a template with parameters for a locale. A server
  violation with a template is rendered through a `Violation` made for the purpose, with no constraint.
* **XR-UI8 (Validation, needed for B-U5).** `docs/ui4/xr-ui8.md`: publish only the fields a change touches, keep
  `violations` and `isValid` without gathering every violation per change, and print whole numbers as their digits on
  Scala.js too.

## 7. How to repeat

```powershell
sbt --server "forms/Test/testFull; formsJS/Test/testFull; browser-formsJS/Test/testFull; browser-testsJS/fastLinkJS"
```

```powershell
cd npm/browser-tests; $env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'; npx playwright test --project=chromium --project=firefox
```

B-U5: `sbt --server "browser-benchJS/fullLinkJS"`, then in `u0/bench`, in a PowerShell pinned to the P-cores, 1.1.7 and
2.0 alternately:

```powershell
[System.Diagnostics.Process]::GetCurrentProcess().ProcessorAffinity = [IntPtr]0xFFFF; $env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'; foreach ($label in '117', '20', '117', '20') { node tools/browser.mjs ../scalajs-ui-1.1.7 $label --only form --browsers chromium,firefox }
```

## 8. Next

**UI5**, CDI and REST: the container in the tree puts its validator and resolver where the
forms look for them (D3), and the JAX-RS proxy client gets its form sessions (2.0, section 9).
