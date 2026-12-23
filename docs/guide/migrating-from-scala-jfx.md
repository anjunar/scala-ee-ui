# Migrating from scala-jfx

scala-jfx's sources are the JavaFX modules of Scala EE UI: `scala-ee-ui-javafx` (core), `-javafx-controls`,
`-javafx-richtext` and `-javafx-terminal`. Its own kernel is replaced by the shared one, so an application changes in
two steps: the first makes it build again, the second, optional and line by line, makes it read better. JCommander
went this way ([its patch](https://github.com/anjunar/scala-ee-ui/blob/9d70100/pilot/jcommander.patch), 23 files; its 127 tests, its bean check and its native image pass as before).

## 1. To build again

1. **Dependencies.** Replace scala-jfx's artifacts with `com.anjunar %% scala-ee-ui-javafx-controls` (and `-richtext`,
   `-terminal` where used). State is Scala EE Property.
2. **Packages.** `com.anjunar.scala.jfx` becomes `com.anjunar.scalaee.ui.javafx`. The kernel's classes (components,
   context, statements, the DSL layer, i18n) are the core's: `com.anjunar.scalaee.ui.component`, `.context`,
   `.statement`, `.dsl`, `.i18n`.
3. **Subscriptions.** `addSubscription` is `own`. A `javafx.util.Subscription` is owned with `ownFx`
   (`com.anjunar.scalaee.ui.javafx.fx.ownFx`), an extension of every component.
4. **The environment.** `UiScheduler` and `UiErrorHandler` are no longer parameters: they come from the root's
   environment, which `FxRuntime.launch(..., environment = FxEnvironment(i18n, errors))` sets. Read the scheduler as
   `environment.dispatcher` and the error handler as `environment.errors` in a component.
5. **i18n.** A lexical `I18nRuntime` becomes the root's: give it to `FxRuntime.launch` through the environment and read
   it with `I18nRuntime.require`. Since a message's text is now a holder, chains of JavaFX's `flatMap` over texts become
   `computed { ... }` blocks.
6. **A component scope of your own** (JCommander's `ComponentBridge`) can go: the module provides that scope.

## 2. To read better

Every setter of the JavaFX DSL now also takes a `ReadOnlyProperty`, and `bindValue` takes a `Property`; the overloads
for JavaFX's `ObservableValue` stay. Conversions such as `asObservable` and `asObservableList` can therefore go one at a
time, and the converted form stays valid while you do. JCommander's port kept its 96 conversions; they compile.

A view model written against `Property` alone can be shared with a browser view; the sample does that
(`sample/shared`). One that holds JavaFX properties keeps working, at the price that it stays JavaFX's.

## 3. What does not change

The components, the DSL's look, the controls and their behaviour, the threading rule (the tree lives on the FX
thread), and `FxRuntime.launch` as the entry point. scala-jfx's 73 tests run against the shared kernel unchanged.
