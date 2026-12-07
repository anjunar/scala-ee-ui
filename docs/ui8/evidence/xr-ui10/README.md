# XR-UI10: Reflection's generator cannot read a Scala.js module that calls `js.JSON.stringify`

Found in UI8, step 2: `siteJS/compile` compiles, then `reflectionGenerate` fails with R111 on `app/AppHead.tasty`:

```
undefined: scala.scalajs.js.JSON.stringify # -1: TermRef(TermRef(TermRef(ThisType(TypeRef(NoPrefix,module class scalajs)),object js),object JSON),stringify) at readTasty
```

## The probe

`Probe.scala` (Scala 3.9.0, Scala.js 1.23.0) has three objects: `ParseOnly` calls `js.JSON.parse`, `StringifyDefaults`
and `StringifySpace` call the first overload of `js.JSON.stringify`, whose parameter `space: Int | String` is a
Scala.js pseudo-union (`js.|`, pickled by Scala 2).

```
scala-cli --power compile probe --compilation-output probe-out
scala-cli run inspect -- <class path of the probe> probe-out/probe/*.tasty        # the TASTy inspector, as Reflection runs it
scala-cli run fromtasty -- <class path> " " probe-out/probe/*.tasty                # -from-tasty without -scalajs
scala-cli run fromtasty -- <class path> "-scalajs" probe-out/probe/*.tasty         # -from-tasty with -scalajs
```

The class path is the probe's (`--print-class-path`): its classes, `scalajs-library_2.13-1.23.0`,
`scala3-library_sjs1_3-3.9.0`, `scala-library-3.9.0`, `scalajs-javalib-1.23.0`, `scalajs-scalalib_2.13-3.9.0`,
`scala3-library_3-3.9.0`.

## Result (2026-12-07)

| TASTy file | TASTy inspector | `-from-tasty` | `-from-tasty -scalajs` |
|---|---|---|---|
| `ParseOnly.tasty` | read | 0 errors | 0 errors |
| `StringifyDefaults.tasty` | NOT READ (the error above) | 1 error | 0 errors |
| `StringifySpace.tasty` | NOT READ (the error above) | 1 error | 0 errors |

## The cause

The compiler of a Scala.js module runs with `-scalajs`. Under it, Scala 3 reads Scala 2's pseudo-union `js.|[A, B]` as
the union `A | B` and erases it as Scala 2 does, so the reference to `stringify` in the TASTy file carries that
signature. The TASTy inspector reads the file without `-scalajs`: `js.|` stays a class, the overload's signature
differs, and the reference cannot be resolved. Every reference from a Scala.js module to a Scala 2 member whose
signature holds a pseudo-union is affected (in scalajs-library: `JSON.stringify`, and the other facades with `|`
parameters), and so is every TASTy file that holds one.

`TastyInspector.inspectAllTastyFiles` takes no compiler options. The fix is Reflection's: read a Scala.js module's TASTy
with `-scalajs` (its generator knows the platform: `--platform` serves R112 already).
