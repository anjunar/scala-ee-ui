package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.property.{ListChange, ListProperty, ListStep, Property, ReadOnlyListProperty, ReadOnlyProperty, Subscription, computed}
import com.anjunar.scalaee.ui.forms.Form.FormContext

import scala.collection.mutable
import scala.scalajs.js

class ArrayForm[V](
    val name: String,
    val standalone: Boolean = false,
    initialRenderer: Option[ArrayForm.Renderer] = None
) extends ElementComponent,
      Control[Vector[V]],
      FormController {

  import ArrayForm.Renderer

  val tagName = "fieldset"

  /** The items, which the form binds to a model's list. In 1.x the list was the control's value itself; Property's list
    * is no value holder (Prop. 7.1), so the value is the items as one value, for the validators and the control's
    * listeners.
    */
  val itemsProperty: ListProperty[V] = ListProperty()

  override val valueProperty: ReadOnlyProperty[Vector[V]] = computed { itemsProperty().snapshot }

  private val mountedByIndex = mutable.Map.empty[Int, Control[?]]
  private var currentIndex   = -1
  private var contextPrefix  = name
  private var rows: ArrayForm.Rows[V] | Null = null
  // A renderer supplied here, rather than through `controlRenderer_=`, is visible to `compose`'s
  // very first `foreachIndexed` pass -- no `valueProperty.notified()` retrigger needed. That
  // retrigger is exactly right for a live, already-mounted form (the `controlRenderer_=` setter
  // below), but wrong during SSR/hydration: `compose` always runs to completion *before*
  // `DslLayer.child`'s trailing body block (where `controlRenderer_=` is normally called) does, so a
  // renderer set that way renders zero items on the first pass and a second, later pass has to
  // insert them into a `HydratingCursor` that already walked past an empty range -- a real hydration
  // fault, not hypothetical (found through `scalajs-ui-bridge`'s `ArrayFormFactory`, which needs the
  // renderer available from construction).
  private var renderer: Option[Renderer] = initialRenderer

  override def prefix: String = contextPrefix

  def controlRenderer: Option[Renderer] = renderer

  def controlRenderer_=(value: Renderer): Unit = {
    renderer = Some(value)
    if (isBound && rows != null) rows.nn.rebuildFrom(0)
  }

  def itemControls: Seq[Control[?]] =
    mountedByIndex.toSeq.sortBy(_._1).map(_._2)

  /** The control mounted for `index`, if the renderer has run for it. A bridge-facing renderer
    * (`scalajs-ui-bridge`'s `ArrayFormFactory`) mounts its item through the DSL rather than
    * building and returning a `Control[?]` value directly -- self-registration during that mount
    * already populates `mountedByIndex`, so this is how the renderer function recovers what it just
    * built.
    */
  def itemControlAt(index: Int): Option[Control[?]] = mountedByIndex.get(index)

  override def register(control: Control[?]): Unit =
    if (currentIndex >= 0) mountedByIndex.put(currentIndex, control)

  override def unregister(control: Control[?]): Unit =
    mountedByIndex
      .collectFirst { case (index, current) if current eq control => index }
      .foreach(mountedByIndex.remove)

  override def validate(forceVisible: Boolean): Seq[String] =
    super.validate(forceVisible) ++ itemControls.flatMap(_.validate(forceVisible))

  override def clearErrors(): Unit = {
    errors.clear()
    itemControls.foreach { control =>
      control.setErrors(Nil)
      control match {
        case nested: FormController => nested.clearErrors()
        case _                      => ()
      }
    }
  }

  override def resetInteractionState(): Unit = {
    setDirty(false)
    setFocused(false)
    clearErrors()
    itemControls.foreach { control =>
      control.setDirty(false)
      control.setFocused(false)
      control match {
        case nested: FormController => nested.resetInteractionState()
        case _                      => ()
      }
    }
  }

  def validateBindings(): Seq[String] =
    itemControls.flatMap {
      case nested: FormController => nested.validateBindings()
      case _                      => Seq.empty
    }

  /** An index leads to the item control; anything else addresses the array itself. */
  def setErrorResponses(responses: Seq[ErrorResponse]): Unit = {
    val (indexed, own) = responses.partition(_.path.headOption.exists(_.toIntOption.isDefined))
    if (own.nonEmpty) setErrors(own.map(_.message))
    indexed
      .groupBy(_.path.head.toInt)
      .foreach { case (index, itemErrors) =>
        mountedByIndex.get(index).foreach(ErrorResponse.deliver(_, itemErrors.map(_.withoutHead)))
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
        parent.register(this)
        own(Subscription.onClose(parent.unregister(this)))
      }

      setProperty("disabled", !editableProperty.get)
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        itemControls.foreach(_.editableProperty.set(editable))
      })

      FormContext.provide(this)

      // A replaced item keeps its row and its control gets the new value. 1.x hid that write from the control's own
      // listener (`synchronizingControls`); the listener writes back an equal value, which changes nothing (E-P39).
      rows = DslLayer.child(new ArrayForm.Rows[V](itemsProperty, buildRow, updateRow)) {}
    }

  private def buildRow(item: V, index: Int)(using AbstractComponent): Unit =
    renderer.foreach { build =>
      currentIndex = index
      try {
        val control = build(index)
        mountedByIndex.put(index, control)
        control.editableProperty.set(editableProperty.get)
        setControlValue(control, item)
        bindControlValue(control, index)
      } finally currentIndex = -1
    }

  private def updateRow(index: Int, value: V): Unit =
    mountedByIndex.get(index).foreach(setControlValue(_, value))

  private def setControlValue(control: Control[?], value: V): Unit =
    (control, control.valueProperty) match {
      case (nested: ArrayForm[Any @unchecked], _) =>
        value match {
          case values: Iterable[?] => nested.itemsProperty.setAll(values)
          case values: js.Array[?] => nested.itemsProperty.setAll(values.toSeq)
          case _                   => ()
        }
      case (_, property: Property[Any @unchecked]) => property.set(value)
      case _                                       => ()
    }

  /** An array item is a real form value, not just an initial value for its control. */
  private def bindControlValue(control: Control[?], index: Int): Unit =
    control
      .asInstanceOf[AbstractComponent]
      .own(control.valueProperty.onChange { (_, value) =>
        if (mountedByIndex.get(index).contains(control) && index < itemsProperty.size)
          itemsProperty.update(index, value.asInstanceOf[V])
      })
}

object ArrayForm {
  type Renderer = Int => AbstractComponent ?=> Control[?]

  export Editable.{editable, editable_=, editableProperty}

  def arrayForm[V](
      name: String,
      standalone: Boolean = false
  )(body: ArrayForm[V] ?=> Unit)(using AbstractComponent): ArrayForm[V] =
    DslLayer.child(new ArrayForm[V](name, standalone)) {
      body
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
