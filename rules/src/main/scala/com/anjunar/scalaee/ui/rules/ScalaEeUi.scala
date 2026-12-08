package com.anjunar.scalaee.ui.rules

import scala.meta._
import scalafix.lint.LintSeverity
import scalafix.v1._

/** The rule set that moves an application from scalajs-ui 1.1.x to Scala EE UI (ARCHITECTURE 19.1; scalajs-ui 2.0,
  * 14.2): the mechanical column is rewritten, the by-hand column is reported with its location.
  *
  * The rule is syntactic: it needs no compile of the consumer, so it runs on a code base that compiles on 1.x and on
  * one that is half migrated. What needs a type to be decided (a list's `+=`, `dispose()` on a handle) is reported.
  * Written in Scala 2.13, as Scalafix's rules are; it reads Scala 3 sources.
  */
class ScalaEeUi extends SyntacticRule("ScalaEeUi") {
  import ScalaEeUi._


  override def description: String =
    "Migrates scalajs-ui 1.1.x code to Scala EE UI: packages, the cursor, components with a tag, state, forms"

  override def isRewrite: Boolean = true

  override def fix(implicit doc: SyntacticDocument): Patch = {
    val cursors  = cursorNames(doc.tree)
    val renamed  = renamedNames(doc.tree)
    val aliased  = shadowedRenames(doc.tree, renamed)
    val imports  = doc.tree.collect { case i: Import => i }
    val needed   = scala.collection.mutable.LinkedHashSet.empty[String]
    val patches  = Seq.newBuilder[Patch]

    patches += rewriteCursor(doc.tree, cursors, needed)
    patches += rewriteComponents(doc.tree, needed)
    patches += rewriteState(doc.tree, needed, aliased)
    patches += rewriteForms(doc.tree)
    patches += rewritePattern(doc.tree)
    val json = rewriteJson(doc.tree, needed)
    patches += json.patch
    patches += renameUses(doc.tree, renamed, aliased, json.removed)
    patches += reportByHand(doc.tree)

    // What the rewrites need is imported after the file's last import at the top of the file.
    val added = needed.toSeq.collect {
      case fqn if !imports.exists(i => importsName(i, split(fqn)._1, split(fqn)._2)) => s"import $fqn"
    }
    val last = imports.filter(i => i.parent.exists(p => p.is[Source] || p.is[Pkg.Body] || p.is[Pkg])).lastOption
    imports.foreach(i => patches += rewriteImport(i, if (last.contains(i)) added else Nil, aliased))
    patches.result().asPatch
  }

  // ---------------------------------------------------------------------------------------------------------------
  // Packages (19.1, the first row; 2.0 14.2, the first rows)

  /** Where a package of 1.1.7 went, when nearly every name of it went to the same place. */
  private val packages: Seq[(String, String)] = Seq(
    "ui.core.component"   -> "com.anjunar.scalaee.ui.component",
    "ui.core.statement"   -> "com.anjunar.scalaee.ui.statement",
    "ui.core.di"          -> "com.anjunar.scalaee.ui.context",
    "ui.core.text"        -> "com.anjunar.scalaee.ui.text",
    "ui.core.i18n"        -> "com.anjunar.scalaee.ui.i18n",
    "ui.core.layout"      -> "com.anjunar.scalaee.ui.html",
    "ui.core.dsl"         -> "com.anjunar.scalaee.ui.html",
    "ui.core.document"    -> "com.anjunar.scalaee.ui.html",
    "ui.core.render"      -> "com.anjunar.scalaee.ui.browser",
    "ui.core.async"       -> "com.anjunar.scalaee.ui.browser",
    "ui.core.context"     -> "com.anjunar.scalaee.ui.browser",
    "ui.core.request"     -> "com.anjunar.scalaee.ui.browser",
    "ui.core.remote"      -> "com.anjunar.scalaee.ui.control.data",
    "ui.core.state"       -> "com.anjunar.scalaee.property",
    "ui.forms.validators" -> "com.anjunar.scalaee.validation.constraints",
    "ui.forms"            -> "com.anjunar.scalaee.ui.forms",
    "ui.control"          -> "com.anjunar.scalaee.ui.control",
    "ui.router"           -> "com.anjunar.scalaee.ui.router",
    "ui.viewport"         -> "com.anjunar.scalaee.ui.viewport",
    "ui.webauthn"         -> "com.anjunar.scalaee.ui.webauthn",
    // The editor moved to scalajs-ember (Q-U5) as its module scalajs-ember-control, with Markdown as its value (UI8).
    "ui.editor"           -> "ember.editor.control"
  )

  /** The names that went elsewhere than their package, or under another name. */
  private val names: Map[String, String] = Map(
    "ui.core.component.HydrationBoundary"   -> "com.anjunar.scalaee.ui.browser.HydrationBoundary",
    "ui.core.component.SsrTimeoutException" -> "com.anjunar.scalaee.ui.ssr.SsrTimeoutException",
    "ui.core.document.SsrHeadSink"          -> "com.anjunar.scalaee.ui.ssr.SsrHeadSink",
    "ui.core.dsl.DslLayer"                  -> "com.anjunar.scalaee.ui.dsl.DslLayer",
    "ui.core.layout.Condition.when"         -> "com.anjunar.scalaee.ui.statement.when",
    "ui.core.statement.Foreach.foreach"     -> "com.anjunar.scalaee.ui.statement.foreach",
    "ui.core.statement.Foreach.foreachIndexed" -> "com.anjunar.scalaee.ui.statement.foreachIndexed",
    "ui.core.statement.DynamicComponentRenderer.dynamic" -> "com.anjunar.scalaee.ui.statement.dynamic",
    "ui.core.component.AbstractComponent.addDisposable" -> "com.anjunar.scalaee.ui.component.AbstractComponent.own",
    "ui.core.layout.Condition"              -> "com.anjunar.scalaee.ui.statement.Condition",
    "ui.core.render.HostNode"               -> "com.anjunar.scalaee.ui.component.HostNode",
    "ui.core.render.SsrCommentNode"         -> "com.anjunar.scalaee.ui.ssr.SsrCommentNode",
    "ui.core.render.SsrHostElement"         -> "com.anjunar.scalaee.ui.ssr.SsrHostElement",
    "ui.core.render.SsrNode"                -> "com.anjunar.scalaee.ui.ssr.SsrNode",
    "ui.core.render.SsrCursor"              -> "com.anjunar.scalaee.ui.ssr.SsrRoot",
    "ui.core.render.SsrRawTextNode"         -> "com.anjunar.scalaee.ui.ssr.SsrRawTextNode",
    "ui.core.render.SsrTextNode"            -> "com.anjunar.scalaee.ui.ssr.SsrTextNode",
    "ui.core.state.ListDataSource"          -> "com.anjunar.scalaee.ui.control.data.ListDataSource",
    "ui.core.state.WritableProperty"        -> "com.anjunar.scalaee.property.Property",
    "ui.core.state.Disposable"              -> "com.anjunar.scalaee.property.Subscription",
    "ui.core.state.CompositeDisposable"     -> "com.anjunar.scalaee.property.Subscriptions",
    "ui.forms.ValueControl"                 -> "com.anjunar.scalaee.ui.component.ValueControl",
    "ui.forms.validators.EmailConstraint"   -> "com.anjunar.scalaee.validation.constraints.Email",
    // scalajs-ui-json is replaced by the family's mapper (2.0, 4.1 [D]; json-mapper 2.3): its annotations, and a type's
    // description by Reflection where a JsonSchema restated it.
    "ui.json.JsonId"                        -> "com.anjunar.scalaee.json.mapper.annotation.JsonId",
    "ui.json.JsonProperty"                  -> "com.anjunar.scalaee.json.mapper.annotation.JsonProperty",
    "ui.json.JsonIgnore"                    -> "com.anjunar.scalaee.json.mapper.annotation.JsonIgnore",
    "ui.json.JsonType"                      -> "com.anjunar.scalaee.json.mapper.annotation.JsonTypeName",
    "ui.json.JsonMapper"                    -> "com.anjunar.scalaee.json.mapper.JsonMapper",
    "ui.json.JsonSchema"                    -> "com.anjunar.scalaee.reflection.TypeToken"
  )

  /** Objects of 1.1.7 whose members are top-level definitions of a package now: `import Condition.*` imports that
    * package.
    */
  private val memberObjects: Map[String, String] = Map(
    "ui.core.layout.Condition"                   -> "com.anjunar.scalaee.ui.statement",
    "ui.core.statement.Foreach"                  -> "com.anjunar.scalaee.ui.statement",
    "ui.core.statement.DynamicComponentRenderer" -> "com.anjunar.scalaee.ui.statement"
  )

  /** A renamed type whose companion's `apply` is another method now: `Disposable(f)` is `Subscription.onClose(f)`. */
  private val companionApplies: Map[String, String] = Map(
    "Subscription" -> "onClose"
  )

  /** Names that are gone; an import of one is dropped, a use of one is reported. */
  private val removed: Map[String, String] = Map(
    "ui.core.render.Cursor"                  -> "the cursor left the signatures (7.6)",
    "ui.core.render.DomCursor"               -> "boot code: UiBrowser.boot (12.1)",
    "ui.core.render.HydratingCursor"         -> "boot code: UiBrowser.hydrate (12.1)",
    "ui.core.render.DeferredHydrationCursor" -> "boot code: a hydration boundary (12.1)",
    "ui.json.JsonSubTypes"                   -> "the subtypes come from Reflection's registry (json-mapper 6.7)",
    "ui.json.JsonSubType"                    -> "the subtypes come from Reflection's registry (json-mapper 6.7)"
  )

