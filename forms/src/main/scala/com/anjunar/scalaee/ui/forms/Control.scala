package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyListProperty, ReadOnlyProperty, Subscription, Tracking, computed}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.{AbstractComponent, ValueControl}
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.i18n.{I18n, I18nLocale, I18nRuntime, LocaleFallback, RuntimeMessage}
import com.anjunar.scalaee.validation.Violation

import scala.concurrent.Future
import scala.util.{Failure, Success}

/** A form's control on any platform (2.0, 7.5 and 8; D1): its name, its value, whether the user touched it, its checks,
  * and what it shows.
  *
  * What it shows is one derived value, `messages` (2.0, 8.3; D8): the server's violations, then, while the control is
  * dirty or `validate()` forced it and while it is editable (a read-only control is not the user's to fix, as in 1.x),
  * live validation's violations of its member, its converter's message and its checks' messages, each rendered in the
  * tree's locale (D9). Nothing outside writes it; a change of the locale renders again.
  */
trait Control[V] extends Editable { self: AbstractComponent =>

  def name: String

  /** The control's value. */
  def value: ReadOnlyProperty[V]

  def valueProperty: ReadOnlyProperty[V] = value

  val focusedProperty: Property[Boolean] = Property(false)

  /** The user changed the value: the control shows its own messages from now on (2.0, 7.5). */
  val dirtyProperty: Property[Boolean] = Property(false)

  /** `validate()` asked for the control's own messages before the user touched it. */
  val forcedProperty: Property[Boolean] = Property(false)

  /** Client-only checks of the value (2.0, 8.5; D11). */
  val checks: ListProperty[Check[V]] = ListProperty()

  /** How the form binds this control: set by the typed and named DSLs before the control is mounted. */
  private[forms] var fieldBinding: FieldBinding | Null = null

  private val serverViolations    = Property(Vector.empty[ServerViolation])
  private val liveViolations      = Property(Option.empty[ReadOnlyListProperty[Violation]])
  private val inheritedViolations = Property(Vector.empty[(Vector[Any], ReadOnlyListProperty[Violation])])
  private val conversionMessage   = Property(Option.empty[RuntimeMessage])
  private val checkMessages     = Property(Vector.empty[RuntimeMessage])
  private var serverUntilEdit   = Subscription.empty
  private var checkRun          = 0
  private var support: FormSupport | Null = null

  /** What the control shows, in the tree's locale. */
  final val messages: ReadOnlyProperty[Vector[String]] = computed {
    val runtime = Control.runtime(self)
    val locale  = runtime.trackedLocale
    val server  = serverViolations().map(v => Control.resolve(runtime, locale, I18n.literal(serverText(v, locale))))
    if ((dirtyProperty() || forcedProperty()) && editableProperty()) {
      val ownViolations = liveViolations().fold(Vector.empty[Violation])(_().snapshot).filter { violation =>
        fieldBinding match {
          case byValue: FieldBinding.ByValuePath[?, ?, ?] => violation.path.segments == byValue.names
          case _ => violation.path.nodes.length == 1
        }
      }
      val inherited = inheritedViolations().foldLeft(Vector.empty[Violation]) { case (acc, (expectedSegments, stream)) =>
        val more = stream().snapshot.filter { violation =>
          violation.path.segments == expectedSegments &&
            !(ownViolations.iterator ++ acc.iterator).exists { existing =>
              (existing.constraint eq violation.constraint) ||
                (existing.messageTemplate == violation.messageTemplate && existing.parameters == violation.parameters)
            }
        }
        acc ++ more
      }
      val live = (ownViolations.iterator ++ inherited.iterator)
        .map(v => Control.resolve(runtime, locale, I18n.literal(formSupport.render(v, locale))))
      val own = conversionMessage().iterator ++ checkMessages().iterator
      server ++ live ++ own.map(Control.resolve(runtime, locale, _))
    } else server
  }

  final val invalidProperty: ReadOnlyProperty[Boolean] = computed { messages().nonEmpty }

  def invalid: ReadOnlyProperty[Boolean] = invalidProperty

  /** Whether the value stays in the page: it is not in what a page keeps of its forms for the one that follows (12.9). So
    * is a field for a password or a card's number by itself; any other says so with `Control.secret()`.
    */
  def isSecret: Boolean = self._contextValues.contains(Control.secrecy)

  def setDirty(value: Boolean): Unit = dirtyProperty.set(value)

  def setFocused(value: Boolean): Unit = focusedProperty.set(value)

  /** Shows the control's own messages though it is untouched; answers whether it shows none. */
  def validate(): Boolean = {
    forcedProperty.set(true)
    !invalidProperty.get
  }

  /** The server's violations of this control (D10). They stay until the control's value changes. */
  def setServerViolations(violations: Seq[ServerViolation]): Unit = showServerViolations(violations)

