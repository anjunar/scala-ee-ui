package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.resolution.LogicalProperty
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyListProperty, ReadOnlyProperty, Subscription, Subscriptions}
import com.anjunar.scalaee.reflection.{Arguments, EnumDescriptor, Reflection, Type, TypeToken}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.validation.property.LiveValidation
import com.anjunar.scalaee.validation.Violation

import scala.collection.mutable
import scala.util.control.NonFatal

/** A level of a form over a model of type `M` (2.0, 7; D1): a form, a sub-form, a row of an array form.
  *
  * Controls register with the innermost level as they are composed; the level binds each to its model's property, by
  * the path a typed selector gave or by the control's name (D4, D5), and again whenever the model is replaced (2.0,
  * 7.4). It owns one `LiveValidation` for its current model instance (2.0, 8.2; D7), and routes the server's violations
  * along their paths (D10).
  */
trait Formular[M] extends FormController, Editable { self: AbstractComponent =>

  def name: String

  /** The model's type; `None` for a form without a model, whose controls keep their own values (2.0, 7.4). */
  def modelToken: Option[TypeToken[M]]

  /** The model; `null` while there is none. */
  def value: ReadOnlyProperty[M]

  /** The writable aggregate value, where this level owns it. Case-class fields replace this value through copy. */
  protected def aggregateValue: Option[Property[M]] = None

  val controls: ListProperty[Control[?]] = ListProperty()

  val fields: mutable.LinkedHashMap[String, Control[?]] = mutable.LinkedHashMap.empty

  /** Receives the server's violations addressed to this level itself, an empty sequence to remove them. */
  protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit

  private val bindingsByControl = mutable.Map.empty[Control[?], Subscriptions]

  /** Controls whose last binding attempt failed, by control name, with the reason. */
  private val unboundControls = mutable.LinkedHashMap.empty[String, String]

  private var live: Option[LiveValidation[AnyRef]] = None
  private var liveModel: AnyRef | Null             = null
  private var parentStreams                        = Vector.empty[(Vector[Any], ReadOnlyListProperty[Violation])]
  protected val aggregateViolations: Property[Option[ReadOnlyListProperty[Violation]]] = Property(None)

  self.own(Subscription.onClose(closeLive()))

  override def prefix: String = name

  /** Live validation of the current model, created for it if no control has asked yet (D7). */
  def liveValidation: Option[LiveValidation[AnyRef]] = {
    val model = value.get
    if (model == null || modelToken.isEmpty) None else liveFor(model, FormSupport.of(using self))
  }

  override def register(control: Control[?]): Unit = {
    fields.get(control.name) match {
      case Some(current) if current eq control => return
      case Some(current) =>
        // Two controls cannot share one model property; the second quietly taking over is exactly the kind of
        // mistake FormBinding exists to surface.
        FormBinding.fail(
          s"Form '$name' cannot register control '${control.name}': a control with that name is already registered."
        )
        unregister(current)
      case None => ()
    }

    fields.put(control.name, control)
    controls.add(control)
    FormEntries.above(this).foreach(_.joins(control))
    // A group has no model property of its own: its controls register here as well and bind individually.
    if (modelToken.nonEmpty && !control.isInstanceOf[FieldGroup]) bind(control)
    setControlEditable(control)
  }

  override def unregister(control: Control[?]): Unit =
    fields.get(control.name).filter(_ eq control).foreach { _ =>
      fields.remove(control.name)
      FormEntries.above(this).foreach(_.leaves(control))
      unboundControls.remove(control.name)
      bindingsByControl.remove(control).foreach(_.close())
      val index = controls.snapshot.indexWhere(_ eq control)
      if (index >= 0) controls.removeAt(index)
    }

  /** Every control that did not find a model property, this level's and its nested levels'.
    *
    * A typed selector cannot name a member that does not exist; a control bound by name can, and this is the check to
    * run once the form is composed (2.0, 7.6).
    */
  def validateBindings(): Seq[String] =
    unboundControls.values.toSeq ++ controls.snapshot.flatMap {
      case nested: FormController => nested.validateBindings()
      case _                      => Seq.empty
    }

