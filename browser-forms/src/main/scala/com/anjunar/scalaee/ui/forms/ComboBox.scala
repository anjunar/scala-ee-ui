package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.table.{TableColumn, TableView}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty, Subscription, computed}
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.viewport.Overlay
import com.anjunar.scalaee.ui.viewport.Overlay.*
import com.anjunar.scalaee.ui.browser.{Css, Engine, EventRule, Keys, Rendering}

final class ComboBox[T] private (
    val name: String,
    val standalone: Boolean,
    configure: ComboBox[T] ?=> Unit,
    token: Option[TypeToken[T]]
) extends ElementComponent,
      FieldControl[T],
      Placeholder {

  import ComboBox.*

  override val tagName: String = "div"

  val value: Property[T]                              = Property(null.asInstanceOf[T])
  def valueToken: Option[TypeToken[T]]                = token
  val selectionProperty: ListProperty[T]              = ListProperty()
  val itemsProperty: ListProperty[T]                  = ListProperty()
  val openProperty: Property[Boolean]                 = Property(false)
  val multipleSelectionProperty: Property[Boolean]    = Property(false)
  val dropdownWidthProperty: Property[Option[Double]] = Property(None)
  val dropdownHeightProperty: Property[Double]        = Property(240.0)
  val rowHeightProperty: Property[Double]             = Property(36.0)
  val converterProperty: Property[T => String]        =
    Property(value => if (value == null) "" else Engine.text(value))
  val identityProperty: Property[T => Any]              = Property(value => value.asInstanceOf[Any])
  val selectionTextProperty: Property[Seq[T] => String] =
    Property(values => values.headOption.map(converterProperty.get).getOrElse(""))

  private val placeholderProperty                                       = Property("")
  private val itemRendererProperty: Property[Option[ItemRenderer[T]]]   = Property(None)
  private val valueRendererProperty: Property[Option[ValueRenderer[T]]] = Property(None)
  private val footerRendererProperty: Property[Option[FooterRenderer]]  = Property(None)
  private var selectionSubscription: Subscription                       = Subscription.empty
  private var valueSubscription: Subscription                           = Subscription.empty

  // 1.x derived these from a revision counter that every input of the text bumped; they are derived values of those
  // inputs now (Prop. 2.2, 9.3). The converter and the identity are read for the default selection text, which uses them.
  private val displayTextProperty: ReadOnlyProperty[String] = computed {
    val selected = selectionProperty().snapshot
    converterProperty()
    identityProperty()
    if (selected.isEmpty) placeholderProperty()
    else selectionTextProperty()(selected)
  }

  private val placeholderVisibleProperty: ReadOnlyProperty[Boolean] = computed { selectionProperty().isEmpty }

  // Escape is the list's only while there is one: closed, it goes on to what is around, a dialog for one.
  private val keysProperty: ReadOnlyProperty[EventRule] = computed {
    if (openProperty()) { if (editableProperty()) ComboBox.OpenKeys else EventRule.any }
    else if (editableProperty()) ComboBox.ClosedKeys
    else EventRule.never
  }

  override def compose(): Unit = {
    configure(using this)
    installObservers()

    render(this) {
      addClass("ui-combo-box")
      classIf("ui-combo-box-open", openProperty)
      classIf("ui-combo-box-readonly", editableProperty.map(!_))
      setAttribute("name", name)
      setAttribute("tabindex", "0")
      setAttribute("role", "combobox")
      own(
        openProperty.observe(value => setAttribute("aria-expanded", value.toString))
      )
      own(editableProperty.observe { editable =>
        setAttribute("aria-disabled", (!editable).toString)
      })

      onClick(_ => toggle())
      on("focus")(_ => focusedProperty.set(true))
      on("blur")(_ => focusedProperty.set(false))
      on("keydown", keysProperty)(event => handleKey(event.key))

      div {
        classes = Seq("ui-combo-box__value")

        valueRendererProperty.get match {
          case Some(renderer) =>
            foreach(selectionProperty) { item =>
              renderer(item)
            }
          case None =>
            div {
              classes = Seq("ui-combo-box__value-text")
              classIf("is-placeholder", placeholderVisibleProperty)
              text(displayTextProperty) {}
            }
        }
      }

      div {
        classes = Seq("ui-combo-box__indicator", "material-icons")
        text("arrow_drop_down") {}
      }

      when(openProperty) {
        overlay(dropdownWidthProperty.get) {
          div {
            classes = Seq("ui-combo-box__dropdown")
            val dropdownHeight = math.max(0.0, dropdownHeightProperty.get)
            style {
              height = Css.px(dropdownHeight)
              maxHeight = Css.px(dropdownHeight)
              display = "flex"
              flexDirection = "column"
            }

            tableView[T](ComboBox.this.itemsProperty) {
              classes = Seq("ui-combo-box__table")
              // How wide the list is, a page on a server hears after it is shown.
              val isServed = !Rendering.isBrowser(using ComboBox.this) && Rendering.isLive(using ComboBox.this)
              summon[TableView[T]].fillsWidth = isServed

              TableView.showHeader = false
              TableView.showFooter = false
              TableView.scrolling = true

              TableView.rowHeight = math.max(1.0, rowHeightProperty.get)
              if (!isServed) TableView.tablePrefWidth =
                Overlay.effectiveWidth.map(width => math.max(0.0, width - 2.0))
              style {
                height = "auto"
                minHeight = "0"
                flex = "1 1 auto"
              }

              column[T, Any]("") {
                TableColumn.prefWidth =
                  Overlay.effectiveWidth.map(width => math.max(0.0, width - 4.0))
                TableColumn.cell { item =>
                  val selected = selectedProperty(item)
                  div {
                    classes = Seq("ui-combo-box__item")
                    classIf("is-selected", selected)
                    on("click", EventRule.stop)(_ => selectItem(item))

                    itemRendererProperty.get match {
                      case Some(renderer) =>
                        renderer(item, selected)
                      case None =>
                        div {
                          classes = Seq("ui-combo-box__item-text")
                          text(converterProperty.get(item)) {}
                        }
                    }
                  }
                }
              }
            }

            footerRendererProperty.get.foreach { renderer =>
              div {
                classes = Seq("ui-combo-box__footer")
                renderer
              }
            }
          }
        }
      }

      observeChecks()
      Fields.register(this, standalone)
    }
  }

  override protected def setPlaceholder(value: String): Unit =
    placeholderProperty.set(Option(value).getOrElse(""))

  def toggle(): Unit =
    if (editableProperty.get) openProperty.set(!openProperty.get)
    else openProperty.set(false)

  def selectItem(item: T): Unit =
    if (editableProperty.get) {
      if (multipleSelectionProperty.get) {
        val index = selectionProperty.snapshot.indexWhere(isSame(_, item))
        if (index >= 0) selectionProperty.removeAt(index)
        else selectionProperty.add(item)
      } else {
        selectionProperty.setAll(Seq(item))
        openProperty.set(false)
      }
      dirtyProperty.set(true)
    }

  // The value and the selection follow each other. 1.x hid each one's write from the other's listener with a flag, which
  // Property's queued delivery would outlive, and with several items selected loading [c, d] kept only [c]; each side
  // skips its echo instead (Prop. 10.4, E-P39).
  private def installObservers(): Unit = {
    // 1.x's observer of the selection ran at once.
    value.set(selectionProperty.asSeq.headOption.getOrElse(null.asInstanceOf[T]))
    selectionSubscription = own(selectionProperty.onChange { _ =>
      Property.batch {
        value.set(selectionProperty.asSeq.headOption.getOrElse(null.asInstanceOf[T]))
        valueSubscription.skipPending()
      }
    })
    valueSubscription = own(value.onChange { (_, value) =>
      Property.batch {
        if (value == null) selectionProperty.clear()
        else selectionProperty.setAll(Seq(canonicalItem(value)))
        selectionSubscription.skipPending()
      }
    })
    own(itemsProperty.onChange(_ => reconcileSelection()))
    own(identityProperty.onChange((_, _) => reconcileSelection()))
    own(editableProperty.observe { editable =>
      if (!editable) openProperty.set(false)
    })
  }

  private def reconcileSelection(): Unit = {
    val reconciled = selectionProperty.snapshot.map(canonicalItem)
    val changed    = reconciled.length != selectionProperty.size ||
      reconciled.zip(selectionProperty.snapshot).exists { case (next, current) =>
        next.asInstanceOf[AnyRef] ne current.asInstanceOf[AnyRef]
      }
    if (changed) selectionProperty.setAll(reconciled)
  }

  private def canonicalItem(value: T): T =
    itemsProperty.iterator.find(isSame(_, value)).getOrElse(value)

  private def selectedProperty(item: T): ReadOnlyProperty[Boolean] =
    computed { selectionProperty().iterator.exists(isSame(_, item)) }

  private def isSame(left: T, right: T): Boolean = {
    val leftValue  = left.asInstanceOf[Any]
    val rightValue = right.asInstanceOf[Any]
    if (leftValue == null || rightValue == null) leftValue == rightValue
    else identityProperty.get(left) == identityProperty.get(right)
  }

  private def handleKey(key: String): Unit =
    if (!editableProperty.get) openProperty.set(false)
    else key match {
      case "ArrowDown" | "ArrowUp" => openProperty.set(true)
      case "Enter" | " "           => toggle()
      case _                       => openProperty.set(false)
    }
}

