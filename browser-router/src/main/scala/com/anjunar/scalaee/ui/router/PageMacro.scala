package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.AbstractComponent

import java.nio.charset.StandardCharsets.UTF_8

import scala.concurrent.Future
import scala.quoted.*

/** The macros of [[PageContract]] and [[QueryValue]]. They read the contract's methods and their `@At` while the
  * application is compiled and write what one would write by hand: an address from its parts, and a table of routes.
  */
private[router] object PageMacro {

  def address[C: Type](page: Expr[C => Page])(using Quotes): Expr[PageAddress] =
    new PageMacro[C].address(page)

  def table[C: Type](using Quotes): Expr[PageTable[C]] =
    new PageMacro[C].table

  def queryValue[T: Type](using Quotes): Expr[QueryValue[T]] = {
    import quotes.reflect.*

    val record = TypeRepr.of[T].dealias
    val symbol = record.typeSymbol

    if (!symbol.isClassDef || !symbol.flags.is(Flags.Case) || symbol.flags.is(Flags.Module))
      report.errorAndAbort(
        s"QueryValue is derived for a case class; ${record.show} is none. Write it with QueryValue.of."
      )

    val constructor = symbol.primaryConstructor
    val fields      = symbol.caseFields
    val companion   = Ref(symbol.companionModule)

    val written = fields.zipWithIndex.map { (field, index) =>
      record.memberType(field).widenByName.asType match {
        case '[a] =>
          val value = queryValueOf[a](Nil).getOrElse(
            report.errorAndAbort(
              s"The field ${field.name} of ${record.show} cannot stand in a query: there is no given " +
                s"PathValue[${Type.show[a]}] or QueryValue[${Type.show[a]}]."
            )
          )
          val get = Lambda(
            Symbol.spliceOwner,
            MethodType(List("value"))(_ => List(record), _ => TypeRepr.of[a]),
            { case (_, parameters) => Ref(parameters.head.symbol).select(field) }
          ).asExprOf[T => a]
          val default =
            symbol.companionModule.methodMember("$lessinit$greater$default$" + (index + 1)).headOption match {
              case Some(getter) =>
                val call = companion.select(getter).appliedToTypes(record.typeArgs).asExprOf[a]
                '{ Some(() => $call) }
              case None => '{ None }
            }
          '{ new QueryValue.Field[T, a](${ Expr(field.name) }, $get, $default, $value) }
      }
    }

    val make = Lambda(
      Symbol.spliceOwner,
      MethodType(List("values"))(_ => List(TypeRepr.of[IndexedSeq[Any]]), _ => record),
      { case (_, parameters) =>
        val values    = Ref(parameters.head.symbol)
        val arguments = fields.zipWithIndex.map { (field, index) =>
          valueAt(values, index, record.memberType(field).widenByName)
        }
        New(Inferred(record)).select(constructor).appliedToTypes(record.typeArgs).appliedToArgs(arguments)
      }
    ).asExprOf[IndexedSeq[Any] => T]

    '{ QueryValue.record[T](${ Varargs(written) }*)($make) }
  }

  /** `values(index).asInstanceOf[tpe]`: the values were read by the types of the parameters they are for. */
  def valueAt(using
      quotes: Quotes
  )(values: quotes.reflect.Term, index: Int, tpe: quotes.reflect.TypeRepr): quotes.reflect.Term = {
    import quotes.reflect.*
    val value = Select.unique(values, "apply").appliedTo(Literal(IntConstant(index)))
    Select.unique(value, "asInstanceOf").appliedToType(tpe)
  }

  /** How a `T` stands in a query: by a given of the contract's own companions, by its shape, or by a given in reach. */
  private def queryValueOf[T: Type](using
      quotes: Quotes
  )(companions: List[quotes.reflect.Symbol]): Option[Expr[QueryValue[T]]] =
    givenIn[QueryValue[T]](companions)
      .orElse(Type.of[T] match {
        case '[Option[a]] =>
          pathValueOf[a](companions).map(value => '{ QueryValue.optional[a](using $value) }.asExprOf[QueryValue[T]])
        case '[Seq[a]] if quotes.reflect.TypeRepr.of[Seq[a]] =:= quotes.reflect.TypeRepr.of[T] =>
          pathValueOf[a](companions).map(value => '{ QueryValue.repeated[a](using $value) }.asExprOf[QueryValue[T]])
        case _ => None
      })
      .orElse(givenIn[PathValue[T]](companions).map(value => '{ QueryValue.single[T](using $value) }))
      .orElse(Expr.summon[QueryValue[T]])

  private def pathValueOf[T: Type](using
      quotes: Quotes
  )(companions: List[quotes.reflect.Symbol]): Option[Expr[PathValue[T]]] =
    givenIn[PathValue[T]](companions).orElse(Expr.summon[PathValue[T]])

  /** A given of the type `G` that one of the objects `companions` declares. The contract's companion is no part of the
    * type `PathValue[T]`, so the compiler does not look there itself; the links and the routes have to agree on it,
    * wherever they are written.
    */
  private def givenIn[G: Type](using quotes: Quotes)(companions: List[quotes.reflect.Symbol]): Option[Expr[G]] = {
    import quotes.reflect.*

    companions.iterator
      .flatMap { companion =>
        val module = Ref(companion)
        (companion.fieldMembers ++ companion.methodMembers).iterator
          .filter(member => member.flags.is(Flags.Given))
          .map(module.select)
          .filter(_.tpe.widenByName <:< TypeRepr.of[G])
      }
      .nextOption()
      .map(_.asExprOf[G])
  }
}

private final class PageMacro[C: Type](using quotes: Quotes) {
  import quotes.reflect.*

  private val contract     = TypeRepr.of[C]
  private val contractName = contract.typeSymbol.name

  private enum Segment {
    case Word(text: String)
    case Value(name: String)
    case Rest(name: String)

    /** Its place among the segments that other pages have there: a word is more particular than a value. */
    def rank: Int = this match {
      case Word(_)  => 0
      case Value(_) => 1
      case Rest(_)  => 2
    }

    /** Equal for two segments that the same text can match. */
    def shape: String = this match {
      case Word(text) => text
      case Value(_)   => ":"
      case Rest(_)    => "*"
    }

    /** As the router's pattern. */
    def pattern: String = this match {
      case Word(text)  => text
      case Value(name) => s":$name"
      case Rest(_)     => "*"
    }
  }
  import Segment.*

  private final case class Parameter(name: String, tpe: TypeRepr, hasDefault: Boolean, index: Int)

  private final case class Declared(
      method: Symbol,
      segments: List[Segment],
      status: Int,
      inside: Option[String],
      parameters: List[Parameter]
  ) {
    def name: String    = method.name
    def title: String   = s"$contractName.$name"
    def path: String    = segments.map(_.pattern).mkString("/", "/", "")
    def shape: String   = segments.map(_.shape).mkString("/", "/", "")

    def inPath: Set[String] =
      segments.collect { case Value(name) => name; case Rest(name) => name }.toSet
  }

  // The address of one page.

  def address(page: Expr[C => Page]): Expr[PageAddress] = {
    def notACall(): Nothing =
      report.errorAndAbort(
        s"An address is a call of one page of $contractName, such as $contractName(_.post(slug)).",
        page
      )

    val (contractParameter, body) = strip(page.asTerm) match {
      case Lambda(List(parameter), body) => (parameter.symbol, body)
      case _                             => notACall()
    }

    def valuesOf(statements: List[Statement]): List[ValDef] =
      statements.collect { case value: ValDef => value }

    // `_.post(slug)` stands where a `Page` is expected, a function of the route's context, so the compiler has written
    // `context ?=> _.post(slug)(using context)`; values that it evaluates first, for arguments given by name, are in a
    // block around the call.
    def call(term: Term, contexts: Set[Symbol], values: List[ValDef]): (Term, List[ValDef]) =
      strip(term) match {
        case Lambda(List(context), inner)                                             =>
          call(inner, contexts + context.symbol, values)
        case Block(statements, inner) if valuesOf(statements).size == statements.size =>
          call(inner, contexts, values ++ valuesOf(statements))
        case Apply(Select(inner, "apply"), List(context)) if contexts(context.symbol) =>
          call(inner, contexts, values)
        case other                                                                    =>
          (other, values)
      }

    def flatten(term: Term, arguments: List[Term]): (Symbol, List[Term]) =
      strip(term) match {
        case Apply(function, more) => flatten(function, more ++ arguments)
        case select @ Select(receiver, _) if strip(receiver).symbol == contractParameter && select.symbol.isDefDef =>
          (select.symbol, arguments)
        case _ => notACall()
      }

    val (called, values)    = call(body, Set.empty, Nil)
    val (method, arguments) = flatten(called, Nil)
    val declared            = read(method)

    def isDefault(argument: Term): Boolean =
      strip(argument) match {
        case Apply(function, _)     => isDefault(function)
        case Select(receiver, name) => strip(receiver).symbol == contractParameter && name.contains("$default$")
        case reference: Ident       =>
          values.exists(value => value.symbol == reference.symbol && value.rhs.exists(isDefault))
        case _                      => false
      }

    val present = declared.parameters.zip(arguments).collect { case (parameter, argument) if !isDefault(argument) =>
      parameter.name -> (parameter, argument)
    }.toMap

    val title = Expr(declared.title)

    val path =
      if (declared.segments.isEmpty) List(Expr("/"))
      else
        merged(declared.segments.flatMap {
          case Word(text)  => List(Left("/" + encode(text)))
          case Value(name) =>
            val (parameter, argument) = present.getOrElse(name, noDefaultInPath(declared, name))
            parameter.tpe.asType match {
              case '[t] =>
                val value = pathValue[t](declared, parameter)
                val text  = '{ PageAddress.segment[t]($title, ${ Expr(name) }, ${ argument.asExprOf[t] }, $value) }
                List(Left("/"), Right(text))
            }
          case Rest(name) =>
            val (_, argument) = present.getOrElse(name, noDefaultInPath(declared, name))
            List(Left("/"), Right('{ PageAddress.rest($title, ${ Expr(name) }, ${ argument.asExprOf[String] }) }))
        })

    val query = declared.parameters.filterNot(parameter => declared.inPath(parameter.name)).flatMap { parameter =>
      present.get(parameter.name).map { (_, argument) =>
        parameter.tpe.asType match {
          case '[t] =>
            val value = queryValue[t](declared, parameter)
            '{ $value.write(${ Expr(parameter.name) }, ${ argument.asExprOf[t] }) }
        }
      }
    }

    val address = '{ PageAddress.of(${ Varargs(path) }*)(${ Varargs(query) }*) }.asTerm
    val kept    = values.filterNot(_.rhs.exists(isDefault))
    val result  = if (kept.isEmpty) address else Block(kept, address)

    // The page itself is not there where a link is made: `_.post(_.slug)` has nothing to ask.
    val usesPage = new TreeAccumulator[Boolean] {
      def foldTree(found: Boolean, tree: Tree)(owner: Symbol): Boolean =
        found || (tree match {
          case reference: Ident if reference.symbol == contractParameter => true
          case _                                                         => foldOverTree(found, tree)(owner)
        })
    }
    if (usesPage.foldTree(false, result)(Symbol.spliceOwner)) notACall()

    result.changeOwner(Symbol.spliceOwner).asExprOf[PageAddress]
  }

  private def noDefaultInPath(declared: Declared, name: String): Nothing =
    report.errorAndAbort(s"${declared.title} needs a value for $name: it is part of the path ${declared.path}.")

  private def strip(term: Term): Term =
    term match {
      case Inlined(_, Nil, inner) => strip(inner)
      case Typed(inner, _)        => strip(inner)
      case Block(Nil, inner)      => strip(inner)
      case NamedArg(_, inner)     => strip(inner)
      case other                  => other
    }

  /** Neighbouring literals as one. */
  private def merged(parts: List[Either[String, Expr[String]]]): List[Expr[String]] =
    parts
      .foldLeft(List.empty[Either[String, Expr[String]]]) {
        case (Left(before) :: rest, Left(text)) => Left(before + text) :: rest
        case (all, part)                        => part :: all
      }
      .reverse
      .map(_.fold(Expr(_), identity))

  /** A word of a path as an address has it (RFC 3986, 3.3). Its own code, since it runs in the compiler. */
  private def encode(text: String): String =
    text
      .getBytes(UTF_8)
      .iterator
      .map { byte =>
        val char = byte.toChar
        if (byte > 0 && (char.isLetterOrDigit || "-._~!$&'()*+,;=:@".contains(char))) char.toString
        else f"%%${byte & 0xff}%02X"
      }
      .mkString

  // The routes of all pages.

  def table: Expr[PageTable[C]] = {
    val isPage   = (method: Symbol) => method.annotations.exists(_.tpe <:< TypeRepr.of[At])
    val methods  = contract.typeSymbol.methodMembers
    // The compiler lists members in no particular order; a message names two pages as they stand in the contract.
    val declared = methods.filter(isPage).map(read).sortBy(page => (page.method.pos.fold(Int.MaxValue)(_.start), page.name))

    if (declared.isEmpty)
      report.errorAndAbort(s"$contractName has no page: a page is a method with @At(\"/path\") that answers a Page.")

    methods
      .filter(method => method.flags.is(Flags.Deferred) && !isPage(method) && resultOf(method) <:< TypeRepr.of[Page])
      .foreach { method =>
        report.errorAndAbort(s"The page $contractName.${method.name} has no address: it lacks @At(\"/path\").")
      }

    val byName = declared.groupBy(_.name)

    def parent(page: Declared): Option[Declared] =
      page.inside.map { name =>
        byName.get(name) match {
          case Some(List(outer)) if outer.method != page.method =>
            if (!page.segments.startsWith(outer.segments))
              report.errorAndAbort(
                s"${page.title} stands inside ${outer.title}, so its path has to begin with ${outer.path}; " +
                  s"it is ${page.path}."
              )
            outer
          case Some(many) if many.size > 1 =>
            report.errorAndAbort(
              s"${page.title} stands inside \"$name\", and $contractName has ${many.size} pages of that name."
            )
          case _ =>
            report.errorAndAbort(s"${page.title} stands inside \"$name\", which is no other page of $contractName.")
        }
      }

    val parents = declared.map(page => page.method -> parent(page)).toMap

    def outer(page: Declared): List[Declared] = {
      def up(current: Declared, seen: List[Declared]): List[Declared] =
        parents(current.method) match {
          case Some(next) if seen.exists(_.method == next.method) =>
            report.errorAndAbort(s"${page.title} stands inside itself.")
          case Some(next) => up(next, next :: seen)
          case None       => seen
        }
      up(page, List(page)).filterNot(_.method == page.method)
    }

    // The same address is two pages' only where one stands in the other, as its first content.
    declared.combinations(2).foreach {
      case List(one, other)
          if one.shape == other.shape && !outer(one).exists(_.method == other.method) &&
            !outer(other).exists(_.method == one.method) =>
        report.errorAndAbort(
          s"${one.title} and ${other.title} have the same address: ${one.path} and ${other.path} fit the same paths."
        )
      case _ => ()
    }

    // The body stands in a function, since the contract's companion is being made while it makes its table, and may
    // hold the givens that the routes read with.
    val routes = Lambda(
      Symbol.spliceOwner,
      MethodType(List("pages"))(_ => List(contract), _ => TypeRepr.of[Seq[Route]]),
      { case (owner, parameters) =>
        val outermost = declared.filter(page => parents(page.method).isEmpty)
        this.routes(outermost, declared, parents, Ref(parameters.head.symbol)).asTerm.changeOwner(owner)
      }
    ).asExprOf[C => Seq[Route]]

    '{ new PageTable[C]($routes) }
  }

  private def routes(
      pages: List[Declared],
      all: List[Declared],
      parents: Map[Symbol, Option[Declared]],
      target: Term
  ): Expr[Seq[Route]] = {
    val written = pages.sorted(using byParticularity).map { page =>
      val from     = parents(page.method).map(_.segments.size).getOrElse(0)
      val pattern  = page.segments.drop(from).map(_.pattern).mkString("/")
      val path     = if (from == 0) s"/$pattern" else pattern
      val children = all.filter(inner => parents(inner.method).exists(_.method == page.method))
      route(page, path, routes(children, all, parents, target), target)
    }
    '{ Seq[Route](${ Varargs(written) }*) }
  }

  /** What a request is compared with first: a word before a value, a value before the rest of a path, and a longer path
    * before the one it begins with, whose page may have others inside.
    */
  private val byParticularity: Ordering[Declared] = (one, other) => {
    val first = one.segments.zip(other.segments).iterator.map { (a, b) =>
      val byRank = a.rank.compare(b.rank)
      if (byRank != 0) byRank else a.shape.compare(b.shape)
    }
    first.find(_ != 0).getOrElse(other.segments.size.compare(one.segments.size))
  }

  private def route(page: Declared, path: String, children: Expr[Seq[Route]], target: Term): Expr[Route] = {
    val parameters = page.parameters.map { parameter =>
      val name = Expr(parameter.name)
      if (page.segments.contains(Rest(parameter.name))) '{ PageContract.restOfPath }
      else
        parameter.tpe.asType match {
          case '[t] if page.inPath(parameter.name) =>
            '{ PageContract.inPath[t]($name, ${ pathValue[t](page, parameter) }) }
          case '[t] =>
            val default =
              if (parameter.hasDefault) {
                val getter = contract.typeSymbol.methodMember(s"${page.name}$$default$$${parameter.index + 1}").head
                val call   = target.select(getter).asExprOf[t]
                '{ Some(() => $call) }
              } else '{ None }
            '{ PageContract.inQuery[t]($name, ${ queryValue[t](page, parameter) }, $default) }
        }
    }

    // (context, values) => pages.post(values(0).asInstanceOf[String])(using context)
    val call = Lambda(
      Symbol.spliceOwner,
      MethodType(List("context", "values"))(
        _ => List(TypeRepr.of[RouteContext], TypeRepr.of[IndexedSeq[Any]]),
        _ => TypeRepr.of[Future[AbstractComponent]]
      ),
      { case (_, lambdaParameters) =>
        val List(context, values) = lambdaParameters.map(parameter => Ref(parameter.symbol)): @unchecked
        val arguments             = page.parameters.map { parameter =>
          PageMacro.valueAt(values, parameter.index, parameter.tpe)
        }
        // `def account: Page` has no list, `def post(slug: String): Page` one.
        val answered = target.select(page.method).appliedToArgss(page.method.paramSymss.map(_ => arguments))
        Select.unique(answered, "apply").appliedTo(context)
      }
    ).asExprOf[(RouteContext, IndexedSeq[Any]) => Future[AbstractComponent]]

    '{ PageContract.route(${ Expr(path) }, ${ Expr(page.status) }, $children, ${ Varargs(parameters) }*)($call) }
  }

  // The contract.

  /** The page that a method declares. */
  private def read(method: Symbol): Declared = {
    val title = s"$contractName.${method.name}"

    def refuse(why: String): Nothing =
      report.errorAndAbort(s"$title: $why")

    val annotation = method.annotations
      .find(_.tpe <:< TypeRepr.of[At])
      .getOrElse(refuse("the method is no page, it lacks @At(\"/path\")."))

    val (pathArgument, status, inside) = annotation match {
      case Apply(_, arguments) =>
        // The annotation's arguments in the constructor's order; one given by name may come out of it.
        val names    = List("path", "status", "inside")
        val byName   = arguments.zipWithIndex.map {
          case (NamedArg(name, value), _) => name         -> value
          case (value, index)             => names(index) -> value
        }.toMap
        (byName.get("path"), byName.get("status"), byName.get("inside"))
      case _ => refuse("@At needs a path.")
    }

    def constant[A](argument: Option[Term], default: Option[A])(read: PartialFunction[Any, A]): A =
      argument.map(strip).filterNot(_.symbol.name.contains("$default$")) match {
        case None       => default.getOrElse(refuse("@At needs a path."))
        case Some(term) =>
          val value = (term, term.tpe.widenTermRefByName.dealias) match {
            case (Literal(constant), _)      => Some(constant.value)
            case (_, ConstantType(constant)) => Some(constant.value)
            case _                           => None
          }
          value.collect(read).getOrElse(refuse("the arguments of @At have to be literals."))
      }

    val path   = constant(pathArgument, None) { case text: String => text }
    val code   = constant(status, Some(200)) { case number: Int => number }
    val within = constant(inside, Some("")) { case text: String => text }

    if (code != 200 && (code < 400 || code > 599))
      refuse(s"a page answers with 200, an error page with a 4xx or 5xx, not with $code.")

    val segments = segmentsOf(path, refuse)

    if (!(resultOf(method) <:< TypeRepr.of[Page]))
      refuse(s"a page answers a Page, not ${resultOf(method).show}.")

    val lists = method.paramSymss
    if (lists.exists(_.exists(_.isTypeParam))) refuse("a page has no type parameters.")
    if (lists.exists(_.exists(parameter => parameter.flags.is(Flags.Given) || parameter.flags.is(Flags.Implicit))))
      refuse("a page has no using parameters; what it works with belongs to the implementation.")
    if (lists.size > 1) refuse("a page has one list of parameters.")

    val types      = parameterTypes(contract.memberType(method))
    val parameters = lists.flatten.zip(types).zipWithIndex.map { case ((parameter, tpe), index) =>
      Parameter(parameter.name, tpe.widenByName, parameter.flags.is(Flags.HasDefault), index)
    }
    val names      = parameters.map(_.name).toSet

    segments.foreach {
      case Value(name) if !names(name) =>
        refuse(s"the path $path has :$name, and the method has no parameter of that name.")
      case Rest(name)                  =>
        val parameter = parameters
          .find(_.name == name)
          .getOrElse(refuse(s"the path $path has *$name, and the method has no parameter of that name."))
        if (!(parameter.tpe =:= TypeRepr.of[String])) refuse(s"$name is the rest of the path, so it is a String.")
      case _ => ()
    }

    val declared = Declared(method, segments, code, Option(within).filter(_.nonEmpty), parameters)

    parameters.find(parameter => parameter.hasDefault && declared.inPath(parameter.name)).foreach { parameter =>
      refuse(s"${parameter.name} is part of the path $path, so it has no default.")
    }

    declared
  }

  private def segmentsOf(path: String, refuse: String => Nothing): List[Segment] = {
    if (!path.startsWith("/")) refuse(s"the path \"$path\" has to begin with /.")
    if (path == "/") Nil
    else {
      val texts    = path.drop(1).split("/", -1).toList
      val segments = texts.zipWithIndex.map { (text, index) =>
        def name(kind: String): String = {
          val name = text.drop(1)
          if (name.isEmpty || !name.forall(char => Character.isJavaIdentifierPart(char)))
            refuse(s"in the path \"$path\", $kind$name names no parameter.")
          name
        }
        if (text.isEmpty) refuse(s"the path \"$path\" has an empty segment; it ends without a /.")
        else if (text.startsWith(":")) Value(name(":"))
        else if (text.startsWith("*")) {
          if (index != texts.size - 1) refuse(s"in the path \"$path\", $text is the rest of the path and stands last.")
          Rest(name("*"))
        } else if (text == "." || text == ".." || text.exists(isNoPlainCharacter))
          refuse(s"the path \"$path\" is written as it reads: no query, no fragment, nothing encoded, no space.")
        else Word(text)
      }
      val names = segments.collect { case Value(name) => name; case Rest(name) => name }
      names.diff(names.distinct).headOption.foreach(name => refuse(s"the path \"$path\" has $name twice."))
      segments
    }
  }

  private def isNoPlainCharacter(char: Char): Boolean =
    "?#%\\*".contains(char) || char.isWhitespace || char.isControl

  private def parameterTypes(tpe: TypeRepr): List[TypeRepr] =
    tpe match {
      case MethodType(_, types, result) => types ++ parameterTypes(result)
      case _                            => Nil
    }

  private def resultOf(method: Symbol): TypeRepr = {
    def result(tpe: TypeRepr): TypeRepr =
      tpe match {
        case MethodType(_, _, inner) => result(inner)
        case PolyType(_, _, inner)   => result(inner)
        case ByNameType(inner)       => result(inner)
        case other                   => other
      }
    result(contract.memberType(method))
  }

  /** Where the contract declares givens for its types: its companion, and that of the trait the method comes from. */
  private def companions(page: Declared): List[Symbol] =
    List(contract.typeSymbol, page.method.owner).distinct.map(_.companionModule).filter(_.exists)

  private def pathValue[T: Type](page: Declared, parameter: Parameter): Expr[PathValue[T]] =
    PageMacro
      .pathValueOf[T](companions(page))
      .getOrElse(
        report.errorAndAbort(
          s"${page.title}: a path cannot carry ${parameter.name}: ${Type.show[T]}. It needs a given " +
            s"PathValue[${Type.show[T]}], in the type's companion or in that of $contractName."
        )
      )

  private def queryValue[T: Type](page: Declared, parameter: Parameter): Expr[QueryValue[T]] =
    PageMacro
      .queryValueOf[T](companions(page))
      .getOrElse(
        report.errorAndAbort(
          s"${page.title}: a query cannot carry ${parameter.name}: ${Type.show[T]}, and the path ${page.path} does " +
            s"not name it. It needs a given QueryValue[${Type.show[T]}] or PathValue[${Type.show[T]}], in the type's " +
            s"companion or in that of $contractName."
        )
      )
}