  /** Shows every control's own messages and answers whether the model and the controls are valid (2.0, 8.3): live
    * validation of the whole model, the controls' converters and checks.
    *
    * The model is validated again as it stands first: live validation does not notice every change, e.g. one inside an
    * element that a constraint on its collection reads (Validation 5.9), and a form submitted on such a stale result
    * would be refused for a violation that no longer holds, with no control to show it.
    */
  def validate(): Boolean = {
    var valid = true
    liveValidation.foreach(_.revalidate())
    controls.snapshot.foreach(control => if (!control.validate()) valid = false)
    liveValidation.foreach(l => if (!l.isValid.get) valid = false)
    valid
  }

  override def setServerViolations(violations: Seq[ServerViolation]): Unit = {
    val (own, addressed) = violations.partition(_.path.isEmpty)
    if (own.nonEmpty) acceptOwnViolations(own)
    val paths = fields.valuesIterator.flatMap { control =>
      control.fieldBinding match {
        case byValue: FieldBinding.ByValuePath[?, ?, ?] if byValue.names.size > 1 => Some(byValue.names -> control)
        case _ => None
      }
    }.toVector
    val (nested, direct) = addressed.partition(v => paths.exists((names, _) => v.path.startsWith(names)))
    paths.foreach { (names, control) =>
      val matching = nested.filter(_.path.startsWith(names)).map(v => v.copy(path = v.path.drop(names.size)))
      if (matching.nonEmpty) ServerViolation.deliver(control, matching)
    }
    direct
      .groupBy(_.path.head)
      .foreach {
        case (field: String, routed) => fields.get(field).foreach(ServerViolation.deliver(_, routed.map(_.tail)))
        case _                       => ()
      }
  }

  override def clearErrors(): Unit = {
    acceptOwnViolations(Nil)
    controls.snapshot.foreach(_.clearErrors())
  }

  override def resetInteractionState(): Unit = {
    acceptOwnViolations(Nil)
    controls.snapshot.foreach(_.resetInteractionState())
  }

  /** Resolves the model's class when the form is composed (2.0, 6.3): an undescribed class fails here, not at its
    * first field.
    */
  protected def checkModel(): Unit =
    modelToken.foreach { token =>
      try FormSupport.of(using self).resolver.resolve(using token)
      catch {
        case NonFatal(error) =>
          FormBinding.fail(s"Form '$name' cannot resolve its model ${token.tpe.show}: ${error.getMessage}")
      }
    }

  protected def setControlEditable(control: Control[?]): Unit =
    control.editableProperty.set(editableProperty.get)

  protected def bindEditableState(): Unit =
    own(editableProperty.observe { editable =>
      controls.snapshot.foreach(_.editableProperty.set(editable))
    })

  private def bind(control: Control[?]): Unit = {
    val binding = new Subscriptions()
    bindingsByControl.put(control, binding)

    // The value the control was built with: a form without a model puts it back (1.x's `reset`, Prop. 2.2). A control
    // registers in its `compose`, before its DSL block runs.
    val initial = control.value.get

    var active: Subscription = Subscription.empty
    binding += Subscription.onClose {
      active.close()
      clearValidation(control)
    }
    binding += value.observe { model =>
      active match {
        case aggregate: AggregateFieldBinding if model != null =>
          aggregate.refresh()
          showValidation(control, model, FormSupport.of(using self))
        case _ =>
          active.close()
          active = if (model == null) {
            closeLive()
            clearControlValue(control, initial)
            clearValidation(control)
            Subscription.empty
          } else bindNow(control, model, initial)
      }
    }
  }

  override private[forms] def setParentLiveStreams(streams: Vector[(Vector[Any], ReadOnlyListProperty[Violation])]): Unit = {
    parentStreams = streams
    controls.snapshot.foreach { control =>
      if (!control.isInstanceOf[FieldGroup]) applyInheritedValidation(control, value.get)
    }
  }

  private def localSegmentsOf(control: Control[?]): Vector[Any] =
    control.fieldBinding match {
      case byValue: FieldBinding.ByValuePath[?, ?, ?] => byValue.names
      case _                                          => Vector(control.name)
    }