object ComboBox {
  type ItemRenderer[T] =
    (T, ReadOnlyProperty[Boolean]) => AbstractComponent ?=> Unit
  type ValueRenderer[T] = T => AbstractComponent ?=> Unit
  type FooterRenderer   = AbstractComponent ?=> Unit

  private val ClosedKeys = Keys("ArrowDown", "ArrowUp", "Enter", " ").prevent
  private val OpenKeys   = Keys("ArrowDown", "ArrowUp", "Enter", " ", "Escape").prevent

  export Editable.{editable, editable_=, editableProperty}
  export Placeholder.{placeholder, placeholder_=}

  /** A combo box bound to the model's member that `selector` names (2.0, 7.2; D4); it picks values of the member's type. */
  inline def comboBox[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V])(
      body: ComboBox[V] ?=> Unit
  )(using parent: AbstractComponent): ComboBox[V] =
    bound[V](FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), Converter.identityInstance[V]), None)(
      body
    )

  inline def valueComboBox[M, V](using form: Formular[M])(inline selector: M => V)(
      body: ComboBox[V] ?=> Unit
  )(using parent: AbstractComponent): ComboBox[V] =
    bound[V](FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), Converter.identityInstance[V]), None)(body)

  /** A combo box bound by name to a holder of `T` (D5). */
  def comboBox[T](
      name: String,
      standalone: Boolean = false
  )(body: ComboBox[T] ?=> Unit)(using AbstractComponent, TypeToken[T]): ComboBox[T] = {
    val control = new ComboBox[T](name, standalone, body, Some(summon[TypeToken[T]]))
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control) {}
  }

  /** A combo box no form binds, whose value type is not needed: a table cell's editor. */
  private[ui] def unbound[T](name: String)(body: ComboBox[T] ?=> Unit)(using AbstractComponent): ComboBox[T] =
    DslLayer.child(new ComboBox[T](name, true, body, None)) {}

  private[forms] def bound[T](binding: FieldBinding, token: Option[TypeToken[T]])(body: ComboBox[T] ?=> Unit)(using
      AbstractComponent
  ): ComboBox[T] = {
    val control = new ComboBox[T](binding.name, false, body, token)
    control.fieldBinding = binding
    DslLayer.child(control) {}
  }

  def items[T](using comboBox: ComboBox[T]): ListProperty[T] = comboBox.itemsProperty

  def items_=[T](using comboBox: ComboBox[T])(value: IterableOnce[T]): Unit =
    comboBox.itemsProperty.setAll(value)

  def selection[T](using comboBox: ComboBox[T]): ListProperty[T] = comboBox.selectionProperty

  def converter[T](using comboBox: ComboBox[T]): T => String = comboBox.converterProperty.get

  def converter_=[T](using comboBox: ComboBox[T])(value: T => String): Unit =
    comboBox.converterProperty.set(value)

  def identityBy[T](using comboBox: ComboBox[T]): T => Any = comboBox.identityProperty.get

  def identityBy_=[T](using comboBox: ComboBox[T])(value: T => Any): Unit =
    comboBox.identityProperty.set(value)

  def selectionText[T](using comboBox: ComboBox[T]): Seq[T] => String =
    comboBox.selectionTextProperty.get

  def selectionText_=[T](using comboBox: ComboBox[T])(value: Seq[T] => String): Unit =
    comboBox.selectionTextProperty.set(value)

  def rowHeight(using comboBox: ComboBox[?]): Double = comboBox.rowHeightProperty.get

  def rowHeight_=(value: Double)(using comboBox: ComboBox[?]): Unit =
    comboBox.rowHeightProperty.set(value)

  def dropdownHeight(using comboBox: ComboBox[?]): Double = comboBox.dropdownHeightProperty.get

  def dropdownHeight_=(value: Double)(using comboBox: ComboBox[?]): Unit =
    comboBox.dropdownHeightProperty.set(value)

  def dropdownWidth(using comboBox: ComboBox[?]): Option[Double] =
    comboBox.dropdownWidthProperty.get

  def dropdownWidth_=(value: Double)(using comboBox: ComboBox[?]): Unit =
    comboBox.dropdownWidthProperty.set(Some(value))

  def multiSelect(using comboBox: ComboBox[?]): Boolean =
    comboBox.multipleSelectionProperty.get

  def multiSelect_=(value: Boolean)(using comboBox: ComboBox[?]): Unit =
    comboBox.multipleSelectionProperty.set(value)

  def itemRenderer[T](using comboBox: ComboBox[T])(renderer: ItemRenderer[T]): Unit =
    comboBox.itemRendererProperty.set(Some(renderer))

  def valueRenderer[T](using comboBox: ComboBox[T])(renderer: ValueRenderer[T]): Unit =
    comboBox.valueRendererProperty.set(Some(renderer))

  def footerRenderer(using comboBox: ComboBox[?])(renderer: FooterRenderer): Unit =
    comboBox.footerRendererProperty.set(Some(renderer))
}