  /** Names with no counterpart: kept, and reported where they are imported. */
  private val withoutCounterpart: Map[String, String] = Map(
    "ui.core.render.VirtualHost"                     -> "the browser's hosts (12.1)",
    "ui.core.render.VirtualRange"                    -> "the browser's hosts (12.1)",
    "ui.core.component.DynamicMountPoint"            -> "the core's statements (6.7)",
    "ui.core.statement.DynamicComponentRenderer"     -> "the core's `dynamic` (6.7)",
    "ui.core.i18n.I18nUrlResolver"                   -> "the router's localised paths",
    "ui.core.remote.RestRequest"                     -> "scala-ee-ui-rest and the JAX-RS client (11.4)",
    "ui.core.remote.RemoteRequestException"          -> "the client's WebApplicationException (11.4)",
    "ui.core.remote.fetchPage"                       -> "a RemoteLoader over Calls (UI5, D6)",
    "ui.core.remote.encodeURIComponent"              -> "the client's query parameters (11.4)",
    "ui.core.remote.expandQueryParamValue"           -> "the client's query parameters (11.4)",
    "ui.core.remote.normalizeQueryParams"            -> "the client's query parameters (11.4)",
    "ui.forms.ErrorResponse"                         -> "the server's violations: ServerViolations (UI5, D9)",
    "ui.forms.ErrorResponseException"                -> "ServerViolationException (UI5, D9)",
    "ui.forms.validators.Validator"                  -> "a Check of scala-ee-ui-forms, or a constraint of Validation",
    "ui.forms.validators.ValidatorFactory"           -> "Validation's ValidatorFactory, from the container (UI5, D3)",
    "ui.forms.validators.ValidationI18n"             -> "Validation's message catalogues",
    "ui.forms.validators.MessageValidator"           -> "a Check of scala-ee-ui-forms",
    "ui.forms.validators.Future"                     -> "no time constraint in Validation 1.0",
    "ui.forms.validators.FutureOrPresent"            -> "no time constraint in Validation 1.0",
    "ui.forms.validators.Past"                       -> "no time constraint in Validation 1.0",
    "ui.forms.validators.PastOrPresent"              -> "no time constraint in Validation 1.0",
    "ui.core.statement.KeyedChildren" ->
      "the core's keyed foreach, a row per key with a holder (F29); a group set from outside, with transferTo, is the application's own",
    "ui.core.statement.KeyedChildren.keyedChildren" ->
      "the core's keyed foreach, foreach(items, key)(row) (6.7)",
    "ui.control.table.TableColumnChildren"           -> "the table's columns",
    "ui.control.table.TableColumnList"               -> "the table's columns"
  )

  /** Where `fqn` (a name of 1.1.7 or a member path below one) goes. */
  private def target(fqn: String): Target =
    if (removed.contains(fqn)) Gone(removed(fqn))
    else if (names.contains(fqn)) To(names(fqn))
    else {
      // A member of a renamed object or type: its owner's new place, with the member's path.
      val owner = (names.keys ++ removed.keys).filter(k => fqn.startsWith(k + ".")).toSeq.sortBy(-_.length).headOption
      owner match {
        case Some(o) if removed.contains(o) => Gone(removed(o))
        case Some(o)                        => To(names(o) + fqn.substring(o.length))
        case None =>
          packages.filter { case (old, _) => fqn == old || fqn.startsWith(old + ".") }.sortBy(-_._1.length).headOption match {
            case Some((old, now)) => To(now + fqn.substring(old.length))
            case None             => Unchanged
          }
      }
    }

  /** The simple names the file imports under another name (`Disposable` is `Subscription`). */
  private def renamedNames(tree: Tree): Map[String, String] =
    tree.collect { case importer: Importer if isOld(importer.ref) =>
      val prefix = importer.ref.syntax
      importer.importees.collect {
        case Importee.Name(n) if names.get(prefix + "." + n.value).exists(t => split(t)._2 != n.value) =>
          n.value -> split(names(prefix + "." + n.value))._2
      }
    }.flatten.toMap

  /** The renamed names whose new simple name the file already uses for something of its own: ember's `Subscription`,
    * from a wildcard import of its core, beside 1.1.7's `Disposable`, which is property's `Subscription` now. An import
    * under the new name would shadow the file's own, so the import keeps the old simple name as its alias,
    * `import com.anjunar.scalaee.property.Subscription as Disposable`, and the file's uses of it stay as they are.
    */
  private def shadowedRenames(tree: Tree, renamed: Map[String, String]): Set[String] = {
    val targets = renamed.values.toSet
    val used = tree.collect {
      case n: Name if (n.is[Term.Name] || n.is[Type.Name]) && targets(n.value) && !insideImport(n) => n.value
    }.toSet
    renamed.collect { case (old, now) if used(now) => old }.toSet
  }

  private def isOld(ref: Term.Ref): Boolean = ref.syntax == "ui" || ref.syntax.startsWith("ui.")

  /** Whether `i`, once rewritten, imports `name` from `pkg`, by name or by a wildcard. */
  private def importsName(i: Import, pkg: String, name: String): Boolean =
    i.importers.exists { im =>
      val prefix = im.ref.syntax
      im.importees.exists {
        case Importee.Name(n) =>
          (if (isOld(im.ref)) target(prefix + "." + n.value) else To(prefix + "." + n.value)) == To(pkg + "." + name)
        case _: Importee.Wildcard =>
          (if (isOld(im.ref)) target(prefix) else To(prefix)) == To(pkg)
        case _ => false
      }
    }

  private def rewriteImport(i: Import, added: Seq[String], aliased: Set[String])(implicit doc: SyntacticDocument): Patch = {
    val indent = " " * i.pos.startColumn
    if (!i.importers.exists(im => isOld(im.ref))) {
      if (added.isEmpty) Patch.empty else Patch.addRight(i, added.map("\n" + indent + _).mkString)
    } else {
      val lines = i.importers.flatMap(rewriteImporter(_, aliased)) ++ added
      val lints = i.importers.flatMap(importerLints).asPatch
      if (lines.isEmpty) removeStatement(i) + lints
      else Patch.replaceTree(i, lines.mkString("\n" + indent)) + lints
    }
  }

  /** The import lines for one importer: one per target package, in the order of first appearance. */
  private def rewriteImporter(importer: Importer, aliased: Set[String]): Seq[String] =
    if (!isOld(importer.ref)) Seq("import " + importer.syntax)
    else {
      val prefix  = importer.ref.syntax
      val grouped = scala.collection.mutable.LinkedHashMap.empty[String, Vector[String]]
      def add(ref: String, importee: String): Unit = grouped.update(ref, grouped.getOrElse(ref, Vector.empty) :+ importee)
      importer.importees.foreach {
        case Importee.Name(n) =>
          target(prefix + "." + n.value) match {
            case To(fqn) =>
              val (p, name) = split(fqn)
              add(p, if (aliased(n.value)) s"$name as ${n.value}" else name)
            case Gone(_)   => ()
            case Unchanged => add(prefix, n.value)
          }
        case Importee.Rename(n, alias) =>
          target(prefix + "." + n.value) match {
            case To(fqn)   => val (p, name) = split(fqn); add(p, s"$name as ${alias.value}")
            case Gone(_)   => ()
            case Unchanged => add(prefix, s"${n.value} as ${alias.value}")
          }
        case other =>
          val text = other match {
            case _: Importee.Wildcard    => "*"
            case _: Importee.GivenAll    => "given"
            case Importee.Given(tpe)     => s"given ${tpe.syntax}"
            case Importee.Unimport(n)    => s"${n.value} as _"
            case _                       => other.syntax
          }
          target(prefix) match {
            case To(_) if other.is[Importee.Wildcard] && memberObjects.contains(prefix) => add(memberObjects(prefix), text)
            case To(fqn)   => add(fqn, text)
            case Gone(_)   => ()
            case Unchanged => add(prefix, text)
          }
      }
      grouped.toSeq.map { case (ref, importees) =>
        if (importees.size == 1 && !importees.head.contains(" ")) s"import $ref.${importees.head}"
        else s"import $ref.{${importees.mkString(", ")}}"
      }
    }

  private def importerLints(importer: Importer): Seq[Patch] = {
    val prefix = importer.ref.syntax
    importer.importees.collect {
      case e @ (Importee.Name(_) | Importee.Rename(_, _)) =>
        val n = e match { case Importee.Name(x) => x.value; case Importee.Rename(x, _) => x.value; case _ => "" }
        withoutCounterpart.get(prefix + "." + n).map(why => byHand(e.pos, s"$prefix.$n has no counterpart: $why"))
    }.flatten
  }.distinct