  private def clearValidation(control: Control[?]): Unit = {
    control.hideLiveViolations()
    control.hideInheritedViolations()
    control match {
      case nested: FormController if !control.isInstanceOf[FieldGroup] => nested.setParentLiveStreams(Vector.empty)
      case _                                                           => ()
    }
  }

  private def applyInheritedValidation(control: Control[?], model: M): Unit = {
    val segments = localSegmentsOf(control)
    val inheritedForControl = parentStreams.map { case (prefix, stream) => (prefix ++ segments) -> stream }
    if (model == null && parentStreams.isEmpty) control.hideInheritedViolations()
    else control.showInheritedViolations(inheritedForControl)

    control match {
      case nested: FormController if !control.isInstanceOf[FieldGroup] =>
        val ownStream =
          if (model == null || modelToken.isEmpty) Vector.empty
          else liveFor(model, FormSupport.of(using self)).toVector.map(l => segments -> l.violations(segments.head.toString))
        nested.setParentLiveStreams(ownStream ++ inheritedForControl)
      case _ => ()
    }
  }

  private def showValidation(control: Control[?], model: M, support: FormSupport): Unit = {
    val segments = localSegmentsOf(control)
    liveFor(model, support) match {
      case Some(l) => control.showLiveViolations(l.violations(segments.head.toString))
      case None    => control.hideLiveViolations()
    }
    applyInheritedValidation(control, model)
  }

  private def bindNow(control: Control[?], model: M, initial: Any): Subscription = {
    val support = FormSupport.of(using self)
    val pairing =
      try pair(control, model, support, initial)
      catch { case NonFatal(error) => Left(error.getMessage) }

    pairing match {
      case Left(reason) =>
        failBinding(control, reason)
        clearValidation(control)
        Subscription.empty
      case Right(subscription) =>
        unboundControls.remove(control.name)
        try showValidation(control, model, support)
        catch {
          // Nobody else has the pairing yet: a control that is given up here would go on writing into the model.
          case error: Throwable => subscription.close(); throw error
        }
        subscription
    }
  }

