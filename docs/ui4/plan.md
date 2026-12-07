# Phase UI4: working plan

| | |
|---|---|
| Status | Done, 2026-12-07; B-U5 met after XR-UI8 was applied in Validation (ceiling 3 times 1.1.7's by Q-UI12 (b); report 5.1). A working note, not a report; `docs/ui4/report.md` is the report |
| Order | the owner, through the coordinator: drive scala-ee-ui, UI4 after UI3 ("weiter"). Local commits and `publishLocal` without asking; nothing is pushed |
| Exit (22.1) | As 2.0's U2 and U3: the forms' suites, a misspelt field does not compile, `ui.forms.validators` and `scala-reflect` are gone, the pilot's four guards are gone, B-U5 |

## Where the code comes from

`browser-forms` is 1.1.7's forms as UI2 left them: on Property's holders, bound by name through scala-reflect's
descriptors, validated by `ui.forms.validators` (25 annotations, their validators, `ValidatorFactory`,
`ValidationI18n`). 2.0's sections 6 to 8 (scalajs-ui, `architecture/2.0/ARCHITECTURE.md`, only read) say what replaces
them; 11.3 of this document moves the form session below the platforms. U0's prototype (`u0/family/forms`) showed the
shape: a `FormSupport` found in the tree, typed selectors turned into `PropertyPath`s, one `LiveValidation` per form.

| Before | After |
|---|---|
| `browser-forms`: `Control`, `Formular`, `FormController`, `Editable`, `ValueControl`, `ListBinding`, `FormBinding`, `ErrorResponse` | `scala-ee-ui-forms` (`forms/`, JVM and Scala.js), package `com.anjunar.scalaee.ui.forms`: `Control`, `FieldControl`, `ListControl`, `Formular`, `FormController`, `Editable`, `ListBinding`, `FormBinding`, `FieldBinding`, `Converter`, `Check`, `ServerViolation`, `FormSupport` |
| `browser-forms/…/validators/` (25 annotations and their machinery) | deleted; constraints are Scala EE Validation's |
| scala-reflect 1.1.5, `ReflectMacros.reflectWithAccessors[M]` | Reflection's plug-in where models are; Property's resolver; a `TypeToken[M]` per form |
| `input("name")` | `input(_.name)`, the path's last segment as the name; `input("name")` stays for generated forms |

## Decisions (each goes into the report)

* **D1. The form session is neutral.** `Control`, `Formular`, `FormController`, `Editable`, the bindings, the converters,
  the checks, the server's violations and the messages are in `scala-ee-ui-forms`, built for the JVM and Scala.js,
  with no type of a toolkit (5.1, 11.3). A platform's control mixes them into its component. The browser's controls,
  `Form`, `SubForm`, `ArrayForm`, `FieldSet` and the DSL stay in `scala-ee-ui-browser-forms`.
* **D2. A field control is the core's `ValueControl`.** `FieldControl[V]` is `Control[V]` with the core's
  `component.ValueControl[V]` (9.2, ADR-UI07): its holder is `value`, `bindValue` is the core's. The forms' own
  `ValueControl` of 1.x goes, so that one name means one contract.
* **D3. `FormSupport` is found in the tree.** It carries the resolver, the validator (or none) and Validation's message
  catalogues; `FormSupport.context.provide(…)` puts it on a root or a subtree (2.0, 6.2), a container will put its beans
  there (UI5). A tree without one uses `FormSupport.default`: one resolver and a validator over Property's values, built
  once.
* **D4. Typed selectors take the holder's type.** `inline def input[M, V](using Formular[M])(inline selector: M =>
  ReadOnlyProperty[V])(…)(using …, Converter[V, String])`: `V` comes from the selector's type, so the converter is
  found where the field is written, and a missing one is a compile error (2.0, 7.6). The selector becomes a
  `PropertyPath[M, V]` at compile time through Property's macro (2.0, 7.2). One member per field; a nested model is a
  `subForm`, a list an `arrayForm`.
* **D5. By name is identity.** `input("name")` resolves the member through the resolver's model and pairs it only with
  a holder of the control's own type (`FieldControl.valueToken`); any other pair is a binding failure that names the
  typed selector as the way. A control built by hand binds by its name the same way.
* **D6. A conversion that fails leaves the model alone.** The control's text that is no value of the model's type
  shows the converter's message and makes the control invalid (2.0, 7.3); the two directions are two listeners with
  `skipPending()`, so that a converted value never rewrites what the user is typing.
* **D7. One `LiveValidation` per form level and model instance** (2.0, 8.2), created when a control first binds to an
  instance, closed when the instance is replaced, the model becomes null or the form is disposed. A control shows the
  violations whose path is its own member; what lies deeper belongs to the sub-form that shows it.
* **D8. Messages are one derived value** (2.0, 8.3): the server's violations, then, while the control is dirty or forced,
  live validation's, the converter's and the checks'. `invalid` follows them; nothing outside writes them.
  `validate()` sets `forced` and answers from live validation and the controls (a `Boolean` now).
* **D9. A violation becomes a `RuntimeMessage` in the tree's locale** (2.0, 8.6): Validation's template is
  interpolated for the tree's locale with Validation's catalogues (`Violations.render`), and the text goes through the
  tree's resolver as a literal, so that an application's catalogue may still translate a custom text. A change of the
  locale renders again.
* **D10. Server violations** (2.0, 8.4): `ServerViolation(path, message, template, constraint, parameters)` replaces
  `ErrorResponse`, `setServerViolations` replaces `setErrorResponses` and routes by names and indexes as before. One of
  the old shape (`ServerViolation.of(message, path*)`) has no template and shows its message. A template whose keys
  the client's catalogues know is rendered in the tree's locale. A server violation stays until the control's value
  changes.
* **D11. Checks** (2.0, 8.5): `Control.checks: ListProperty[Check[V]]` replaces `validators`; a check answers at once or
  with a `Future`, which the next change of the value makes stale.

## Decisions made while building

* **D12. A typed DSL function has no default block.** Scala allows default arguments in one variant of an overload,
  and `input("name")` has them (`standalone`, the block). The typed variants are written with their block, as 2.0's
  examples write them: `input(_.name) {}`.
* **D13. A control's own server violations are set apart from routing.** `Control.showServerViolations` sets the
  control's own; `setServerViolations` is what a controller (`FieldSet`, `ArrayForm`, `SubForm`) overrides to route by
  path. Clearing and resetting call the former, so a routing override cannot swallow a clear.
* **D14. A field's type is optional.** `FieldControl.valueToken` is an `Option`: a control that no form binds by name,
  a table cell's combo box, need not know its value's type (`ComboBox.unbound`); binding such a control by name is a
  binding failure. `FieldBinding.ByName` carries no type of its own; the control's is the one that counts (D5).
* **D15. A read-only control shows no messages of its own**, as in 1.x: live validation's, the converter's and the
  checks' messages wait while the control is not editable; the server's are shown.
* **D16. The typed `arrayForm(_.links) { … }` builds a sub-form per element** (2.0, 7.4): its block is one row's
  fields against the element's type, and the row renderer is handed over at construction, which hydration needs. The
  array form by name keeps its `controlRenderer`, for lists of scalars and generated forms.

## Findings

* **F1. Reflection describes public classes only** (Refl. 7.4). The forms' test models were `private`; the form's
  model check said so in one message, naming the plug-in's settings. They are public now.
* **F2. Playwright's own Firefox build does not start from this session** (`spawn UNKNOWN` from Node.js, and
  PowerShell does not see its files while it sees Chromium's). The installed Firefox does, through Playwright's BiDi
  channel: `EMBER_FIREFOX_CHANNEL=moz-firefox`, which `playwright.config.mjs` and `u0/bench/tools/browser.mjs` read.
  The suite passes there, 38 of 38, and B-U5 runs there.
* **F3. One message per field where 1.1.7 showed two.** `LiveValidation` reports the first violation per property
  (`FirstPerProperty`, Validation's default), so an empty field shows `@NotBlank`'s message and not `@Size`'s as well.
  1.1.7 showed both. B-U5 measures the design as it is.
* **F4. The fourth guard is not here.** Of the four guard flags of 2.0's 19.2, `renderingErrors` went with the derived
  messages (D8), `syncingValueAndSelection` became `skipPending()` in UI2, `synchronizingControls` was deleted in UI2;
  `MediaCodec.syncing` is in 1.1.7's JSON bridge, which this project does not carry over (the mapper's, Q-U6).
* **F5. B-U5's keystroke is Validation's `LiveValidation.publish`.** Mount is 0.83 to 0.96 of 1.1.7's; a keystroke
  is 10 to 12 times 1.1.7's script time, 3 to 4 times with layout. The DOM writes per keystroke are the same as 1.1.7's
  (a `MutationObserver` count). Chromium's profiler on the `fastLinkJS` build: 79 % of a keystroke in `publish`, which
  calls `update(fv, fm, under(name, vs))` for every field and filters every violation for each, so fields ×
  violations per change. A patched copy of `LiveValidation.scala` in `browser-bench` (linked in place of Validation's,
  measured, deleted; Validation untouched): publishing only the fields a change touches gives 41 to 42 µs in Chromium
  (A), not gathering every violation per change as well 25 to 28 µs (C), against 11 to 12 µs. Written up for
  Validation as XR-UI8, `docs/ui4/xr-ui8.md`.
* **F6. Whole numbers take Validation's `Float` path on Scala.js.** `Interpolator.formatDefault` tests `Float` before
  `Double`; a JS number that a `Float` holds passes, so `@Size`'s `Int`s are printed by `Shortest.float`. It costs 7 %
  of C's keystroke and prints `2147483520` as "2147483500" on Node.js, "2147483520" on the JVM (a throwaway spec in
  `forms`, run on both and deleted). Part of XR-UI8.
* **F7. Nothing in this repository for B-U5.** In C's profile the UI's own part (binding, derived messages, classes) is
  about a quarter of a keystroke, about all of 1.1.7's; `syncClasses` and the DOM writes are 1.1.7's code and count.
  1.25 needs Validation to check one property about as fast as 1.1.7's two hand-written validators: the owner's
  question Q-UI12, decided (b): 3 times 1.1.7's after XR-UI8.
* **XR-UI7 (Validation).** A public interpolation of a message template with parameters for a locale. A server
  violation with a template is rendered through a `Violation` made for the purpose, with no constraint
  (`FormSupport.render`); a function `Messages.render(template, parameters, locale, catalogs*)` would say what is meant.
  Optional.
