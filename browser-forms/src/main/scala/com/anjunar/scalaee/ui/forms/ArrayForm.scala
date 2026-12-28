package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{ListChange, ListProperty, ListStep, ReadOnlyListProperty, ReadOnlyProperty, Subscription, computed}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.validation.Violation

import scala.collection.mutable
import scala.scalajs.js

/** A `<fieldset>` with a row per item of a list (2.0, 7.4): the form binds its items to a list holder of the model, a
  * renderer builds each row's control, and a row's control writes its value back into the items.
  */
class ArrayForm[V](
    val name: String,
    val standalone: Boolean = false,
    initialRenderer: Option[ArrayForm.Renderer] = None
) extends ElementComponent,
      ListControl[V],
      FormController {

  import ArrayForm.Renderer

  val tagName = "fieldset"

  /** The items, which the form binds to a model's list holder. */
  val itemsProperty: ListProperty[V] = ListProperty()

  /** The items as one value: what checks and the control's listeners see. */
  override val value: ReadOnlyProperty[Vector[V]] = computed { itemsProperty().snapshot }

  private val mountedByIndex = mutable.Map.empty[Int, Control[?]]
  private var currentIndex   = -1
  private var contextPrefix  = name
  private var parentStreams  = Vector.empty[(Vector[Any], ReadOnlyListProperty[Violation])]
  private var rows: ArrayForm.Rows[V] | Null = null
  // A renderer supplied here, rather than through `controlRenderer_=`, is visible to `compose`'s
  // first pass over the items. Setting it later is right for a live, mounted form (the setter below
  // builds the rows again), but wrong while the page hydrates: `compose` runs to its end before the
  // DSL's body block (where `controlRenderer_=` is written) does, so the rows would be inserted into
  // a hydrating cursor that already walked past an empty range. The typed `arrayForm` therefore
  // hands its row renderer over here.
  private var renderer: Option[Renderer] = initialRenderer

  override def prefix: String = contextPrefix

  def controlRenderer: Option[Renderer] = renderer

  def controlRenderer_=(value: Renderer): Unit = {
    renderer = Some(value)
    if (isBound && rows != null) rows.nn.rebuildFrom(0)
  }

  def itemControls: Seq[Control[?]] =
    mountedByIndex.toSeq.sortBy(_._1).map(_._2)

  /** The control mounted for `index`, if the renderer has run for it. A renderer that mounts its item through the DSL
    * rather than returning it finds what it built here: the item registered itself while it was mounted.
    */
  def itemControlAt(index: Int): Option[Control[?]] = mountedByIndex.get(index)

  override def register(control: Control[?]): Unit =
    if (currentIndex >= 0) mountedByIndex.put(currentIndex, control)

  override def unregister(control: Control[?]): Unit =
    mountedByIndex
      .collectFirst { case (index, current) if current eq control => index }
      .foreach { index =>
        mountedByIndex.remove(index)
        control.hideInheritedViolations()
        control match {
          case nested: FormController => nested.setParentLiveStreams(Vector.empty)
          case _                      => ()
        }
      }

  override private[forms] def setParentLiveStreams(streams: Vector[(Vector[Any], ReadOnlyListProperty[Violation])]): Unit = {
    parentStreams = streams
    mountedByIndex.foreach { case (index, control) => attachRowStreams(control, index) }
  }

  private def attachRowStreams(control: Control[?], index: Int): Unit = {
    val indexed = parentStreams.map { case (prefix, stream) => (prefix :+ index) -> stream }
    control.showInheritedViolations(indexed)
    control match {
      case nested: FormController => nested.setParentLiveStreams(indexed)
      case _                      => ()
    }
  }

  /** The array's own messages and every row's (D8). */
  override def validate(): Boolean = {
    var valid = super.validate()
    itemControls.foreach(control => if (!control.validate()) valid = false)
    valid
  }

  override def clearErrors(): Unit = {
    super.clearErrors()
    itemControls.foreach(_.clearErrors())
  }

  override def resetInteractionState(): Unit = {
    super.resetInteractionState()
    itemControls.foreach(_.resetInteractionState())
  }

  def validateBindings(): Seq[String] =
    itemControls.flatMap {
      case nested: FormController => nested.validateBindings()
      case _                      => Seq.empty
    }

  /** An index leads to the row's control; anything else addresses the array itself (D10). */
  override def setServerViolations(violations: Seq[ServerViolation]): Unit = {
    val (indexed, own) = violations.partition(_.path.headOption.flatMap(ServerViolation.index).isDefined)
    if (own.nonEmpty) showServerViolations(own.map(_.copy(path = Nil)))
    indexed
      .groupBy(v => ServerViolation.index(v.path.head).get)
      .foreach { case (index, routed) =>
        mountedByIndex.get(index).foreach(ServerViolation.deliver(_, routed.map(_.tail)))
      }
  }

  override def compose(): Unit =
    render(this) {
      val parentController =
        if (standalone) None
        else
          Some(
            FormContext.inject.getOrElse(
              throw new IllegalStateException(s"ArrayForm '$name' requires a Form context.")
            )
          )

      parentController.foreach { parent =>
        contextPrefix = s"${parent.prefix}.$name"
        // In this order, as every control (`Fields.register`).
        own(Subscription.onClose(parent.unregister(this)))
        parent.register(this)
      }

      setProperty("disabled", !editableProperty.get)
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        itemControls.foreach(_.editableProperty.set(editable))
      })
      observeChecks()

      FormContext.provide(this)

      // A replaced item keeps its row and its control gets the new value; the control's listener then writes back an
      // equal value, which changes nothing (E-P39).
      rows = DslLayer.child(new ArrayForm.Rows[V](itemsProperty, buildRow, updateRow)) {}
    }

  private def buildRow(item: V, index: Int)(using AbstractComponent): Unit =
    renderer.foreach { build =>
      currentIndex = index
      try {
        val control = build(index)
        mountedByIndex.put(index, control)
        control.editableProperty.set(editableProperty.get)
        attachRowStreams(control, index)
        setControlValue(control, item)
        bindControlValue(control, index)
      } finally currentIndex = -1
    }

  private def updateRow(index: Int, value: V): Unit =
    mountedByIndex.get(index).foreach(setControlValue(_, value))

  private def setControlValue(control: Control[?], value: V): Unit =
    control match {
      case nested: ListControl[Any @unchecked] =>
        value match {
          case values: Iterable[?] => nested.itemsProperty.setAll(values)
          case values: js.Array[?] => nested.itemsProperty.setAll(values.toSeq)
          case _                   => ()
        }
      case field: FieldControl[Any @unchecked] => field.value.set(value)
      case _                                  => ()
    }

  /** A row's value is the item itself, not only its control's initial value. */
  private def bindControlValue(control: Control[?], index: Int): Unit =
    control
      .asInstanceOf[AbstractComponent]
      .own(control.value.onChange { (_, value) =>
        if (mountedByIndex.get(index).contains(control) && index < itemsProperty.size)
          itemsProperty.update(index, value.asInstanceOf[V])
      })
}