  /** The control's value bound to the model's property, or why it cannot be. */
  private def pair(control: Control[?], model: M, support: FormSupport, initial: Any): Either[String, Subscription] =
    control.fieldBinding match {
      case byValue: FieldBinding.ByValuePath[?, ?, ?] =>
        val resolved = support.resolver.resolve(byValue.path)
        val members = resolved.steps.flatMap(_.property.collect { case plain: LogicalProperty.Plain[?] => plain })
        if (members.size != resolved.steps.size || members.isEmpty)
          Left(s"${byValue.path.render}: an immutable field path requires plain case-class members")
        else {
          val plainMembers = members.map(_.asInstanceOf[LogicalProperty.Plain[Any]]).toVector
          control match {
            case _: ListControl[?] => pairListValue(control, plainMembers)
            case _                 => pairValue(control, plainMembers, byValue.converter, initial)
          }
        }
      case byPath: FieldBinding.ByPath[?, ?, ?] =>
        val resolved = support.resolver.resolve(byPath.path)
        if (resolved.steps.size != 1)
          Left(s"${byPath.path.render} has ${resolved.steps.size} steps: a field names one member; nest with subForm")
        else
          resolved.steps.head.property match {
            case Some(scalar: LogicalProperty.Scalar[?]) =>
              pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, byPath.converter)
            case Some(list: LogicalProperty.ListOf[?]) =>
              pairList(control, list.asInstanceOf[LogicalProperty.ListOf[Any]], model)
            case Some(plain: LogicalProperty.Plain[?]) =>
              control match {
                case _: ListControl[?] => pairListValue(control, Vector(plain.asInstanceOf[LogicalProperty.Plain[Any]]))
                case _                 => pairValue(control, plain.asInstanceOf[LogicalProperty.Plain[M]], byPath.converter, initial)
              }
            case other =>
              Left(s"${byPath.path.render}: ${other.fold("no property")(_.describe)} is no holder a control can edit")
          }
      case other =>
        val fieldName = if (other == null) control.name else other.name
        val token     = modelToken.get
        support.resolver.resolve(using token).property(fieldName) match {
          case None =>
            Left(s"no readable property named '$fieldName' on ${token.tpe.show}")
          case Some(scalar: LogicalProperty.Scalar[?]) =>
            control match {
              case field: FieldControl[?] if field.valueToken.exists(_.tpe == scalar.valueType) =>
                pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, Converter.identityInstance[Any])
              case field: FieldControl[?] if field.valueToken.exists(t => optionOf(scalar.valueType, t.tpe)) =>
                // A value the model may lack (`Option` of the control's type, as an ORM model holds a nullable column or an
                // optional nested model): `None` shows as the control's empty value, the one it was built with.
                pairScalar(control, scalar.asInstanceOf[LogicalProperty.Scalar[Any]], model, Converter.optional[Any](initial))
              case field: FieldControl[?] =>
                val controlType = field.valueToken.fold("a value of unknown type")(_.tpe.show)
                Left(
                  s"model property '$fieldName' holds ${scalar.valueType.show}, the control $controlType: " +
                    "a field bound by name pairs equal types only; a typed selector brings a converter"
                )
              case _ =>
                Left(s"model property '$fieldName' is a scalar, the control edits none")
            }
          case Some(list: LogicalProperty.ListOf[?]) =>
            pairList(control, list.asInstanceOf[LogicalProperty.ListOf[Any]], model)
          case Some(plain: LogicalProperty.Plain[?]) if plain.member.isUpdatable =>
            control match {
              case _: ListControl[?] if Formular.collectionBuilder(plain.valueType).isDefined =>
                pairListValue(control, Vector(plain.asInstanceOf[LogicalProperty.Plain[Any]]))
              case field: FieldControl[?] if field.valueToken.exists(_.tpe == plain.valueType) =>
                pairValue(control, plain.asInstanceOf[LogicalProperty.Plain[M]], Converter.identityInstance[Any], initial)
              case field: FieldControl[?] if field.valueToken.exists(t => optionOf(plain.valueType, t.tpe)) =>
                pairValue(control, plain.asInstanceOf[LogicalProperty.Plain[M]], Converter.optional[Any](initial), initial)
              case _ => Left(s"model property '$fieldName' has type ${plain.valueType.show}: a field bound by name pairs equal types only")
            }
          case Some(other) =>
            Left(s"model property '$fieldName' (${other.describe}) is no holder a control can edit")
        }
    }

  /** Whether `holder` is `Option[element]`. */
  private def optionOf(holder: Type, element: Type): Boolean =
    holder.classSymbol.exists(_.fullName == "scala.Option") && holder.typeArguments == Seq(element)

  private def pairScalar(
      control: Control[?],
      scalar: LogicalProperty.Scalar[Any],
      model: M,
      converter: Converter[?, ?]
  ): Either[String, Subscription] =
    (control, scalar.writable(model)) match {
      case (field: FieldControl[?], Some(holder)) =>
        Right(FormFields.pair(field.asInstanceOf[FieldControl[Any]], holder, converter.asInstanceOf[Converter[Any, Any]]))
      case (_: FieldControl[?], None) =>
        Left(s"model property '${scalar.name}' is not writable")
      case _ =>
        Left(s"model property '${scalar.name}' is a scalar, the control edits none")
    }

  private def pairValue(
      control: Control[?],
      plain: LogicalProperty.Plain[M],
      converter: Converter[?, ?],
      initial: Any
  ): Either[String, Subscription] = pairValue(control, Vector(plain.asInstanceOf[LogicalProperty.Plain[Any]]), converter, initial)

  private def pairValue(
      control: Control[?],
      members: Vector[LogicalProperty.Plain[Any]],
      converter: Converter[?, ?],
      initial: Any
  ): Either[String, Subscription] =
    (control, aggregateValue) match {
      case (field: FieldControl[?], Some(aggregate)) if members.forall(p => p.member.isUpdatable && p.isReadable) =>
        def read(root: M): Any = Formular.readPath(root, members)
        def update(target: Any, index: Int, next: Any): Any = Formular.updatePath(target, members, index, next)
        val holder   = Property[Any](read(aggregate.get))
        val bindings = new Subscriptions()
        bindings += FormFields.pairWithEmpty(
          field.asInstanceOf[FieldControl[Any]],
          holder,
          converter.asInstanceOf[Converter[Any, Any]],
          initial
        )
        bindings += holder.onChange { (_, next) =>
          val current = aggregate.get
          if (current != null && !(next.asInstanceOf[AnyRef] eq FormFields.Absent) && read(current) != next)
            aggregate.set(update(current, 0, next).asInstanceOf[M])
        }
        Right(new AggregateFieldBinding(bindings, () => holder.set(read(aggregate.get))))
      case _ => Left(s"model property '${members.map(_.name).mkString(".")}' cannot be updated through a case-class copy")
    }

  private def pairListValue(
      control: Control[?],
      members: Vector[LogicalProperty.Plain[Any]]
  ): Either[String, Subscription] =
    (control, aggregateValue, Formular.collectionBuilder(members.last.valueType)) match {
      case (items: ListControl[?], Some(aggregate), Some(rebuildCollection))
          if members.forall(p => p.member.isUpdatable && p.isReadable) =>
        val listProp = items.itemsProperty.asInstanceOf[ListProperty[Any]]
        def readElements(root: M): Vector[Any] =
          Formular.readPath(root, members) match {
            case absent if absent.asInstanceOf[AnyRef] eq FormFields.Absent => Vector.empty
            case null                                                       => Vector.empty
            case iterable: Iterable[?]                                      => iterable.toVector
            case _                                                          => Vector.empty
          }
        var syncingFromAggregate = false
        listProp.setAll(readElements(aggregate.get))
        val bindings = new Subscriptions()
        bindings += listProp.onChange { _ =>
          if (!syncingFromAggregate) {
            val current = aggregate.get
            val nextElements = listProp.snapshot
            if (current != null && readElements(current) != nextElements) {
              val rebuilt = rebuildCollection(nextElements)
              aggregate.set(Formular.updatePath(current, members, 0, rebuilt).asInstanceOf[M])
            }
          }
        }
        Right(
          new AggregateFieldBinding(
            bindings,
            () => {
              val nextElements = readElements(aggregate.get)
              if (listProp.snapshot != nextElements) {
                syncingFromAggregate = true
                try listProp.setAll(nextElements)
                finally syncingFromAggregate = false
              }
            }
          )
        )
      case (_: ListControl[?], _, None) =>
        Left(s"model property '${members.map(_.name).mkString(".")}' (${members.last.valueType.show}) is not an immutable collection")
      case _ =>
        Left(s"model property '${members.map(_.name).mkString(".")}' cannot be updated through a case-class copy")
    }

  /** Keep a field's converter and pending edit alive when another member of the same value changes. */
  private final class AggregateFieldBinding(bindings: Subscriptions, readModel: () => Unit) extends Subscription {
    def refresh(): Unit = readModel()
    override def close(): Unit = bindings.close()
    override def isClosed: Boolean = bindings.isClosed
    override def skipPending(): Unit = bindings.skipPending()
  }

  private def pairList(control: Control[?], list: LogicalProperty.ListOf[Any], model: M): Either[String, Subscription] =
    (control, list.writable(model)) match {
      case (items: ListControl[?], Some(holder)) =>
        Right(ListBinding.bindBidirectional(items.itemsProperty.asInstanceOf[ListProperty[Any]], holder))
      case (_: ListControl[?], None) =>
        Left(s"model property '${list.name}' is not writable")
      case _ =>
        Left(s"model property '${list.name}' is a list, the control edits none")
    }

  private def liveFor(model: M, support: FormSupport): Option[LiveValidation[AnyRef]] = {
    val target = model.asInstanceOf[AnyRef]
    if (!(liveModel eq target)) {
      closeLive()
      liveModel = target
      live =
        try support.liveValidation(target)
        catch {
          case NonFatal(error) =>
            FormBinding.fail(s"Form '$name' cannot validate ${target.getClass.getName}: ${error.getMessage}")
            None
        }
      aggregateViolations.set(live.map(_.objectViolations))
    }
    live
  }

  private def closeLive(): Unit = {
    live.foreach(_.close())
    live = None
    aggregateViolations.set(None)
    liveModel = null
  }

  // Back to the value the control was built with, not null. The control property is typed, and a Property[String]
  // holding null puts the string "null" into the DOM.
  private def clearControlValue(control: Control[?], initial: Any): Unit =
    control match {
      case items: ListControl[?]  => items.itemsProperty.clear()
      case field: FieldControl[?] => field.asInstanceOf[FieldControl[Any]].value.set(initial)
      case _                      => ()
    }

  private def failBinding(control: Control[?], reason: String): Unit = {
    val message = s"Form '$name' cannot bind control '${control.name}': $reason."
    unboundControls.put(control.name, message)
    FormBinding.fail(message)
  }
}

