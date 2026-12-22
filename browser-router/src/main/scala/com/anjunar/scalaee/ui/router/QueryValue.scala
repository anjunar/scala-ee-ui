package com.anjunar.scalaee.ui.router

import scala.annotation.implicitNotFound

/** How a value stands in an address's query.
  *
  * A type with a [[PathValue]] is one parameter, an `Option` of it one that may be missing, a `Seq` of it one that
  * repeats. A case class `derives QueryValue`: every field is a parameter of its name, and a field at its default stays
  * out of the address. A type with rules of its own is written with [[QueryValue.of]].
  */
@implicitNotFound(
  "A query cannot carry a ${T}: there is no given QueryValue[${T}] or PathValue[${T}]. A case class `derives QueryValue`."
)
trait QueryValue[T] {

  /** The names in the query of a parameter called `name`: itself, or the fields' for a type of several. */
  def names(name: String): Seq[String]

  def write(name: String, value: T): Seq[(String, String)]

  /** `None` where the query does not say a `T`: the address then is not the page's, and the router answers with its
    * page for "not found". An exception is the page's failure instead, as if its loader had thrown it.
    */
  def read(name: String, query: QueryParams): Option[T]

  /** Whether the query says anything about the parameter. Where it does not, the parameter's default counts. */
  def isIn(name: String, query: QueryParams): Boolean =
    names(name).exists(query.contains)
}

object QueryValue {

  /** A type of several parameters, `names`, that the application writes and reads itself. */
  def of[T](names: String*)(write: T => Seq[(String, String)])(read: QueryParams => Option[T]): QueryValue[T] =
    new Written(names, write, read)

  /** A case class whose every field is a parameter. */
  inline def derived[T]: QueryValue[T] =
    ${ PageMacro.queryValue[T] }

  given single[T](using value: PathValue[T]): QueryValue[T] =
    new Single(value)

  given optional[T](using value: PathValue[T]): QueryValue[Option[T]] =
    new Optional(new Single(value))

  given repeated[T](using value: PathValue[T]): QueryValue[Seq[T]] =
    new Repeated(value)

  /** A field of a case class; what [[derived]] writes for it. */
  final class Field[T, A](
      private[router] val name: String,
      private[router] val get: T => A,
      private[router] val default: Option[() => A],
      private[router] val value: QueryValue[A]
  )

  /** What [[derived]] makes of a case class. */
  def record[T](fields: Field[T, ?]*)(make: IndexedSeq[Any] => T): QueryValue[T] =
    new Record(fields, make)

  /** The parameter's value: the query's, or the default where the query says nothing about it. */
  private[router] def readOr[T](
      value: QueryValue[T],
      name: String,
      query: QueryParams,
      default: Option[() => T]
  ): Option[T] =
    default match {
      case Some(missing) if !value.isIn(name, query) => Some(missing())
      case _                                         => value.read(name, query)
    }

  private final class Single[T](value: PathValue[T]) extends QueryValue[T] {
    def names(name: String): Seq[String] = Seq(name)

    def write(name: String, content: T): Seq[(String, String)] = Seq(name -> value.write(content))

    def read(name: String, query: QueryParams): Option[T] = query.get(name).flatMap(value.read)

    // A form without a script sends an empty field too (`?page=`). For a type that has no empty text, that is nothing.
    override def isIn(name: String, query: QueryParams): Boolean =
      query.get(name).exists(text => text.nonEmpty || value.read(text).nonEmpty)
  }

  private final class Optional[T](value: Single[T]) extends QueryValue[Option[T]] {
    def names(name: String): Seq[String] = value.names(name)

    def write(name: String, content: Option[T]): Seq[(String, String)] = content.toSeq.flatMap(value.write(name, _))

    def read(name: String, query: QueryParams): Option[Option[T]] =
      if (value.isIn(name, query)) value.read(name, query).map(Some(_))
      else Some(None)

    override def isIn(name: String, query: QueryParams): Boolean = value.isIn(name, query)
  }

  private final class Repeated[T](value: PathValue[T]) extends QueryValue[Seq[T]] {
    def names(name: String): Seq[String] = Seq(name)

    def write(name: String, content: Seq[T]): Seq[(String, String)] = content.map(name -> value.write(_))

    def read(name: String, query: QueryParams): Option[Seq[T]] = {
      val read = query.getAll(name).map(value.read)
      Option.when(read.forall(_.nonEmpty))(read.flatten)
    }
  }

  private final class Record[T](fields: Seq[Field[T, ?]], make: IndexedSeq[Any] => T) extends QueryValue[T] {
    def names(name: String): Seq[String] = fields.flatMap(field => field.value.names(field.name))

    def write(name: String, content: T): Seq[(String, String)] = fields.flatMap(written(_, content))

    private def written[A](field: Field[T, A], content: T): Seq[(String, String)] = {
      val value = field.get(content)
      if (field.default.exists(_() == value)) Nil
      else field.value.write(field.name, value)
    }

    def read(name: String, query: QueryParams): Option[T] = {
      val values = fields.iterator.map(readField(_, query)).toVector
      Option.when(values.forall(_.nonEmpty))(make(values.flatten))
    }

    private def readField[A](field: Field[T, A], query: QueryParams): Option[Any] =
      readOr(field.value, field.name, query, field.default)

    override def isIn(name: String, query: QueryParams): Boolean =
      fields.exists(field => field.value.isIn(field.name, query))
  }

  private final class Written[T](
      all: Seq[String],
      to: T => Seq[(String, String)],
      from: QueryParams => Option[T]
  ) extends QueryValue[T] {
    def names(name: String): Seq[String]                     = all
    def write(name: String, value: T): Seq[(String, String)] = to(value)
    def read(name: String, query: QueryParams): Option[T]    = from(query)
  }
}
