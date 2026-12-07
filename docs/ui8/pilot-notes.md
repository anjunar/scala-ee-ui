# Step 7 working notes: the application's pilot (platform/frontend + media/frontend) and ember's browser suite

Copies: scala-ee-ui/pilot/anjunar-stack (pilot) and pilot/anjunar-stack-baseline, git archive of anjunar-stack 7ea314cd.
The folder must keep the repository's name: build-support/BuildGroups.scala and StackBuild.scala refer to
file("../anjunar-stack") (the build refers to itself through its parent folder).

Build changes (done 20:13, not yet loaded by sbt):
- project/build.properties 2.0.12 -> 2.1.2; plugins: sbt-scalajs 1.22.0 -> 1.23.0, + sbt-scalafix 0.14.9,
  + sbt-scala-ee-reflection 1.0.1-SNAPSHOT
- build-support/Dependencies.scala: the ui* values point at scala-ee-ui-browser(-controls/-router/-forms/-viewport/
  -webauthn) 1.0.0-SNAPSHOT, uiEditor at scalajs-ember-control 2.0.0-SNAPSHOT, uiJson at scala-ee-json-mapper;
  + uiTestkit. One file: every feature's build keeps its names.
- build.sbt: ThisBuild / scalafixDependencies += scala-ee-ui-rules 1.0.0-SNAPSHOT
- platform/build.sbt, features/media/build.sbt: ScalaEeReflectionPlugin, reflectionScope Annotated