object Formular {

  /** The name of a form that was given none. */
  private[ui] final val Unnamed = "default"

  private[forms] def typeSymbol(tpe: Type): Option[String] = tpe match {
    case Type.Annotated(underlying, _)    => typeSymbol(underlying)
    case Type.Class(sym)                  => Some(sym.value)
    case Type.Applied(Type.Class(sym), _) => Some(sym.value)
    case _                                => None
  }

  private[forms] def typeArgumentsOf(tpe: Type): Seq[Type] = tpe match {
    case Type.Annotated(underlying, _) => typeArgumentsOf(underlying)
    case Type.Applied(_, args)         => args
    case _                             => Nil
  }

  private[forms] def optionElement(tpe: Type): Option[Type] =
    if (typeSymbol(tpe).contains("scala/Option#")) typeArgumentsOf(tpe).headOption else None

  private[forms] def collectionBuilder(tpe: Type): Option[Vector[Any] => Any] =
    typeSymbol(tpe) match {
      case Some(
            "scala/collection/immutable/Vector#" |
            "scala/collection/immutable/IndexedSeq#" |
            "scala/collection/IndexedSeq#" |
            "scala/collection/immutable/Seq#" |
            "scala/collection/Seq#" |
            "scala/collection/immutable/Iterable#" |
            "scala/collection/Iterable#"
          ) =>
        Some(identity)
      case Some("scala/collection/immutable/List#") =>
        Some(_.toList)
      case Some("scala/collection/immutable/Set#" | "scala/collection/Set#") =>
        Some(_.toSet)
      case _ =>
        None
    }