object ArrayForm {
  type Renderer = Int => AbstractComponent ?=> Control[?]

  export Editable.{editable, editable_=, editableProperty}

  /** A sub-form per element of the list holder that `selector` names (2.0, 7.4; D4): `body` builds the fields of one
    * row against the element's type.
    */
  inline def arrayForm[M, N](using form: Formular[M])(inline selector: M => ReadOnlyListProperty[N])(
      body: SubForm[N] ?=> Unit
  )(using parent: AbstractComponent, token: TypeToken[N]): ArrayForm[N] =
    rowsOf[N](PropertyPath[M](selector)(using Fields.token(form)), body)

  /** A sub-form per element of an immutable collection member (`Vector`, `List`, `Seq`, `IndexedSeq`, `Set`),
    * updating the enclosing form's aggregate through case-class copy.
    */
  inline def valueArrayForm[M, N](using form: Formular[M])(inline selector: M => Iterable[N])(
      body: SubForm[N] ?=> Unit
  )(using parent: AbstractComponent, token: TypeToken[N]): ArrayForm[N] =
    valueRowsOf[N](PropertyPath[M](selector)(using Fields.token(form)), body)

  /** An array form bound by name to a list holder (D5), whose rows the block's `controlRenderer` builds. */
  def arrayForm[V](
      name: String,
      standalone: Boolean = false
  )(body: ArrayForm[V] ?=> Unit)(using AbstractComponent): ArrayForm[V] = {
    val control = new ArrayForm[V](name, standalone)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def rowsOf[N](path: PropertyPath[?, ?], body: SubForm[N] ?=> Unit)(using
      parent: AbstractComponent,
      token: TypeToken[N]
  ): ArrayForm[N] = {
    val renderer: Renderer = index => SubForm.bound[N](FieldBinding.byName(index.toString))(body)
    val control             = new ArrayForm[N](FieldBinding.memberName(path), initialRenderer = Some(renderer))
    control.fieldBinding = FieldBinding.path(path, Converter.identityInstance[Vector[N]])
    DslLayer.child(control) {}
  }

  private[forms] def valueRowsOf[N](path: PropertyPath[?, ?], body: SubForm[N] ?=> Unit)(using
      parent: AbstractComponent,
      token: TypeToken[N]
  ): ArrayForm[N] = {
    val renderer: Renderer = index => SubForm.bound[N](FieldBinding.byName(index.toString))(body)
    val binding            = FieldBinding.valuePath(path, Converter.identityInstance[Any])
    val control            = new ArrayForm[N](binding.name, initialRenderer = Some(renderer))
    control.fieldBinding = binding
    DslLayer.child(control) {}
  }

  def controlRenderer[V](using form: ArrayForm[V]): Option[Renderer] =
    form.controlRenderer

  def controlRenderer_=[V](value: Renderer)(using form: ArrayForm[V]): Unit =
    form.controlRenderer = value

  /** 1.x's `foreachIndexedPreservingUpdates`, which only the array form used: a row per item, built with its index. A
    * structural change builds the rows again from its first index on, so that every row has its own index again; a
    * change that only replaces items keeps the rows and hands each new item to `update`.
    */
  private final class Rows[V](
      items: ReadOnlyListProperty[V],
      build: (V, Int) => AbstractComponent ?=> Unit,
      update: (Int, V) => Unit
  ) extends AbstractCustomComponent {

    private final class Row(value: V, index: Int) extends AbstractCustomComponent {
      override def compose(): Unit = build(value, index)(using this)
    }

    private val rows = mutable.ArrayBuffer.empty[Row]

    override def compose(): Unit = {
      rebuildFrom(0)
      // Registered after the rows exist: its baseline is the list the rows show (Prop. 8.3).
      own(items.onChange(change => if (!isDisposed) applyChange(change)))
    }

    // A row leaves the bookkeeping once it left the tree: an unmount the host refuses keeps it (1.x, P4-3).
    def rebuildFrom(index: Int): Unit = {
      while (rows.length > index) {
        Runtime.unmount(rows(index))
        rows.remove(index)
      }
      var i = rows.length
      while (i < items.size) {
        val row = new Row(items(i), i)
        Runtime.mount(row, this, i)
        rows += row
        i += 1
      }
    }

    private def applyChange(change: ListChange[V]): Unit =
      if (change.steps.forall { case _: ListStep.Replaced[?] => true; case _ => false })
        change.steps.foreach {
          case ListStep.Replaced(index, _, elements) =>
            elements.indices.foreach(k => update(index + k, elements(k)))
          case _ => ()
        }
      else rebuildFrom(change.steps.iterator.map(firstIndex).min)

    // No position below a step's first index changes, in the list the step starts from or after it.
    private def firstIndex(step: ListStep[V]): Int = step match {
      case ListStep.Inserted(index, _)    => index
      case ListStep.Removed(index, _)     => index
      case ListStep.Replaced(index, _, _) => index
      case ListStep.Moved(from, to)       => math.min(from, to)
      case ListStep.Permuted(from, _)     => from
    }
  }
}
