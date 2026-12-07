import org.scalajs.linker.interface.ModuleKind

enablePlugins(ScalaJSPlugin)

name                            := "ui-starter"
scalaVersion                    := "3.9.0"
scalaJSUseMainModuleInitializer := true
scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule))
Compile / fastLinkJS / scalaJSLinkerOutputDirectory := baseDirectory.value / "public"
libraryDependencies += "com.anjunar" %% "scala-ee-ui-browser" % "1.0.0"
