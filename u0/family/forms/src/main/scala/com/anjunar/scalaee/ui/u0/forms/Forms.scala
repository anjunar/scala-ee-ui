package com.anjunar.scalaee.ui.u0.forms

import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyListProperty, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.property.path.{PathStep, PropertyPath}
import com.anjunar.scalaee.property.resolution.{LogicalProperty, PropertyResolver, ResolvedPath}
import com.anjunar.scalaee.reflection.{Type, TypeToken}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.u0.dom.*
import org.scalajs.dom

// U0's forms over Scala EE Property (scalajs-ui 2.0, 7.2): a field is a typed selector, turned into a `PropertyPath` at
// compile time and resolved by the engine; the control's holder is bound to the model's holder. Throwaway code: one
// member per selector, text controls only, the converter chosen at run time from the path's value type (7.3 is U2's).

/** What forms find in the tree (2.0, 6.2): the resolver, and what a form shows below a field. */
final class FormSupport(val resolver: PropertyResolver, val feedback: FieldFeedback)

object FormSupport:
  val context: Context[FormSupport] = Context.create("form support")

/** Messages for a form's fields: validation, when a program installs it (2.0, 8). */
trait FieldFeedback:
  /** Called when a form is composed for `model`; gives the messages of a field by its name. */
  def attach(model: AnyRef, owner: AbstractComponent): String => Option[ReadOnlyListProperty[String]]

object FieldFeedback:
  val none: FieldFeedback = (_, _) => _ => None

/** A text control's conversion of a model value. */
trait Converter:
  def format(value: Any): String
  def parse(text: String, current: Any): Any

object Converter:
  private val string = summon[TypeToken[String]].tpe
  private val int    = summon[TypeToken[Int]].tpe

  val text: Converter = new Converter:
    def format(value: Any): String              = if value == null then "" else value.toString
    def parse(text: String, current: Any): Any  = text

  val integer: Converter = new Converter:
    def format(value: Any): String              = value.toString
    def parse(text: String, current: Any): Any  = text.trim.toIntOption.getOrElse(current)

  def forType(tpe: Type): Converter =
    if tpe == string then text
    else if tpe == int then integer
    else throw new IllegalArgumentException(s"no converter for ${tpe.show}")

/** A form for a model of type `M`: a `<form>` element, the model, and the messages of its fields. */
final class Form[M](val model: M, val token: TypeToken[M]) extends DomElement("form") with DomContainer:
  def containerNode: dom.Node = element

  private var support: FormSupport                                       = null
  private var messages: String => Option[ReadOnlyListProperty[String]] = _ => None

  override def compose(): Unit =
    listen("submit")(_.preventDefault())
    support = FormSupport.context.inject(using this).getOrElse(throw new IllegalStateException("no FormSupport in the tree"))
    messages = support.feedback.attach(model.asInstanceOf[AnyRef], this)

  /** The writable scalar the one-step path names, and its name. */
  private def scalar(path: PropertyPath[M, ?]): (LogicalProperty.Scalar[Any], ResolvedPath[M, ?]) =
    val resolved = support.resolver.resolve(path)
    if resolved.steps.size != 1 then throw new IllegalArgumentException(s"${path.render}: one member per field; nest with subForm")
    resolved.steps.head.property match
      case Some(s: LogicalProperty.Scalar[?]) if s.isWritable => (s.asInstanceOf[LogicalProperty.Scalar[Any]], resolved)
      case other => throw new IllegalArgumentException(s"${path.render}: ${other.fold("no property")(_.describe)} is no writable scalar")

  def textField(path: PropertyPath[M, ?], body: TextInput ?=> Unit)(using parent: AbstractComponent): TextInput =
    val (p, resolved) = scalar(path)
    val holder        = p.writable(model.asInstanceOf[Any]).get
    val converter     = Converter.forType(resolved.valueType)
    var control: TextInput = null
    DslLayer.child(new Div) {
      classes("field")
      label { text(p.name) }
      control = textInput {
        summon[TextInput].element.setAttribute("name", p.name)
        body
      }
      AbstractComponent.own(control.value.bindBidirectional[Any](holder, t => converter.parse(t, holder.get), converter.format))
      messages(p.name).foreach(ms => foreach(ms)(m => span { classes("error"); text(m) }))
    }
    control

  def nested[N](path: PropertyPath[M, ?], body: Form[N] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[N]): Unit =
    val (p, _) = scalar(path)
    val value  = p.get(model.asInstanceOf[Any]).asInstanceOf[N]
    DslLayer.child(new Form[N](value, token))(body)

  def rows[N](path: PropertyPath[M, ?], body: Form[N] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[N]): Unit =
    val resolved = support.resolver.resolve(path)
    val list = resolved.steps.head.property match
      case Some(l: LogicalProperty.ListOf[?]) => l.asInstanceOf[LogicalProperty.ListOf[Any]].instance(model.asInstanceOf[Any])
      case other => throw new IllegalArgumentException(s"${path.render}: ${other.fold("no property")(_.describe)} is no list")
    foreach(list.asInstanceOf[ReadOnlyListProperty[N]])(row => DslLayer.child(new Form[N](row, token))(body))

// ------------------------------------------------------------------------------------------------------------------ DSL

/** A form for `model`; its block finds it as `Form[M]`. */
def form[M](model: M)(body: Form[M] ?=> Unit)(using parent: AbstractComponent, token: TypeToken[M]): Form[M] =
  DslLayer.child(new Form[M](model, token))(body)

/** A text field for the member the selector names, in the innermost form in scope (A-U2). */
inline def input[M](using form: Form[M])(inline selector: M => Any)(body: TextInput ?=> Unit)(using parent: AbstractComponent): TextInput =
  form.textField(PropertyPath[M](selector)(using form.token), body)

/** The shape 2.0 writes down in 7.2: `def input[M, V](using Form[M])(inline selector: M => …)`. */
inline def input2[M, V](using form: Form[M])(inline selector: M => V)(body: TextInput ?=> Unit)(using parent: AbstractComponent): TextInput =
  form.textField(PropertyPath[M](selector)(using form.token), body)

/** A form for the object a scalar holds. */
inline def subForm[M, N](using form: Form[M])(inline selector: M => ReadOnlyProperty[N])(body: Form[N] ?=> Unit)(
    using parent: AbstractComponent, token: TypeToken[N]
): Unit =
  form.nested[N](PropertyPath[M](selector)(using form.token), body)

/** A form per element of a list property. */
inline def arrayForm[M, N](using form: Form[M])(inline selector: M => ReadOnlyListProperty[N])(body: Form[N] ?=> Unit)(
    using parent: AbstractComponent, token: TypeToken[N]
): Unit =
  form.rows[N](PropertyPath[M](selector)(using form.token), body)
