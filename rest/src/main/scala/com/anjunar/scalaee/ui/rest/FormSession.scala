package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{JsonMapper, View}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.rs.WebApplicationException
import com.anjunar.scalaee.rs.client.Cancellation
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.forms.{FormController, ServerViolation, ServerViolationException}

import scala.concurrent.Future
import scala.util.{Failure, Success, Try}

/** A form's model and the document it was loaded from (2.0, 9.5; UI5, D9). A session sends the whole document through
  * its view (A-U8), as the owner's form of a save sends the whole object (the stack plan's A-RS11; 11.4); the answer is
  * merged into the model, so holders keep their identity and bindings, live validation and focus survive (2.0, 9.4).
  */
final class FormSession[M](val model: M, mapper: JsonMapper, view: View[M])(using token: TypeToken[M]):
  private var baseline: Json = document

  /** The model as the view writes it now. */
  def document: Json = mapper.write(model, view)

  /** Whether the model differs from the document it was loaded from or last saved as. */
  def isChanged: Boolean = document != baseline

  /** Sends the document as a call of `component` (D5) and merges the answer into the model: the baseline is then the
    * answer, and `form`'s server violations are removed. A refusal with violations (a problem document's `errors`,
    * JAX-RS 11.6) fails with a `ServerViolationException` and is shown on `form`.
    */
  def submit(send: (Json, Cancellation) => Future[Json], form: FormController | Null = null)(using
      component: AbstractComponent
  ): Future[M] =
    val sent = document
    Calls.callTry(c => send(sent, c)) {
      case Success(answer) =>
        val _ = mapper.merge(answer, model, view)
        baseline = document
        if form != null then form.clearErrors()
        model
      case Failure(error) =>
        ServerViolations.of(error) match
          case Some(violations) =>
            if form != null then form.setServerViolations(violations)
            throw new ServerViolationException(violations)
          case None => throw error
    }

  /** Merges the baseline back into the model: the user's changes are undone. */
  def reset(): Unit =
    val _ = mapper.merge(baseline, model, view)

  /** Takes `document` as the new baseline, after the model was loaded again. */
  def accept(): Unit = baseline = document

/** The server's violations in a refusal (2.0, 8.4; JAX-RS 11.6): a problem document whose member `errors` holds the
  * mapper's problems (its 14.3), each with a path of names and indexes, a message and, for a violation, its template,
  * constraint and parameters.
  */
object ServerViolations:

  /** The violations `error` carries, if it is a refusal with a problem document that has any. */
  def of(error: Throwable): Option[Seq[ServerViolation]] = error match
    case refused: WebApplicationException if refused.response.hasEntity =>
      Try(refused.response.readEntity[Json]).toOption.flatMap(fromDocument)
    case _ => None

  def fromDocument(document: Json): Option[Seq[ServerViolation]] = document match
    case problem: Json.Obj =>
      problem.get("errors") match
        case Some(Json.Arr(items)) =>
          val violations = items.collect { case item: Json.Obj => violation(item) }
          Option.when(violations.nonEmpty)(violations)
        case _ => None
    case _ => None

  private def violation(item: Json.Obj): ServerViolation =
    def text(name: String): Option[String] = item.get(name).collect { case Json.Str(s) => s }
    val path = item.get("path") match
      case Some(Json.Arr(steps)) =>
        steps.collect {
          case Json.Str(name)                    => name
          case n: Json.Num if n.isIntegerLexeme => n.toBigDecimal.toInt
        }
      case _ => Vector.empty
    val parameters = item.get("parameters") match
      case Some(o: Json.Obj) => o.fields.map((k, v) => k -> value(v)).toMap
      case _                 => Map.empty[String, Any]
    ServerViolation(path, text("message").getOrElse(""), text("template"), text("constraint"), parameters)

  private def value(json: Json): Any = json match
    case Json.Str(s)                      => s
    case Json.Bool(b)                     => b
    case n: Json.Num if n.isIntegerLexeme => Try(n.toBigDecimal.toIntExact).getOrElse(n.toBigDecimal)
    case n: Json.Num                      => n.toBigDecimal
    case Json.Null                        => null
    case other                            => other.render