  /** Sets the control's own server violations. A controller overrides `setServerViolations` to route by path; this
    * one is what it calls for the violations addressed to itself, and what clearing uses.
    */
  protected final def showServerViolations(violations: Seq[ServerViolation]): Unit = {
    serverUntilEdit.close()
    serverViolations.set(violations.toVector)
    serverUntilEdit =
      if (violations.isEmpty) Subscription.empty
      else
        value.onChange { (_, _) =>
          serverUntilEdit.close()
          serverUntilEdit = Subscription.empty
          serverViolations.set(Vector.empty)
        }
  }

  /** No server violations and no forced display; what the user's edits show stays. */
  def clearErrors(): Unit = {
    showServerViolations(Nil)
    forcedProperty.set(false)
  }

  /** Back to untouched. */
  def resetInteractionState(): Unit =
    Property.batch {
      showServerViolations(Nil)
      dirtyProperty.set(false)
      focusedProperty.set(false)
      forcedProperty.set(false)
    }

  /** Starts the checks: they run on every value and when they change. A control calls it in its `compose`. */
  protected final def observeChecks(): Unit = {
    self.own(value.observe(_ => runChecks()))
    self.own(checks.onChange(_ => runChecks()))
  }

  /** The violations of this control's member that live validation reports; set by the form that binds it (D7). */
  private[forms] def showLiveViolations(violations: ReadOnlyListProperty[Violation]): Unit = liveViolations.set(Some(violations))

  private[forms] def hideLiveViolations(): Unit = liveViolations.set(None)

  private[forms] def showInheritedViolations(streams: Vector[(Vector[Any], ReadOnlyListProperty[Violation])]): Unit =
    inheritedViolations.set(streams)

  private[forms] def hideInheritedViolations(): Unit = inheritedViolations.set(Vector.empty)

  /** The converter's message for the control's value, or none (D6). */
  private[forms] def showConversion(message: Option[RuntimeMessage]): Unit = conversionMessage.set(message)

  private def serverText(violation: ServerViolation, locale: I18nLocale): String =
    violation.template.flatMap(formSupport.render(_, violation.parameters, locale)).getOrElse(violation.message)

  private def formSupport: FormSupport =
    if (support != null) support.nn
    else if (!self.isBound) FormSupport.default
    else {
      support = FormSupport.of(using self)
      support.nn
    }

  private def runChecks(): Unit = {
    checkRun += 1
    val run     = checkRun
    val current = value.get
    val now     = Vector.newBuilder[RuntimeMessage]
    var later   = List.empty[Future[Option[RuntimeMessage]]]
    checks.snapshot.foreach { check =>
      check(current) match {
        case pending: Future[Option[RuntimeMessage]] @unchecked => later = pending :: later
        case answer: Option[RuntimeMessage] @unchecked          => answer.foreach(now += _)
      }
    }
    checkMessages.set(now.result())
    if (later.nonEmpty) {
      val environment = self.environment
      later.reverse.foreach { pending =>
        pending.onComplete {
          case Success(Some(message)) =>
            if (run == checkRun && !self.isDisposed) checkMessages.set(checkMessages.get :+ message)
          case Success(None) => ()
          case Failure(error) =>
            if (run == checkRun && !self.isDisposed) environment.errors.handle(error, s"check of control '$name'")
        }(using environment.executionContext)
      }
    }
  }
}

object Control {

  private val secrecy: Context[Boolean] = Context.create[Boolean]("Control.secret")

  /** Keeps the value of the control in whose block it is written in the page (`Control.isSecret`). */
  def secret()(using control: Control[?]): Unit =
    secrecy.provide(true)(using control.asInstanceOf[AbstractComponent])

  private[forms] def runtime(component: AbstractComponent): I18nRuntime =
    if (component.isBound) component.environment.i18n else I18nRuntime.Identity

  private[forms] def resolve(runtime: I18nRuntime, locale: I18nLocale, message: RuntimeMessage): String =
    runtime.resolver.resolve(message, LocaleFallback(locale))
}

/** A control that edits one value, the core's `ValueControl` (9.2; D2), as a form's field. `valueToken` is its
  * value's type, which a field bound by name must have (D5); a control that never binds by name, such as a table
  * cell's editor, may not know it.
  */
trait FieldControl[V] extends Control[V], ValueControl[V] { self: AbstractComponent =>

  def value: Property[V]

  override def valueProperty: Property[V] = value

  def valueToken: Option[TypeToken[V]]
}

/** A control whose value is a list, bound to a list holder of the model (2.0, 7.4). */
trait ListControl[E] extends Control[Vector[E]] { self: AbstractComponent =>

  def itemsProperty: ListProperty[E]
}