  /** 1.x's `Pattern(regex, message)` is Validation's `Pattern(regexp, flags, message, groups)`: `regex =` is `regexp =`,
    * and a message in second place is named, since the second place holds the flags now.
    */
  private def rewritePattern(tree: Tree): Patch = {
    val names = tree.collect { case importer: Importer if importer.ref.syntax == "ui.forms.validators" =>
      importer.importees.collect {
        case Importee.Name(n) if n.value == "Pattern"          => n.value
        case Importee.Rename(n, alias) if n.value == "Pattern" => alias.value
        case _: Importee.Wildcard                              => "Pattern"
      }
    }.flatten.toSet
    def isPattern(t: Type): Boolean = t match {
      case Type.Name(n)                   => names(n)
      case Type.Annotate(Type.Name(n), _) => names(n)
      case _                              => false
    }
    if (names.isEmpty) Patch.empty
    else
      tree.collect {
        case Mod.Annot(init) if isPattern(init.tpe) =>
          init.argClauses.flatMap(_.values).zipWithIndex.collect {
            case (Term.Assign(n @ Term.Name("regex"), _), _) => Patch.replaceTree(n, "regexp")
            case (arg, 1) if !arg.is[Term.Assign]           => Patch.addLeft(arg, "message = ")
          }.asPatch
      }.asPatch
  }

  private def removeStatement(t: Tree)(implicit doc: SyntacticDocument): Patch = {
    val tokens = doc.tree.tokens
    val end    = tokens.indexWhere(tok => tok.pos.start >= t.pos.end)
    val trailing =
      if (end >= 0) tokens.drop(end).takeWhile(tok => tok.is[Token.Whitespace] || tok.is[Token.LF] || tok.is[Token.CR])
      else Nil
    val upToLine = trailing.takeWhile(tok => !tok.is[Token.LF]) ++ trailing.find(_.is[Token.LF]).toList
    val leading = {
      val start = tokens.lastIndexWhere(tok => tok.pos.end <= t.pos.start)
      if (start >= 0) tokens.take(start + 1).reverse.takeWhile(tok => tok.is[Token.Space] || tok.is[Token.Tab]) else Nil
    }
    Patch.removeTokens(t.tokens) + Patch.removeTokens(upToLine) + Patch.removeTokens(leading)
  }

  // ---------------------------------------------------------------------------------------------------------------
  // The cursor (19.1)

  /** The component's hooks that took the cursor in 1.1.7 and take nothing now (6.5). */
  private val lifecycleHooks = Set("compose", "afterCompose")

  private val renderingQueries = Set("isBrowser", "isHydrating", "browserUrl", "asyncContext", "afterHydration")
  private val Rendering        = "com.anjunar.scalaee.ui.browser.Rendering"
  private val AbstractComponentName = "com.anjunar.scalaee.ui.component.AbstractComponent"

  private def isCursorType(t: Type): Boolean = t match {
    case Type.Name("Cursor")                      => true
    case Type.Select(_, Type.Name("Cursor"))      => true
    case _                                        => false
  }

  /** The names under which a function of the file receives a cursor. */
  private def cursorNames(tree: Tree): Set[String] =
    tree.collect {
      case p: Term.Param if p.decltpe.exists(isCursorType) && !p.name.is[Name.Anonymous] && p.name.value.nonEmpty =>
        p.name.value
    }.toSet

  private def containsCursor(t: Type): Boolean = t.collect { case c: Type if isCursorType(c) => c }.nonEmpty

  /** `A ?=> Cursor ?=> B` without the cursor, `(A, Cursor) ?=> B` as `A ?=> B`. */
  private def renderType(t: Type): String = t match {
    case f: Type.ContextFunction =>
      val params = f.paramClause.values.filterNot(isCursorType)
      val res    = renderType(f.res)
      params match {
        case Nil                                         => res
        case single :: Nil if !single.is[Type.Function] => s"${renderType(single)} ?=> $res"
        case several                                    => s"(${several.map(renderType).mkString(", ")}) ?=> $res"
      }
    case other if containsCursor(other) && other.is[Type.Apply] =>
      val a = other.asInstanceOf[Type.Apply]
      s"${a.tpe.syntax}[${a.argClause.values.map(renderType).mkString(", ")}]"
    case other => other.pos.text
  }