Findings so far (before compiling):
F1 ui.json (scalajs-ui-json) has no counterpart in the guide or the rule. 2.0 replaced it by the family's mapper
   (ARCHITECTURE 22, "Replaced by the family"); the guide only says "HttpJson -> JAX-RS + scala-ee-ui-rest". The
   application imports ui.json in 334 files (json-mapper ARCHITECTURE 2.3, E-J2).
   Mapping: JsonId -> annotation.JsonId; JsonProperty -> annotation.JsonProperty; JsonIgnore(serializable,
   deserializable) -> JsonIgnore(output, input); JsonType(n) -> JsonTypeName(n); JsonSubTypes/JsonSubType -> gone
   (Reflection's registry, mark subtypes @reflect); JsonSchema[M] -> TypeToken[M] + @reflect on the model;
   JsonMapper.deserialize(js.Dynamic) -> JsonMapper.permitAll.read[M](Json.parse(text)) (or JsJson.fromJs);
   serialize -> write (whole document; the "changed only" of 1.x is the mapper's J6 `track`, not built).
   `@(JsonId @field)()` -> `@JsonId` (A-J7 binds constructor-var annotations without the meta-annotation).
F2 OPEN WORLD (blocker for the service root): 1.1.7's mapper takes the declared concrete class when @type is unknown
   or missing (JsonMetadata.scala:75-110). Every feature's service-root projection relies on it:
   `class Module extends ApplicationModule` + one known subtype; all other modules come in as Module
   (ContentApplicationState, ApplicationStateSpec test 1). The family mapper refuses: `unknown-subtype`,
   `missing-type` (Reader.bindingByKey, 6.7 "closed world"). Needs a json-mapper change -> XR-UI11, owner's word.
   Proposal: an InputRules case for an unknown or missing type key at a position whose declared class is concrete:
   refuse (both presets, as today) or `declared` (the declared class, as scalajs-ui-json); the browser's HttpJson
   sets it. Still closed world: no class is looked up by a name from a document.
F3 ApplicationModule.moduleType with @JsonProperty("@type") is a BindingException in the family ("the JSON name is the
   type key", Bindings.scala:325). Unused in the application: removed.
F4 Thumbnail <- Media (both concrete): with both described, a Thumbnail position is polymorphic and the family writes
   "@type":"Thumbnail" into media.thumbnail, which 1.x did not. Wire difference towards the old server mapper; check.
F5 Writing: family Inclusion.All writes "" and false and None as null; the old server expects the old frontend's
   "changed only" documents. HttpJson.requestMapped: Inclusion.NonEmpty is the closest (also drops "" ids, which
   omitEmptyIds did by hand); the expected version is still added.
F6 `flatMap` on a holder (ImageCropFormats, MediaImageField, ImageUploadForm, FormErrorReveal?): Property has no
   flatMap (Prop. ARCHITECTURE line 162: `computed { outer()() }`); the guide's section 5 did not say it. JCommander had
   15 such chains (E-UI11). Added to the guide (pending).
Rule extension (20:20, unverified): ui.json's annotations, JsonSchema -> TypeToken, derived givens and JsonSubTypes
   removed, @reflect on classes the file shows as models, deserialize -> permitAll.read(JsJson.fromJs(...)), reports for
   serialize / other calls / written-out schemas / JsonProperty's model. Fixture rules/fixtures/cases/json.
Asked Patrick 20:2x about XR-UI11 (json-mapper change), message cmsg_01MVUGykGpfHJbb9WmtD8HnzN8nFudSi2yDFYLH1Mbk9t4.

Rule rerun (20:45, --no-cache, on sources restored from the baseline): platform 26 files -187 +188, media 9 files -69 +69,
7 reports (HttpJson:46 JsonMapper(schemas), HttpJson:56 serialize, SearchTable:9 schema written out, ContextMenu:179
cursor parameter, EditPages:193/206 dispose, AnnotatedApplicationState:8 JsonSubTypes). Snapshot scratchpad/anjunar-after-rule.

By hand (20:50-20:55):
- EditPages: belowHeader(page: ElementComponent), summon[ElementComponent] in section's body; stop.close() x2
- HttpJson: getMappedList -> permitAll.read[Seq[M]]; requestMapped -> JsJson.toJs(permitAll.write(model)), comment
- SearchTable: @reflect, companion given removed (TypeToken.derived finds the row's token in scope)
- ApplicationModule: moduleType removed (F3); HttpProblem, HttpFieldError: @reflect
- SiteEvents: Subscription.onClose { listeners -= listener } x2 (F7)
- ContextMenu: contextActions(using owner: ElementComponent); the (_: Cursor) ?=> layer removed (reported)
- FormErrorReveal.install(component: ElementComponent), FormSections.bind(using ElementComponent),
  FormFieldInputs.showFirstError(using ElementComponent) (F8)
- media: @reflect Media, UploadedMedia; flatMap -> computed in ImageCropFormats, MediaImageField x2, ImageUploadForm,
  MediaUploads (F6)
- tests: @reflect AnnotatedApplicationState, CataloguePage (1.x derived their schema at the call site; F9)
F7 A lambda 1.x converted to a Disposable (`() => listeners -= listener` returned from a def declaring Disposable): 3 in
   the whole application (SiteEvents x2, content's StructuredPublications). Typed position; the rule could do it
   syntactically for a def/val that declares Disposable. Guide section 5 has it now.
F8 Element methods on helpers typed AbstractComponent: 5 places (ContextMenu, EditPages, FormErrorReveal, FormSections,
   FormFieldInputs). Guide section 5 lists the methods now (addClass, setStyle, property, onHandler ...).
F9 1.x's JsonSchema was derived at any call site; the family describes only @reflect roots and what they reach. A class
   only ever named as a type argument (the state a test parses, a page) is not marked by the rule. The mapper reports
   not-described; guide section 5 says so.

21:05-21:20 after the benchmark window:
- ember: `sbt test` showed sbt 2's test cache (77 of 79 suites cached); `sbt testFull`: 79 suites, 1,426 tests
  (1,390 + 36), 0 failed. publishLocal 2.0.0-SNAPSHOT (20 modules) done.
- First compile of the pilot after the by-hand fixes: platform clean; media 2 errors, both the rule's:
  R1 observeWithoutInitial { media => several statements } became onChange((_, media) => s1 \n s2) (syntax error):
     the rewrite now changes the name and the parameter only and keeps the block (fixture state).
  R2 JsonMapper.deserialize[M](_) became read[M](JsJson.fromJs(_)), the placeholder bound by fromJs: now
     `value => …read[M](JsJson.fromJs(value))` (fixture json).
  R3 (F7) lambdas returned where Disposable is declared: rule case for def/val/var declaring Disposable (fixture state).
  rulesCheck 9/9, rules publishLocal'd; sources restored from the baseline, rule run again (--no-cache, server restarted):
  platform 26 files -185 +189, media 9 files -65 +68, the same 7 reports. EditPages' loading.onChange keeps its block now.
- By-hand diff reapplied (SiteEvents dropped, now the rule's; EditPages' close() again by sed). Compile: both frontends
  and their tests compile, no errors.
- Suites: platform-frontend 8 tests, 7 pass, 1 fails: ApplicationStateSpec's open-world test (F2): a probe shows
  `/modules/0/@type unknown-subtype: unknown is no subtype of Module (6.7)` and for a module without @type
  `missing-type`. media-frontend 2 of 2 pass.
- Counts: the two frontends are 49 files, 3,049 lines; 35 import ui.*. The rule changed those 35 files, 7 reports. By
  hand: 18 files, +61 -62 lines: 9 files the mapper's (@reflect x8 classes, F3, HttpJson's two calls), 5 element typing
  (F8, with the cursor layer and close() x2 the reports named), 4 flatMap -> computed (F6).
- pilot/anjunar-stack.patch written: 45 files (6 build, 39 sources), -315 +338.

Ember browser suite (21:25, npm run verify, Firefox via moz-firefox): Chromium and Firefox 619 passed, 8 failed; WebKit
312 failed at launch (not installed: ms-playwright\webkit-2359 missing; installing it is a download, needs the owner).
The 8: editor-control-mobile:207 and editor-control-view x3, both engines: "createElement: The tag name provided ('')".
R4 1.1.7's virtual component (`tagName = ""`, isVirtual) became an ElementComponent with an empty tag: the rule's
   "declares tagName -> ElementComponent" did not look at the value. MarkdownRenderer (ember-control). The rule now maps it
   to AbstractCustomComponent and removes the member (fixture cursor); guide row added. AbstractComponent itself cannot be
   extended (createHostNode is private[ui]). In 1.1.7 tagName was abstract, so every concrete component declares one.
   No other empty tag in ember, the application or the site. The control's suites (36) passed with the empty tag: the
   SSR string backend did not refuse it; the browser's createElement does.
- Fixed in ember's copy (MarkdownRenderer extends AbstractCustomComponent); control 36/36, integration suites, relink,
  control publishLocal; Playwright Chromium + Firefox: 626 passed, 0 failed (1.5 min). WebKit not run (not installed).
- F10 / kernel: ElementComponent.elementName checks the name where the node is made or claimed (HtmlHost.createChild,
  adoptChild, create); the SSR backend had written `<>` without complaint. ssr ElementNameSpec (2 tests: refused with
  the way out; an AbstractCustomComponent's children go into the parent between its markers). ssrJS 20 suites, 104 tests.
- pilot/ember.patch: 116 files, -492 +4916 (ember-control is new).

21:30-22:00, XR-UI11 (the owner's "ja mach das so =)" at 21:29): json-mapper 926e8fe, `InputRules.unknownType` with
`UnknownType.Declared`, published locally. The pilot's client got one mapper, `HttpJson.mapper` (permitAll, lenient,
unknown types as declared), used by ApplicationState, HttpJson and MediaFrontend. platform-frontend 8 of 8,
media-frontend 2 of 2. pilot/anjunar-stack.patch: 45 files, -315 +345; by hand after the rule: 20 files, -71 +77.