  /** Reads a plain member path, unwrapping intermediate `Option` steps and returning [[FormFields.Absent]] when an
    * intermediate `Option` is `None`.
    */
  private[forms] def readPath(root: Any, members: Vector[LogicalProperty.Plain[Any]]): Any = {
    var current: Any = root
    var i            = 0
    while (i < members.size) {
      if (current == null) return FormFields.Absent
      val raw = members(i).get(current)
      if (i == members.size - 1) return raw
      if (optionElement(members(i).valueType).isDefined) {
        raw match {
          case Some(inner) => current = inner
          case _           => return FormFields.Absent
        }
      } else {
        current = raw
      }
      i += 1
    }
    current
  }

  /** Copies `target` along `members`, unwrapping or instantiating intermediate `Option` values on write. */
  private[forms] def updatePath(target: Any, members: Vector[LogicalProperty.Plain[Any]], index: Int, next: Any): Any = {
    val property = members(index)
    val value =
      if (index == members.size - 1) next
      else
        optionElement(property.valueType) match {
          case Some(innerType) =>
            val inner = property.get(target) match {
              case Some(existing) if existing != null => existing
              case _                                  => instantiateDefault(innerType)
            }
            Some(updatePath(inner, members, index + 1, next))
          case None =>
            val inner = property.get(target)
            updatePath(if (inner != null) inner else instantiateDefault(property.valueType), members, index + 1, next)
        }
    property.member.updatedAny(target, value)
  }