  private def rewriteCursor(tree: Tree, cursors: Set[String], needed: scala.collection.mutable.Set[String])(implicit
      doc: SyntacticDocument
  ): Patch = {
    // Context function types: only the outermost one that holds a cursor is replaced.
    val functionTypes = tree.collect {
      case f: Type.ContextFunction if containsCursor(f) && !f.parent.exists(isInsideCursorFunction) =>
        Patch.replaceTree(f, renderType(f))
    }

    // Parameter clauses: `(using AbstractComponent, Cursor)` keeps the component; `(cursor: Cursor)` of `compose` goes.
    val clauses = tree.collect {
      case clause: Term.ParamClause if clause.values.exists(p => p.decltpe.exists(isCursorType)) =>
        val kept    = clause.values.filterNot(p => p.decltpe.exists(isCursorType))
        val isUsing = clause.mod.exists(_.is[Mod.Using])
        // The clause's parent is its group (scalameta 4.6 and later), whose parent is the definition.
        val owner     = clause.parent.flatMap(p => if (p.is[Member.ParamClauseGroup]) p.parent else Some(p))
        val isCompose = owner.exists {
          case d: Defn.Def => lifecycleHooks.contains(d.name.value)
          case d: Decl.Def => lifecycleHooks.contains(d.name.value)
          case _           => false
        }
        // A method that took only the cursor and asks it a query needs the component the query takes now; every 1.x
        // caller had one, since the DSL gave both.
        val needsComponent = owner.exists {
          case d: Defn.Def =>
            d.body.collect {
              case Term.Select(q, n) if renderingQueries.contains(n.value) && isCursorValue(q, cursors) => ()
            }.nonEmpty && !d.paramClauseGroups.exists(_.paramClauses.exists { c =>
              c.mod.exists(_.is[Mod.Using]) && c.values.exists(_.decltpe.exists(_.syntax == "AbstractComponent"))
            })
          case _ => false
        }
        if (isUsing && kept.isEmpty && needsComponent) {
          needed += AbstractComponentName
          Patch.replaceTree(clause, "(using AbstractComponent)")
        } else if (isUsing && kept.isEmpty) removeClause(clause)
        else if (isUsing) Patch.replaceTree(clause, s"(using ${kept.map(_.pos.text).mkString(", ")})")
        else if (isCompose && kept.isEmpty) Patch.replaceTree(clause, "()")
        else byHand(clause.pos, "a cursor in an explicit parameter list: remove it and take what it gave from the browser module (19.1)")
    }

    // Arguments: `render(this, cursor)`, `(using cursor)`. The cursor's tokens go with the comma that separates them,
    // and the other arguments keep theirs, so that what is rewritten inside them (a component composed in place) is
    // rewritten once. A mount has its own rewrite below.
    val arguments = tree.collect {
      case clause: Term.ArgClause
          if clause.values.exists(isCursorRef(_, cursors)) && clause.parent.exists {
            case a: Term.Apply => !isHandledMount(a, cursors)
            case _             => false
          } =>
        val kept    = clause.values.filterNot(isCursorRef(_, cursors))
        val isUsing = clause.mod.exists(_.is[Mod.Using])
        if (isUsing && kept.isEmpty) removeClause(clause)
        else clause.values.filter(isCursorRef(_, cursors)).map(removeArgument(clause, _)).asPatch
    }

    // Mounts (19.1): `Runtime.mount(c, cursor, Some(parent))` appended a child at its parent's end, through the cursor
    // compose was given, `summon[Cursor]` or `Runtime.contentCursor(parent)`; the kernel places a child itself now, so
    // it is `Runtime.mount(c, parent)`, with `Some(index)` as the index. `Runtime.mount(c, DomCursor.root(e))` is the
    // client render of a tree into an element, `UiBrowser.render(e)(c)`.
    val mounts = tree.collect {
      case a: Term.Apply if childMount(a, cursors).nonEmpty =>
        val m      = childMount(a, cursors).get
        val values = a.argClause.values
        val index = m.index.toList.flatMap { i =>
          val renamed = i match {
            case Term.Assign(name @ Term.Name("childIndex"), _) => Patch.replaceTree(name, "index")
            case _                                             => Patch.empty
          }
          List(renamed, unwrapSome(someArg(i, "childIndex").get))
        }
        (removeTokensBetween(values.head, m.cursor) :: unwrapSome(someArg(m.parent, "parent").get) :: index).asPatch
      case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(List(component, root), None)) if domRootOf(a).nonEmpty =>
        needed += UiBrowserName
        Patch.replaceTree(fun, s"UiBrowser.render(${domRootOf(a).get.syntax})") + removeTokensBetween(component, root)
      // `Runtime.mount(c, root)` at a root the file made, in place or as a value in scope, `val cursor = new SsrCursor()`:
      // a root is mounted with the environment of its render now, `Runtime.mountRoot(c, root, UiServer.environment())`.
      case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(List(_, root), None)) if rootMount(a).nonEmpty =>
        val kind = rootMount(a).get
        needed += kind.environment
        Patch.replaceTree(fun, "Runtime.mountRoot") + Patch.addRight(root, s", ${split(kind.environment)._2}.environment()")
      // The roots themselves: `DomCursor.root(e)` is `new DomRoot(e)`, `HydratingCursor.root(t, async)` is
      // `new HydratingRoot(t, Some(async))` (12.1). Not inside `Runtime.mount(c, DomCursor.root(e))`, which is
      // `UiBrowser.render(e)(c)` as a whole.
      case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(args, None)) if cursorRootCall(a).nonEmpty && !insideDomRootMount(a) =>
        val kind = cursorRootCall(a).get
        needed += kind.cls
        val context = args.drop(1).map(c => Patch.addLeft(c, "Some(") + Patch.addRight(c, ")"))
        (Patch.replaceTree(fun, s"new ${split(kind.cls)._2}") :: context).asPatch
      // 1.x's `new SsrCursor(asyncContext)` took the context; `SsrRoot` takes it as an option.
      case Term.New(init) if init.tpe.syntax == "SsrCursor" && init.argClauses.flatMap(_.values).size == 1 =>
        val context = init.argClauses.head.values.head
        Patch.addLeft(context, "Some(") + Patch.addRight(context, ")")
    }

    // Queries: `cursor.isBrowser`, `summon[Cursor].isBrowser`, `Cursor.isBrowser` to the browser module's functions.
    // They take the component as a given; in `compose(cursor)` and `afterCompose(cursor)` none is in scope, so the
    // hook's component is passed: `Rendering.isBrowser(using this)`.
    val queries = tree.collect {
      case s @ Term.Select(qual, name) if renderingQueries.contains(name.value) && isCursorValue(qual, cursors) =>
        needed += Rendering
        val replaced = Patch.replaceTree(s, s"Rendering.${name.value}")
        val inHook = qual match {
          case Term.Name(v) => declaringDef(s, v).exists(isHookWithExplicitCursor(_, v))
          case _            => false
        }
        val callback = s.parent match {
          case Some(a: Term.Apply) if (a.fun eq s) && name.value == "afterHydration" => hydrationCallback(a)
          case _                                                                     => Patch.empty
        }
        callback + {
          if (!inHook) replaced
          else if (name.value != "afterHydration") Patch.replaceTree(s, s"Rendering.${name.value}(using this)")
          else
            s.parent match {
              case Some(a: Term.Apply) if a.fun eq s => replaced + Patch.addRight(a, "(using this)")
              case _ => replaced + byHand(s.pos, "afterHydration without its callback: pass the component (using this)")
            }
        }
    }

    // Every other use of a cursor is the application's own: reported (19.1, the by-hand column).
    val others = tree.collect {
      case s @ Term.Select(qual, name) if !renderingQueries.contains(name.value) && isCursorValue(qual, cursors) =>
        byHand(s.pos, s"`${s.syntax}`: a cursor's operation (sub, before, fresh, claim…) has no counterpart; see 7.6 and 12.1")
      case n @ Term.Name(v) if cursors.contains(v) && !handledCursorUse(n) =>
        byHand(n.pos, s"the cursor `$v` is used beyond its signature: by hand (19.1)")
      case n: Term.New if n.init.tpe.syntax.endsWith("Cursor") && n.init.tpe.syntax != "SsrCursor" =>
        byHand(n.pos, s"a ${n.init.tpe.syntax} made by hand is boot code: UiBrowser.boot or UiServer.renderToString (12.1)")
      case g: Defn.GivenAlias if containsCursor(g.decltpe) =>
        byHand(g.pos, "a given cursor: the browser module's roots take its place (12.1)")
      // Mounting at any other cursor and rendering to a string are boot code (19.1, the by-hand column).
      case a: Term.Apply if isRuntimeMount(a) && a.argClause.values.size >= 2 && !isHandledMount(a, cursors) =>
        val values = a.argClause.values
        if (values.size >= 3 && someArg(values(2), "parent").nonEmpty)
          byHand(
            a.pos,
            "Runtime.mount of a child at a cursor's position: the kernel places a child itself, " +
              "Runtime.mount(child, parent, index) (6.5)"
          )
        else
          byHand(
            a.pos,
            "Runtime.mount at a cursor is boot code: UiBrowser.render, UiBrowser.hydrate or UiBrowser.boot (12.1)"
          )
      case a: Term.Apply if isContentCursor(a) && !a.parent.exists {
            case clause: Term.ArgClause => clause.parent.exists { case m: Term.Apply => isHandledMount(m, cursors); case _ => false }
            case _                      => false
          } =>
        byHand(a.pos, "Runtime.contentCursor: a child is mounted at its parent's end by Runtime.mount(child, parent) (6.5)")
      case s @ Term.Select(Term.Name("Runtime"), Term.Name(m)) if m == "renderToString" || m == "renderToStringAsync" =>
        byHand(s.pos, s"Runtime.$m is UiServer.$m(environment)(component) (12.1)")
    }

    // `val cursor = summon[Cursor]` that nothing reads, as code expanded from an inline DSL function has it: the
    // statement goes, since no cursor is given any more. A read one is left to the rewrites above or to the compiler.
    val unusedSummons = tree.collect {
      case v @ Defn.Val(_, List(Pat.Var(Term.Name(name))), _, rhs: Term.ApplyType)
          if isCursorValue(rhs, Set.empty) && v.parent.exists { scope =>
            scope.collect { case n @ Term.Name(`name`) if !n.parent.exists(_.is[Pat.Var]) => n }.isEmpty
          } =>
        removeStatement(v)
    }

    (functionTypes ++ clauses ++ arguments ++ mounts ++ queries ++ others ++ unusedSummons).asPatch
  }

  private val UiBrowserName = "com.anjunar.scalaee.ui.browser.UiBrowser"

  /** 1.x's `afterHydration(() => body)` took a function; the browser module's takes a block, `afterHydration { body }`
    * (12.1). A lambda loses its `() =>`, a function value is called. Kept as it was, the lambda would compile to a value
    * that is discarded (Scala 3.9 warns, E190), and the callback would never run.
    */
  private def hydrationCallback(a: Term.Apply)(implicit doc: SyntacticDocument): Patch =
    a.argClause.values match {
      case List(arg) =>
        val lambda = arg match {
          case f: Term.Function                   => Some(f)
          case Term.Block(List(f: Term.Function)) => Some(f)
          case _                                  => None
        }
        lambda match {
          case Some(f) if f.paramClause.values.isEmpty =>
            val all   = doc.tree.tokens
            val first = all.indexWhere(t => t.start == f.pos.start && !t.is[Token.Whitespace])
            val arrow = all.indexWhere(t => t.is[Token.RightArrow], first)
            val after = all.lift(arrow + 1)
            // `(() => x)` to `(x)`; `{ () =>` at a line's end to `{`.
            val trailing = after.filter(_.is[Token.Space]).toList
            val leading  =
              if (after.exists(t => t.is[Token.LF] || t.is[Token.CR])) all.lift(first - 1).filter(_.is[Token.Space]).toList
              else Nil
            Patch.removeTokens(leading ++ all.slice(first, arrow + 1) ++ trailing)
          case Some(f) => byHand(f.pos, "afterHydration's callback takes no parameters: its body, as a block")
          case None    => Patch.addRight(arg, "()")
        }
      case _ => Patch.empty
    }

  private def isRuntimeMount(a: Term.Apply): Boolean = a.fun match {
    case Term.Select(Term.Name("Runtime"), Term.Name("mount")) => true
    case _                                                     => false
  }

  /** `Runtime.contentCursor(owner)`: 1.x's cursor at the end of a mounted component's content. */
  private def isContentCursor(t: Tree): Boolean = t match {
    case Term.Apply.After_4_6_0(Term.Select(Term.Name("Runtime"), Term.Name("contentCursor")), _) => true
    case _                                                                                       => false
  }

  /** A 1.x mount of a child at its parent's end: the cursor, `Some(parent)`, and `Some(index)` if one is given. */
  private final case class ChildMount(cursor: Term, parent: Term, index: Option[Term])

  private def childMount(a: Term.Apply, cursors: Set[String]): Option[ChildMount] =
    if (!isRuntimeMount(a) || a.argClause.mod.nonEmpty) None
    else
      a.argClause.values match {
        case _ :: cursor :: parent :: rest
            if (isCursorValue(cursor, cursors) || isContentCursor(cursor)) && someArg(parent, "parent").nonEmpty &&
              rest.size <= 1 && rest.forall(someArg(_, "childIndex").nonEmpty) =>
          Some(ChildMount(cursor, parent, rest.headOption))
        case _ => None
      }

  /** `Runtime.mount(c, DomCursor.root(e))` with a plain `e`: the element. */
  private def domRootOf(a: Term.Apply): Option[Term] =
    if (!isRuntimeMount(a)) None
    else
      a.argClause.values match {
        case List(_, Term.Apply.After_4_6_0(Term.Select(Term.Name("DomCursor"), Term.Name("root")), Term.ArgClause(List(e), None)))
            if isPath(e) =>
          Some(e)
        case _ => None
      }

  private def isPath(t: Term): Boolean = t match {
    case _: Term.Name         => true
    case _: Term.This         => true
    case Term.Select(q, _)    => isPath(q)
    case _                    => false
  }

  private val UiServerName = "com.anjunar.scalaee.ui.ssr.UiServer"

  /** A root of a render (12.1): its class now, and the object whose `environment()` its mount takes. */
  private final case class RootKind(cls: String, environment: String)

  private val DomRootKind       = RootKind("com.anjunar.scalaee.ui.browser.DomRoot", UiBrowserName)
  private val HydratingRootKind = RootKind("com.anjunar.scalaee.ui.browser.HydratingRoot", UiBrowserName)
  private val SsrRootKind       = RootKind("com.anjunar.scalaee.ui.ssr.SsrRoot", UiServerName)

  /** `DomCursor.root(e)` or `HydratingCursor.root(t)`, each with an optional async context: 1.x's roots as cursors. */
  private def cursorRootCall(a: Term.Apply): Option[RootKind] = a match {
    case Term.Apply.After_4_6_0(Term.Select(Term.Name(owner), Term.Name("root")), Term.ArgClause(args, None))
        if args.size == 1 || args.size == 2 =>
      owner match {
        case "DomCursor"       => Some(DomRootKind)
        case "HydratingCursor" => Some(HydratingRootKind)
        case _                 => None
      }
    case _ => None
  }

  /** A root made in place: `DomCursor.root(e)`, `HydratingCursor.root(t)` or `new SsrCursor(…)`. */
  private def rootMade(t: Term): Option[RootKind] = t match {
    case a: Term.Apply                                     => cursorRootCall(a)
    case Term.New(init) if init.tpe.syntax == "SsrCursor" => Some(SsrRootKind)
    case _                                                 => None
  }

  /** `Runtime.mount(c, root)` at a root made in place or at a value whose definition in scope made one. */
  private def rootMount(a: Term.Apply): Option[RootKind] =
    if (!isRuntimeMount(a) || a.argClause.mod.nonEmpty || domRootOf(a).nonEmpty) None
    else
      a.argClause.values match {
        case List(_, n: Term.Name) => definitionOf(n).flatMap(rootMade)
        case List(_, root)         => rootMade(root)
        case _                     => None
      }

  /** The right-hand side of the `val` or `var` that `n` names: the nearest above it in its blocks, a member of its
    * templates, or a top-level one; none where a parameter of the same name is in between.
    */
  private def definitionOf(n: Term.Name): Option[Term] = {
    def bound(stats: List[Stat], before: Int): Option[Term] =
      stats.filter(_.pos.end <= before).reverse.collectFirst {
        case Defn.Val(_, List(Pat.Var(Term.Name(v))), _, rhs) if v == n.value                 => rhs
        case Defn.Var.After_4_7_2(_, List(Pat.Var(Term.Name(v))), _, rhs) if v == n.value => rhs
      }
    def parameters(t: Tree): Seq[String] = t match {
      case d: Defn.Def      => d.paramClauseGroups.flatMap(_.paramClauses).flatMap(_.values).map(_.name.value)
      case f: Term.Function => f.paramClause.values.map(_.name.value)
      case _                => Nil
    }
    def loop(at: Option[Tree]): Option[Term] = at match {
      case None                                          => None
      case Some(p) if parameters(p).contains(n.value)    => None
      case Some(b: Term.Block)                           => bound(b.stats, n.pos.start).orElse(loop(b.parent))
      case Some(b: Template.Body)                        => bound(b.stats, Int.MaxValue).orElse(loop(b.parent))
      case Some(b: Pkg.Body)                             => bound(b.stats, Int.MaxValue).orElse(loop(b.parent))
      case Some(p)                                       => loop(p.parent)
    }
    loop(n.parent)
  }

  /** `DomCursor` or `HydratingCursor` as the owner of a root the cursor rules rewrite. */
  private def isRootOwner(n: Term.Name): Boolean = n.parent.exists {
    case s @ Term.Select(q, Term.Name("root")) if q eq n =>
      s.parent.exists {
        case a: Term.Apply => (a.fun eq s) && cursorRootCall(a).nonEmpty
        case _             => false
      }
    case _ => false
  }

  private def isHandledMount(a: Term.Apply, cursors: Set[String]): Boolean =
    childMount(a, cursors).nonEmpty || domRootOf(a).nonEmpty || rootMount(a).nonEmpty

  /** `Some(x)` or `name = Some(x)`: the `Some(x)`. */
  private def someArg(t: Term, name: String): Option[Term.Apply] = t match {
    case s @ Term.Apply.After_4_6_0(Term.Name("Some"), Term.ArgClause(List(_), None)) => Some(s)
    case Term.Assign(Term.Name(n), rhs) if n == name                              => someArg(rhs, name)
    case _                                                                         => None
  }

  /** `Some(x)` to `x`, by its own tokens: what is rewritten inside `x` stays rewritten. */
  private def unwrapSome(s: Term.Apply): Patch =
    Patch.removeToken(s.fun.tokens.head) + Patch.removeToken(s.argClause.tokens.head) + Patch.removeToken(s.argClause.tokens.last)

  /** The tokens after `before` up to the end of `last`: `, cursor` after the argument before it. */
  private def removeTokensBetween(before: Tree, last: Tree)(implicit doc: SyntacticDocument): Patch =
    Patch.removeTokens(doc.tree.tokens.filter(t => t.start >= before.pos.end && t.end <= last.pos.end))

  /** A cursor argument with the comma that separates it from its neighbour. */
  private def removeArgument(clause: Term.ArgClause, arg: Term)(implicit doc: SyntacticDocument): Patch = {
    val values = clause.values
    val i      = values.indexWhere(_ eq arg)
    if (i > 0) removeTokensBetween(values(i - 1), arg)
    else if (values.size > 1)
      Patch.removeTokens(doc.tree.tokens.filter(t => t.start >= arg.pos.start && t.end <= values(1).pos.start))
    else Patch.removeTokens(arg.tokens)
  }

  /** The nearest enclosing method that declares a parameter `name`. */
  private def declaringDef(t: Tree, name: String): Option[Defn.Def] = t.parent match {
    case Some(d: Defn.Def) if d.paramClauseGroups.exists(_.paramClauses.exists(_.values.exists(_.name.value == name))) =>
      Some(d)
    case Some(p) => declaringDef(p, name)
    case None    => None
  }

  /** `compose(cursor: Cursor)` or `afterCompose(cursor: Cursor)`: a hook whose cursor is an explicit parameter. */
  private def isHookWithExplicitCursor(d: Defn.Def, name: String): Boolean =
    lifecycleHooks.contains(d.name.value) && d.paramClauseGroups.exists(_.paramClauses.exists { c =>
      !c.mod.exists(_.is[Mod.Using]) && c.values.exists(p => p.name.value == name && p.decltpe.exists(isCursorType))
    })

  private def isInsideCursorFunction(t: Tree): Boolean = t match {
    case f: Type.ContextFunction if containsCursor(f) => true
    case _: Type                                      => t.parent.exists(isInsideCursorFunction)
    case _                                            => false
  }

  private def isCursorRef(t: Term, cursors: Set[String]): Boolean = t match {
    case Term.Name(v) => cursors.contains(v)
    case _            => false
  }

  private def isCursorValue(t: Term, cursors: Set[String]): Boolean = t match {
    case Term.Name(v)                                                  => cursors.contains(v) || v == "Cursor"
    case t: Term.ApplyType if t.fun.syntax == "summon" && t.targClause.values.exists(isCursorType) => true
    case _                                                             => false
  }

  /** A use of a cursor name that the rewrites above take away: an argument, a query's receiver, a declaration. */
  private def handledCursorUse(n: Term.Name): Boolean = n.parent.exists {
    case _: Term.ArgClause                                    => true
    case Term.Select(q, _) if q eq n                          => true
    case _: Term.Param                                        => true
    case _                                                    => false
  }

  /** `(using Cursor)` removed with the space before it. */
  private def removeClause(clause: Tree)(implicit doc: SyntacticDocument): Patch = Patch.removeTokens(clause.tokens)

  // ---------------------------------------------------------------------------------------------------------------
  // Components with a tag (19.1)

  private val ElementComponent        = "com.anjunar.scalaee.ui.html.ElementComponent"
  private val AbstractCustomComponent = "com.anjunar.scalaee.ui.component.AbstractCustomComponent"

  private def rewriteComponents(tree: Tree, needed: scala.collection.mutable.Set[String])(implicit
    doc: SyntacticDocument
  ): Patch =
    tree.collect {
      // 1.1.7's virtual component, `tagName = ""` (`isVirtual`), had no element: its children went into its parent's.
      // That is the core's AbstractCustomComponent, which 1.1.7's of the same name was too; the member goes.
      case templ: Template if templ.inits.exists(i => i.tpe.syntax == "AbstractComponent") && templ.body.stats.exists(isEmptyTag) =>
        val init = templ.inits.find(_.tpe.syntax == "AbstractComponent").get
        needed += AbstractCustomComponent
        Patch.replaceTree(init.tpe, "AbstractCustomComponent") + templ.body.stats.filter(isEmptyTag).map(removeStatement).asPatch
      case templ: Template if templ.inits.exists(i => i.tpe.syntax == "AbstractComponent") && declaresTag(templ) =>
        val init = templ.inits.find(_.tpe.syntax == "AbstractComponent").get
        needed += ElementComponent
        val computed = templ.body.stats.collect {
          case v @ Defn.Val(_, List(Pat.Var(Term.Name("tagName"))), _, rhs) if !rhs.is[Lit.String] =>
            byHand(v.pos, "a computed tagName: ElementComponent keeps the member; check that it is stable (19.1)")
          case d @ Defn.Def.After_4_7_3(_, Term.Name("tagName"), _, _, body) if !body.is[Lit.String] =>
            byHand(d.pos, "a computed tagName: ElementComponent keeps the member; check that it is stable (19.1)")
        }
        Patch.replaceTree(init.tpe, "ElementComponent") + computed.asPatch
    }.asPatch

  private def isEmptyTag(stat: Stat): Boolean = stat match {
    case Defn.Val(_, List(Pat.Var(Term.Name("tagName"))), _, Lit.String(""))  => true
    case Defn.Def.After_4_7_3(_, Term.Name("tagName"), _, _, Lit.String("")) => true
    case _                                                                    => false
  }

  private def declaresTag(templ: Template): Boolean = {
    val inBody = templ.body.stats.exists {
      case Defn.Val(_, List(Pat.Var(Term.Name("tagName"))), _, _) => true
      case Defn.Def.After_4_7_3(_, Term.Name("tagName"), _, _, _) => true
      case _                                                      => false
    }
    val inConstructor = templ.parent.exists {
      case c: Defn.Class => c.ctor.paramClauses.exists(_.values.exists(_.name.value == "tagName"))
      case _             => false
    }
    inBody || inConstructor
  }

  // ---------------------------------------------------------------------------------------------------------------
  // State (2.0, 14.2)

  private def isDisposableType(tpe: Type): Boolean = tpe match {
    case Type.Name("Disposable")                 => true
    case Type.Select(_, Type.Name("Disposable")) => true
    case _                                       => false
  }

  /**
   * A nullary lambda that was a clean-up, given directly or as a block's last statement, as `Subscription.onClose { body }`:
   * in braces, since `onClose(a = b)` would read an assignment as a named argument.
   */
  private def cleanUp(result: Tree, needed: scala.collection.mutable.Set[String], aliased: Set[String])(implicit
    doc: SyntacticDocument
  ): Patch = result match {
    case f @ Term.Function.After_4_6_0(Term.ParamClause(Nil, _), body) =>
      val owner = if (aliased("Disposable")) "Disposable" else "Subscription"
      if (owner == "Subscription") needed += "com.anjunar.scalaee.property.Subscription"
      val block = body match {
        case b: Term.Block => b.pos.text
        case other         => s"{ ${other.pos.text} }"
      }
      Patch.replaceTree(f, s"$owner.onClose $block")
    case b: Term.Block if b.stats.nonEmpty => cleanUp(b.stats.last, needed, aliased)
    case _                                 => Patch.empty
  }

  private def rewriteState(tree: Tree, needed: scala.collection.mutable.Set[String], aliased: Set[String])(implicit
    doc: SyntacticDocument
  ): Patch =
    tree.collect {
      // addDisposable(() => body): 1.1.7's Disposable was a function, Property's Subscription is not.
      case Term.Apply.After_4_6_0(fun, Term.ArgClause(List(f @ Term.Function.After_4_6_0(Term.ParamClause(Nil, _), _)), None))
          if lastName(fun) == "addDisposable" =>
        cleanUp(f, needed, aliased)
      // A lambda 1.1.7 converted to a Disposable where one is declared, `def on(l: () => Unit): Disposable = { …;
      // () => body }` or `val d: Disposable = () => body`: the same clean-up, as the result the definition declares.
      case Defn.Def.After_4_7_3(_, _, _, Some(tpe), body) if isDisposableType(tpe) => cleanUp(body, needed, aliased)
      case Defn.Val(_, _, Some(tpe), rhs) if isDisposableType(tpe)                => cleanUp(rhs, needed, aliased)
      case Defn.Var.After_4_7_2(_, _, Some(tpe), rhs) if isDisposableType(tpe)    => cleanUp(rhs, needed, aliased)
      // observeWithoutInitial(f) to onChange((_, v) => f(v)). A lambda keeps its body as it is, braces and all: only the
      // method's name and the parameter change, so that a body of several statements stays in its block.
      case a @ Term.Apply.After_4_6_0(Term.Select(qual, n @ Term.Name("observeWithoutInitial")), Term.ArgClause(List(arg), None)) =>
        def withOld(f: Term.Function, p: Term.Param): Patch = {
          // `media => …` gets its parentheses, `(media: T) => …` keeps them; the type comes from onChange's signature.
          val parenthesized = f.tokens.head.is[Token.LeftParen]
          Patch.replaceTree(p, if (parenthesized) s"_, ${p.name.value}" else s"(_, ${p.name.value})")
        }
        arg match {
          case f @ Term.Function.After_4_6_0(Term.ParamClause(List(p), _), _) =>
            Patch.replaceTree(n, "onChange") + withOld(f, p)
          case Term.Block(List(f @ Term.Function.After_4_6_0(Term.ParamClause(List(p), _), _))) =>
            Patch.replaceTree(n, "onChange") + withOld(f, p)
          case other =>
            // The parameter's name must not shadow a name the function uses, e.g. `value.value.set` of a row `value`.
            val used = other.collect { case Term.Name(v) => v }.toSet
            val name = (Iterator("value", "next", "changed") ++ Iterator.from(1).map(i => s"value$i")).find(!used(_)).get
            Patch.replaceTree(a, s"${qual.pos.text}.onChange((_, $name) => ${other.pos.text}($name))")
        }
      // addDisposable to own
      case n @ Term.Name("addDisposable") => Patch.replaceTree(n, "own")
      // subscribeBidirectional(a, b) to b.bindBidirectional(a)
      case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(List(x, y), None)) if lastName(fun) == "subscribeBidirectional" =>
        Patch.replaceTree(a, s"${y.pos.text}.bindBidirectional(${x.pos.text})")
      // ListProperty(js.Array(a, b)) to ListProperty(a, b): the list takes its elements, js.Array left the API
      // (Prop. 2.2). The array's type argument moves to the list where the list has none.
      case Term.Apply.After_4_6_0(fun, Term.ArgClause(List(Term.Apply.After_4_6_0(array, elements)), None))
          if baseName(fun) == "ListProperty" && isJsArray(array) =>
        val typeArgs = array match {
          case t: Term.ApplyType if !fun.is[Term.ApplyType] => Patch.addRight(fun, t.targClause.pos.text)
          case _                                           => Patch.empty
        }
        removeOwnLine(array.tokens.head, elements.tokens.head) + removeOwnLine(elements.tokens.last, elements.tokens.last) +
          typeArgs
      // RemoteListProperty(…, underlying = js.Array(xs*)) to initialItems = xs: the remote list's first page is a Seq.
      case a @ Term.Assign(lhs @ Term.Name("underlying"), rhs) if insideCallOf(a, "RemoteListProperty") =>
        val items = rhs match {
          case Term.Apply.After_4_6_0(array, Term.ArgClause(List(Term.Repeated(xs)), None)) if isJsArray(array) => xs.pos.text
          case Term.Apply.After_4_6_0(array, args) if isJsArray(array) =>
            s"Seq(${args.values.map(_.pos.text).mkString(", ")})"
          case other => s"${other.pos.text}.toSeq"
        }
        Patch.replaceTree(lhs, "initialItems") + Patch.replaceTree(rhs, items)
    }.asPatch

  /** The tokens from `first` to `last` removed, and with them their line when nothing else is on it. */
  private def removeOwnLine(first: Token, last: Token)(implicit doc: SyntacticDocument): Patch = {
    val all      = doc.tree.tokens
    def at(t: Token): Int = all.indexWhere(x => x.start == t.start && x.end == t.end && x.getClass == t.getClass)
    val start    = at(first)
    val end      = at(last)
    val blank    = (t: Token) => t.is[Token.Space] || t.is[Token.Tab]
    val before   = all.take(start).reverse.takeWhile(blank)
    val after    = all.drop(end + 1).takeWhile(t => blank(t) || t.is[Token.CR])
    val lineEnd  = end + 1 + after.size
    val ownStart = start - before.size == 0 || all(start - before.size - 1).is[Token.LF]
    val ownEnd   = lineEnd < all.length && all(lineEnd).is[Token.LF]
    val core     = Patch.removeTokens(all.slice(start, end + 1))
    if (ownStart && ownEnd) core + Patch.removeTokens(before) + Patch.removeTokens(after) + Patch.removeToken(all(lineEnd))
    else core
  }

  /** `js.Array` or `js.Array[T]`. */
  private def isJsArray(t: Term): Boolean = t match {
    case Term.Select(Term.Name("js"), Term.Name("Array")) => true
    case t: Term.ApplyType                                => isJsArray(t.fun)
    case _                                                => false
  }

  /** The name a constructor call is made with: `ListProperty` for `ListProperty`, `ListProperty[T]`, `x.ListProperty`. */
  private def baseName(t: Term): String = t match {
    case t: Term.ApplyType => baseName(t.fun)
    case other             => lastName(other)
  }

  /** Whether `t` is an argument of a call of `name`: its parent is the argument clause, whose parent is the call. */
  private def insideCallOf(t: Tree, name: String): Boolean = t.parent.flatMap(_.parent) match {
    case Some(Term.Apply.After_4_6_0(fun, _)) => baseName(fun) == name
    case _                                    => false
  }

  private def lastName(t: Term): String = t match {
    case Term.Name(v)         => v
    case Term.Select(_, name) => name.value
    case _                    => ""
  }

  // ---------------------------------------------------------------------------------------------------------------
  // The frontend mapper (2.0, 4.1 [D]): scalajs-ui-json is replaced by the family's mapper, which binds the classes
  // Reflection describes (json-mapper 6). Its annotations keep their meaning; what a JsonSchema restated, a class's
  // description gives; a document is a Json tree, read from what JSON.parse built through JsJson.

  private val ReflectAnnotation = "com.anjunar.scalaee.reflection.annotation.reflect"
  private val JsJsonName        = "com.anjunar.scalaee.json.js.JsJson"

  /** What the mapper's section changes, and the trees it removes, which the renames leave alone. */
  private final case class JsonRewrite(patch: Patch, removed: Seq[Tree])

  /** The names the file imports from `ui.json`, by their name in the file, with their name in 1.1.7. */
  private def jsonImports(tree: Tree): Map[String, String] =
    tree.collect { case importer: Importer if importer.ref.syntax == "ui.json" =>
      importer.importees.collect {
        case Importee.Name(n)          => n.value -> n.value
        case Importee.Rename(n, alias) => alias.value -> n.value
      }
    }.flatten.toMap

  private def rewriteJson(tree: Tree, needed: scala.collection.mutable.Set[String])(implicit
    doc: SyntacticDocument
  ): JsonRewrite = {
    val imported = jsonImports(tree)
    if (imported.isEmpty) JsonRewrite(Patch.empty, Nil)
    else {
      def annotationName(t: Type): Option[String] = t match {
        case Type.Name(n)                   => imported.get(n)
        case Type.Annotate(Type.Name(n), _) => imported.get(n)
        case _                              => None
      }
      def isDerivedSchema(t: Term): Boolean = t match {
        case Term.ApplyType.After_4_6_0(Term.Select(Term.Name(s), Term.Name("derived")), _) =>
          imported.get(s).contains("JsonSchema")
        case _ => false
      }
      def typeName(t: Type): String = t match {
        case Type.Name(n)        => n
        case Type.Select(_, n)   => n.value
        case Type.Apply.After_4_6_0(f, _) => typeName(f)
        case _                   => ""
      }

      // `given JsonSchema[A] = JsonSchema.derived[A]` restated what A's description gives: it goes, A is described.
      val derivedGivens = tree.collect { case g: Defn.GivenAlias if isDerivedSchema(g.body) => g }
      val derived = derivedGivens.flatMap(_.body.collect { case Term.ApplyType.After_4_6_0(_, Type.ArgClause(List(t))) => typeName(t) }).toSet
      // `@JsonSubTypes(new JsonSubType(classOf[B]), …)`: the subtypes are found in Reflection's registry; each is described.
      val subtypeLists = tree.collect { case a @ Mod.Annot(init) if annotationName(init.tpe).contains("JsonSubTypes") => a }
      val listed = subtypeLists.flatMap(_.collect {
        case Term.ApplyType.After_4_6_0(Term.Name("classOf"), Type.ArgClause(List(t))) => typeName(t)
      }).toSet

      val patches = Seq.newBuilder[Patch]
      derivedGivens.foreach(g => patches += removeStatement(g))
      subtypeLists.foreach { a =>
        val names = a.collect { case Term.ApplyType.After_4_6_0(Term.Name("classOf"), Type.ArgClause(List(t))) => typeName(t) }
        patches += removeStatement(a)
        patches += byHand(
          a.pos,
          s"JsonSubTypes: the subtypes come from Reflection's registry; describe each, @reflect (json-mapper 6.7): " +
            names.mkString(", ")
        )
      }

      // The classes the mapper binds, where the file shows it: a class with one of the mapper's annotations on itself or
      // on its own members, one a schema was derived for, a listed subtype. Each is described, `@reflect`, written after
      // its annotations. A model the file does not show this way is described by hand (the guide's section 5).
      def nearestClass(t: Tree): Option[Tree] = t.parent match {
        case Some(c @ (_: Defn.Class | _: Defn.Trait | _: Defn.Object)) => Some(c)
        case Some(p)                                                  => nearestClass(p)
        case None                                                     => None
      }
      tree.collect {
        case c: Defn.Class
            if !c.mods.exists { case Mod.Annot(i) => typeName(i.tpe) == "reflect"; case _ => false } && (
              derived(c.name.value) || listed(c.name.value) ||
                c.collect { case a @ Mod.Annot(i) if annotationName(i.tpe).nonEmpty && nearestClass(a).exists(_ eq c) => a }.nonEmpty
            ) =>
          val at = c.mods.find(!_.is[Mod.Annot]).map(_.tokens.head).getOrElse(
            c.tokens.find(_.is[Token.KwClass]).get
          )
          needed += ReflectAnnotation
          patches += Patch.addLeft(at, "@reflect ")
      }

      // The member annotations: `@(JsonId @field)()` is `@JsonId`, the family binds a constructor var's annotation as it
      // is (json-mapper A-J7). `JsonIgnore`'s flags said what is mapped; the family's say what is ignored.
      var metaAnnotations = 0
      var rewrittenMeta   = 0
      tree.collect { case Type.Annotate(_, annots) if annots.exists(_.init.tpe.syntax == "field") => metaAnnotations += 1 }
      tree.collect {
        case a @ Mod.Annot(init) if annotationName(init.tpe).exists(n => n != "JsonSubTypes" && n != "JsonSubType") =>
          val original = annotationName(init.tpe).get
          init.tpe match {
            case Type.Annotate(name, annots) =>
              rewrittenMeta += 1
              val toks  = a.tokens
              val open  = toks.find(t => t.is[Token.LeftParen] && t.pos.end <= name.pos.start)
              val close = toks.find(t => t.is[Token.RightParen] && t.pos.start >= annots.last.pos.end)
              patches += Patch.removeTokens(open.toList ++ close.toList)
              patches += Patch.removeTokens(toks.filter(t => t.pos.start >= name.pos.end && close.exists(c => t.pos.end <= c.pos.start)))
            case _ => ()
          }
          // An empty argument clause goes: `@JsonId`.
          init.argClauses.foreach { clause =>
            if (clause.values.isEmpty) {
              val end = init.tpe.pos.end
              patches += Patch.removeTokens(a.tokens.filter(t => t.pos.start >= end && (t.is[Token.LeftParen] || t.is[Token.RightParen])))
            }
          }
          if (original == "JsonIgnore") patches += ignoreFlags(init.argClauses.flatMap(_.values))
          if (original == "JsonProperty") {
            val args = init.argClauses.flatMap(_.values)
            val model = args.exists {
              case Term.Assign(Term.Name("model"), _)                => true
              case Term.ApplyType.After_4_6_0(Term.Name("classOf"), _) => true
              case _                                                 => false
            } || args.size > 1
            if (model)
              patches += byHand(a.pos, "JsonProperty's model has no counterpart: the family binds the declared type (json-mapper 6.4)")
          }
      }
      // `import scala.annotation.meta.field` goes when the mapper's annotations were its only use.
      if (metaAnnotations > 0 && metaAnnotations == rewrittenMeta)
        tree.collect {
          case i @ Import(List(Importer(ref, List(Importee.Name(n)))))
              if ref.syntax == "scala.annotation.meta" && n.value == "field" =>
            patches += removeStatement(i)
        }

      // The mapper's calls: `deserialize[M](value)` reads the tree `JSON.parse` built; the rest is the developer's.
      val mapperName = imported.collectFirst { case (local, "JsonMapper") => local }
      mapperName.foreach { m =>
        tree.collect {
          case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(List(arg), None)) if selectOf(fun).exists(isCall(_, m, "deserialize")) =>
            needed += JsJsonName
            patches += Patch.replaceTree(selectOf(fun).get.name, "permitAll.read")
            arg match {
              // `deserialize[M](_)` was a function of the document; inside `fromJs(…)` the placeholder would be another's.
              case p: Term.Placeholder =>
                patches += Patch.addLeft(a, "value => ") + Patch.replaceTree(p, "JsJson.fromJs(value)")
              case _ =>
                patches += Patch.addLeft(arg, "JsJson.fromJs(") + Patch.addRight(arg, ")")
            }
          case s @ Term.Select(Term.Name(`m`), Term.Name("serialize")) =>
            patches += byHand(
              s.pos,
              "JsonMapper.serialize sent the changed properties only; the family writes the whole document: " +
                "JsJson.toJs(JsonMapper.permitAll.write(model)), which a merging server takes as it is (json-mapper 8.2); " +
                "sending only what changed is the mapper's tracking (12)"
            )
          case s @ Term.Select(Term.Name(`m`), Term.Name(other)) if other != "deserialize" && other != "permitAll" =>
            patches += byHand(s.pos, s"JsonMapper.$other: the family's JsonMapper.permitAll, read[T](json) and write(value) (json-mapper 15.1)")
          case a @ Term.Apply.After_4_6_0(Term.Name(`m`), _) =>
            patches += byHand(a.pos, "JsonMapper(schemas): the family's JsonMapper.permitAll binds every described class (json-mapper 15.1)")
          case a @ Term.Apply.After_4_6_0(fun, Term.ArgClause(args, _)) if args.size > 1 && selectOf(fun).exists(isCall(_, m, "deserialize")) =>
            patches += byHand(a.pos, "JsonMapper.deserialize with a descriptor: the family's read[T](json) with a TypeToken[T] (json-mapper 15.1)")
        }
      }
      // A schema written out, not derived: the class's description takes its place.
      imported.collectFirst { case (local, "JsonSchema") => local }.foreach { s =>
        tree.collect {
          case a @ Term.Apply.After_4_6_0(fun, _)
              if (fun match {
                case Term.Name(`s`)                                => true
                case Term.ApplyType.After_4_6_0(Term.Name(`s`), _) => true
                case _                                             => false
              }) && !derivedGivens.exists(g => a.pos.start >= g.pos.start && a.pos.end <= g.pos.end) =>
            patches += byHand(
              a.pos,
              "a JsonSchema written out: describe the class (@reflect); a TypeToken[T] takes the schema's place (json-mapper 6)"
            )
        }
      }
      JsonRewrite(patches.result().asPatch, derivedGivens ++ subtypeLists)
    }
  }

  /** `JsonIgnore(serializable, deserializable)` said what is mapped, `JsonIgnore(output, input)` says what is ignored. */
  private def ignoreFlags(args: Seq[Term]): Patch = {
    def negated(v: Term): String = v match {
      case Lit.Boolean(b) => (!b).toString
      case other          => s"!(${other.syntax})"
    }
    args.zipWithIndex.map {
      case (a @ Term.Assign(Term.Name("serializable"), v), _)   => Patch.replaceTree(a, s"output = ${negated(v)}")
      case (a @ Term.Assign(Term.Name("deserializable"), v), _) => Patch.replaceTree(a, s"input = ${negated(v)}")
      case (v, _)                                                => Patch.replaceTree(v, negated(v))
    }.asPatch
  }

  private def selectOf(fun: Term): Option[Term.Select] = fun match {
    case s: Term.Select                                   => Some(s)
    case Term.ApplyType.After_4_6_0(s: Term.Select, _)    => Some(s)
    case _                                                => None
  }

  private def isCall(s: Term.Select, owner: String, method: String): Boolean = s match {
    case Term.Select(Term.Name(`owner`), Term.Name(`method`)) => true
    case _                                                   => false
  }

  // ---------------------------------------------------------------------------------------------------------------
  // Forms (2.0, 14.2): input("name") to input(_.name)

  private val fieldFunctions =
    Set("input", "checkboxInput", "selectInput", "textAreaInput", "comboBox", "imageCropper", "subForm", "arrayForm")

  private def rewriteForms(tree: Tree): Patch =
    tree.collect {
      // A standalone field (`standalone = true`) is not bound to the model; it keeps its name, by which 2.0 still makes
      // one (`input(name, standalone)`), and the selector form has no such parameter.
      case Term.Apply.After_4_6_0(fun, clause @ Term.ArgClause(first :: rest, None))
          if fieldFunctions.contains(lastName(fun)) && isIdentifierLiteral(first) && insideForm(fun) &&
            !rest.exists(isStandalone) =>
        val name = first.asInstanceOf[Lit.String].value
        Patch.replaceTree(first, s"_.$name")
      // 1.x's validate() returned the messages, 2.0's answers whether the form is valid (8.3): `isEmpty` is the answer
      // itself, `nonEmpty` its negation.
      case sel @ Term.Select(call @ Term.Apply.After_4_6_0(Term.Select(_, Term.Name("validate")), Term.ArgClause(Nil, None)), Term.Name(test))
          if test == "isEmpty" || test == "nonEmpty" =>
        Patch.replaceTree(sel, if (test == "isEmpty") call.syntax else s"!${call.syntax}")
    }.asPatch

  /** `standalone = true`, or a standalone flag passed by position: anything but a literal `false`. */
  private def isStandalone(t: Term): Boolean = t match {
    case Term.Assign(Term.Name("standalone"), Lit.Boolean(false)) => false
    case Term.Assign(Term.Name("standalone"), _)                  => true
    case Lit.Boolean(v)                                           => v
    case _                                                        => false
  }

  private def isIdentifierLiteral(t: Term): Boolean = t match {
    case Lit.String(v) => v.nonEmpty && Character.isJavaIdentifierStart(v.head) && v.forall(Character.isJavaIdentifierPart)
    case _             => false
  }

  /** Inside the block of a `form(…)`, `subForm(…)` or `arrayForm(…)`: there the model's type is known. */
  private def insideForm(t: Tree): Boolean = t.parent match {
    case Some(Term.Apply.After_4_6_0(Term.Apply.After_4_6_0(fun, _), _)) if Set("form", "subForm", "arrayForm").contains(lastName(fun)) =>
      true
    case Some(p) => insideForm(p)
    case None    => false
  }

  // ---------------------------------------------------------------------------------------------------------------
  // Renamed names and the by-hand column

  private def renameUses(tree: Tree, renamed: Map[String, String], aliased: Set[String], removed: Seq[Tree]): Patch =
    if (renamed.isEmpty) Patch.empty
    else
      tree.collect {
        case n: Name if removed.exists(r => n.pos.start >= r.pos.start && n.pos.end <= r.pos.end) => Patch.empty
        // `Disposable(f)`: the companion's apply is another method of the new type. Under an alias (see
        // `shadowedRenames`) the alias stays: `Disposable.onClose(f)`.
        case n @ Term.Name(v)
            if renamed.get(v).exists(companionApplies.contains) && !insideImport(n) && n.parent.exists {
              case a: Term.Apply => a.fun eq n
              case _             => false
            } =>
          val owner = if (aliased(v)) v else renamed(v)
          Patch.replaceTree(n, s"$owner.${companionApplies(renamed(v))}")
        // `addDisposable` is rewritten everywhere by the state rules, imported or inherited.
        case n: Name
            if renamed.contains(n.value) && !aliased(n.value) && n.value != "addDisposable" && !insideImport(n) &&
              (n.is[Type.Name] || n.is[Term.Name]) =>
          Patch.replaceTree(n, renamed(n.value))
      }.asPatch

  /** `DomCursor` in `Runtime.mount(c, DomCursor.root(e))`, which the mount rules rewrite to `UiBrowser.render`. */
  private def insideDomRootMount(t: Tree): Boolean = {
    def loop(at: Option[Tree]): Boolean = at match {
      case Some(a: Term.Apply) if domRootOf(a).nonEmpty =>
        val root = a.argClause.values(1).pos
        t.pos.start >= root.start && t.pos.end <= root.end
      case Some(p) => loop(p.parent)
      case None    => false
    }
    loop(t.parent)
  }

  private def insideImport(t: Tree): Boolean = t.parent match {
    case Some(_: Import) => true
    case Some(p)         => insideImport(p)
    case None            => false
  }

  /** The simple names the file imports from 1.1.7 that are gone, with the reason. */
  private def goneNames(tree: Tree): Map[String, String] =
    tree.collect { case importer: Importer if isOld(importer.ref) =>
      importer.importees.collect {
        case Importee.Name(n) if target(importer.ref.syntax + "." + n.value).isInstanceOf[Gone] =>
          n.value -> target(importer.ref.syntax + "." + n.value).asInstanceOf[Gone].why
      }
    }.flatten.toMap

  private def enclosingTemplate(t: Tree): Option[Template] = t.parent match {
    case Some(templ: Template) => Some(templ)
    case Some(_: Template.Body) => t.parent.flatMap(enclosingTemplate)
    case Some(_)                => None
    case None                   => None
  }

  private def reportByHand(tree: Tree): Patch = {
    val gone = goneNames(tree)
    tree.collect {
      // `HydratingCursor.root(…)`: a gone name used as a value, not as a type the cursor rules remove.
      case n @ Term.Name(v) if gone.contains(v) && !insideImport(n) && !insideDomRootMount(n) && !isRootOwner(n) && !n.parent.exists {
            case Term.Select(q, sel) => (q eq n) && renderingQueries.contains(sel.value)
            case _                   => false
          } =>
        byHand(n.pos, s"$v is gone: ${gone(v)}")
      case s @ Term.Select(_, Term.Name("setAlways")) =>
        byHand(s.pos, "setAlways: a write that must notify although the value is equal; Property has none (2.0, 14.2)")
      case s @ Term.Select(q, Term.Name("dispose")) if !q.is[Term.Super] =>
        byHand(s.pos, "dispose(): on a handle it is close() (2.0, 14.2); a component's own dispose() stays")
      // A component's `dispose()` is the kernel's and final (6.5): what an override did goes to `onDispose()`, which runs
      // after the children are disposed, so code that ran before `super.dispose()` runs later now.
      case d @ Defn.Def.After_4_7_3(mods, Term.Name("dispose"), _, _, _)
          if mods.exists(_.is[Mod.Override]) && enclosingTemplate(d).exists(_.inits.exists(_.tpe.syntax.endsWith("Component"))) =>
        byHand(
          d.name.pos,
          "a component's dispose() is final: its clean-up goes to onDispose(), which runs after the children are " +
            "disposed (6.5)"
        )
      case a @ Term.Apply.After_4_6_0(Term.Select(Term.Name("I18nRuntime"), Term.Name("provide")), _) =>
        byHand(
          a.pos,
          "I18nRuntime.provide: a tree's runtime is its root's (6.6); give it to the environment at boot, " +
            "UiBrowser.environment(i18n) or UiServer.environment(i18n), and read it with I18nRuntime.require"
        )
      case a @ Term.Apply.After_4_6_0(Term.Select(Term.Name("I18nRuntime"), Term.Name("managed")), Term.ArgClause(args, _))
          if args.size >= 2 =>
        byHand(
          a.pos,
          "I18nRuntime.managed takes the initial locale now; a URL's is Router.localeOf(url, routerConfig, i18nConfig)"
        )
    }.asPatch
  }

  private def byHand(pos: Position, message: String): Patch = Patch.lint(ByHand(pos, message))

  // ---------------------------------------------------------------------------------------------------------------

  private def split(fqn: String): (String, String) = {
    val i = fqn.lastIndexOf('.')
    (fqn.substring(0, i), fqn.substring(i + 1))
  }

  private def ref(path: String): Term.Ref =
    path.split('.').toList match {
      case head :: tail => tail.foldLeft(Term.Name(head): Term.Ref)((q, n) => Term.Select(q, Term.Name(n)))
      case Nil          => Term.Name(path)
    }
}

object ScalaEeUi {
  private sealed trait Target
  private final case class To(fqn: String) extends Target
  private final case class Gone(why: String) extends Target
  private case object Unchanged extends Target

  /** A line the rule set leaves to the developer, with the reason and the section that explains it. */
  private final case class ByHand(position: Position, message: String) extends Diagnostic {
    override def severity: LintSeverity = LintSeverity.Warning
    override def categoryID: String     = "byHand"
  }
}