  private[forms] def instantiateDefault(tpe: Type): Any =
    typeSymbol(tpe) match {
      case Some("java/lang/String#" | "scala/Predef.String#")           => ""
      case Some("scala/Boolean#" | "java/lang/Boolean#")                => false
      case Some("scala/Int#" | "java/lang/Integer#")                    => 0
      case Some("scala/Long#" | "java/lang/Long#")                      => 0L
      case Some("scala/Short#" | "java/lang/Short#")                    => 0.toShort
      case Some("scala/Byte#" | "java/lang/Byte#")                      => 0.toByte
      case Some("scala/Double#" | "java/lang/Double#")                  => 0.0
      case Some("scala/Float#" | "java/lang/Float#")                    => 0.0f
      case Some("scala/Char#" | "java/lang/Character#")                 => '\u0000'
      case Some("scala/math/BigInt#")                                   => BigInt(0)
      case Some("scala/math/BigDecimal#")                               => BigDecimal(0)
      case Some("scala/Option#")                                        => None
      case Some("scala/collection/immutable/List#")                     => Nil
      case Some("scala/collection/immutable/Set#" | "scala/collection/Set#") => Set.empty
      case Some("scala/collection/immutable/Map#" | "scala/collection/Map#") => Map.empty
      case _ if collectionBuilder(tpe).isDefined                        => Vector.empty
      case _ =>
        try {
          Reflection.of[Any](using new TypeToken[Any](tpe)) match {
            case enumDesc: EnumDescriptor[?] =>
              enumDesc.cases.flatMap(_.value).headOption.orNull
            case clsDesc =>
              clsDesc.primaryConstructor.orElse(clsDesc.constructors.headOption) match {
                case Some(ctor) =>
                  val positional = ctor.parameters.map { param =>
                    if (param.hasDefault) Arguments.Omitted else instantiateDefault(param.tpe)
                  }
                  ctor.newInstanceWith(Arguments(positional*))
                case None => null
              }
          }
        } catch {
          case NonFatal(_) => null
        }
    }
}

/** A control that groups other controls without a model property of its own: a field set (D1). */
trait FieldGroup

/** The pairing of a control's holder with a model's holder (D6). */
private[forms] object FormFields {

  /** Sentinel for an intermediate `Option` step that currently holds `None`. */
  private[forms] object Absent

  /** `control`'s value bound to `holder` through `converter`: one bidirectional binding for the identity, otherwise
    * two listeners, of which each marks its own write so that the other does not echo it. A control's value that is no
    * value of the model's type leaves the model alone and shows the converter's message.
    */
  def pair[V, C](control: FieldControl[C], holder: Property[V], converter: Converter[V, C]): Subscription =
    if (Converter.isIdentity(converter)) control.value.bindBidirectional(holder.asInstanceOf[Property[C]])
    else pairConverted(control, holder, converter, control.value.get)

  def pairWithEmpty[V, C](
      control: FieldControl[C],
      holder: Property[V],
      converter: Converter[V, C],
      emptyControlValue: C
  ): Subscription =
    if (Converter.isIdentity(converter) && !(holder.get.asInstanceOf[AnyRef] eq Absent)) {
      // Still handle later transitions to Absent (e.g. setModel with None along an Option intermediate path)
      pairConverted(control, holder, converter, emptyControlValue)
    } else pairConverted(control, holder, converter, emptyControlValue)

  private def pairConverted[V, C](
      control: FieldControl[C],
      holder: Property[V],
      converter: Converter[V, C],
      emptyControlValue: C
  ): Subscription = {
    def shownFor(modelValue: V): C =
      if (modelValue.asInstanceOf[AnyRef] eq Absent) emptyControlValue
      else converter.toControl(modelValue)

    control.showConversion(None)
    control.value.set(shownFor(holder.get))
    var toControl: Subscription = Subscription.empty
    var toModel: Subscription   = Subscription.empty
    toControl = holder.onChange { (_, next) =>
      Property.batch {
        control.value.set(shownFor(next))
        control.showConversion(None)
        toModel.skipPending()
      }
    }
    toModel = control.value.onChange { (_, shown) =>
      converter.toModel(shown) match {
        case Right(next) =>
          Property.batch {
            control.showConversion(None)
            holder.set(next)
            toControl.skipPending()
          }
        case Left(message) => control.showConversion(Some(message))
      }
    }
    Subscription.onClose {
      toControl.close()
      toModel.close()
      control.showConversion(None)
    }
  }
}
