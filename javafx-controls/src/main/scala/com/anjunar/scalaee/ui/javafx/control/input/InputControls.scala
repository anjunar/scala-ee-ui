package com.anjunar.scalaee.ui.javafx.control.input

import com.anjunar.scalaee.property.javafx.asFxDoubleProperty
import com.anjunar.scalaee.property.ReadOnlyListProperty
import com.anjunar.scalaee.property.javafx.asObservableList
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{ControlComponent, HasEditable, HasGraphicSlot, HasItems, HasPromptText, HasText, HasValue}
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.dsl.HasOrientation
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxObservables, FxThreadGuard}
import java.time.LocalDate
import javafx.beans.{Observable, property as jfxp}
import javafx.collections.ObservableList
import javafx.geometry.{HPos, Orientation, VPos}
import javafx.scene.{Node, control as jfxc}
import javafx.scene.paint.Color
import javafx.util.{StringConverter, Subscription}

class ChoiceBox[T] extends ControlComponent[jfxc.ChoiceBox[T]] with HasItems[T] with HasValue[T] {
  override protected def createNode(): jfxc.ChoiceBox[T] = new jfxc.ChoiceBox[T]()

  override private[ui] def getItemsList: ObservableList[T] = node.getItems
  override private[ui] def setItemsList(list: ObservableList[T]): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ChoiceBox.items")
    node.setItems(list)
  }

  override private[ui] def getRawValue: T | Null = node.getValue
  override private[ui] def setRawValue(v: T | Null): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ChoiceBox.value")
    node.setValue(v.asInstanceOf[T])
  }
  override private[ui] def fxValueProperty: jfxp.Property[T] = node.valueProperty()
}

object ChoiceBox {
  def choiceBox[T]()(body: ChoiceBox[T] ?=> Unit = (_: ChoiceBox[T]) ?=> ())(using AbstractComponent): ChoiceBox[T] =
    DslLayer.child(new ChoiceBox[T]())(body)

  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def choiceBox[T](items: ReadOnlyListProperty[T])(body: ChoiceBox[T] ?=> Unit)(using
      AbstractComponent
  ): ChoiceBox[T] =
    choiceBox[T](items.asObservableList(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(body)

  def choiceBox[T](items: ObservableList[T])(body: ChoiceBox[T] ?=> Unit)(using
      AbstractComponent
  ): ChoiceBox[T] =
    DslLayer.child(new ChoiceBox[T]()) { cb ?=>
      cb.setItemsList(items)
      body(using cb)
    }

  def choiceConverter[T](conv: StringConverter[T])(using
      scope: AbstractComponent,
      target: ChoiceBox[T]
  ): Unit = {
    val cb = DslLayer.innermost(target, scope, "choiceConverter")
    FxThreadGuard.checkNodeMutation(cb.node, "ChoiceBox.converter")
    cb.node.setConverter(conv)
  }
}

class ComboBox[T]
    extends ControlComponent[jfxc.ComboBox[T]]
    with HasItems[T]
    with HasValue[T]
    with HasPromptText
    with HasEditable {

  override protected def createNode(): jfxc.ComboBox[T] = new jfxc.ComboBox[T]()

  override private[ui] def getItemsList: ObservableList[T] = node.getItems
  override private[ui] def setItemsList(list: ObservableList[T]): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ComboBox.items")
    node.setItems(list)
  }

  override private[ui] def getRawValue: T | Null = node.getValue
  override private[ui] def setRawValue(v: T | Null): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ComboBox.value")
    node.setValue(v.asInstanceOf[T])
  }
  override private[ui] def fxValueProperty: jfxp.Property[T] = node.valueProperty()

  override private[ui] def getPromptTextValue: String =
    Option(node.getPromptText).getOrElse("")
  override private[ui] def setPromptTextValue(value: String): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ComboBox.promptText")
    node.setPromptText(value)
  }

  override private[ui] def getEditableValue: Boolean = node.isEditable
  override private[ui] def setEditableValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ComboBox.editable")
    node.setEditable(value)
  }
}

object ComboBox {
  def comboBox[T]()(body: ComboBox[T] ?=> Unit = (_: ComboBox[T]) ?=> ())(using AbstractComponent): ComboBox[T] =
    DslLayer.child(new ComboBox[T]())(body)

  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def comboBox[T](items: ReadOnlyListProperty[T])(body: ComboBox[T] ?=> Unit)(using
      AbstractComponent
  ): ComboBox[T] =
    comboBox[T](items.asObservableList(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(body)

  def comboBox[T](items: ObservableList[T])(body: ComboBox[T] ?=> Unit)(using
      AbstractComponent
  ): ComboBox[T] =
    DslLayer.child(new ComboBox[T]()) { cb ?=>
      cb.setItemsList(items)
      body(using cb)
    }

  def comboConverter[T](conv: StringConverter[T])(using
      scope: AbstractComponent,
      target: ComboBox[T]
  ): Unit = {
    val cb = DslLayer.innermost(target, scope, "comboConverter")
    FxThreadGuard.checkNodeMutation(cb.node, "ComboBox.converter")
    cb.node.setConverter(conv)
  }

  def visibleRowCount[T](count: Int)(using
      scope: AbstractComponent,
      target: ComboBox[T]
  ): Unit = {
    val cb = DslLayer.innermost(target, scope, "visibleRowCount")
    FxThreadGuard.checkNodeMutation(cb.node, "ComboBox.visibleRowCount")
    cb.node.setVisibleRowCount(count)
  }
}

class DatePicker
    extends ControlComponent[jfxc.DatePicker]
    with HasValue[LocalDate]
    with HasPromptText
    with HasEditable {

  override protected def createNode(): jfxc.DatePicker = new jfxc.DatePicker()

  override private[ui] def getRawValue: LocalDate | Null = node.getValue
  override private[ui] def setRawValue(v: LocalDate | Null): Unit = {
    FxThreadGuard.checkNodeMutation(node, "DatePicker.value")
    node.setValue(v)
  }
  override private[ui] def fxValueProperty: jfxp.Property[LocalDate] = node.valueProperty()

  override private[ui] def getPromptTextValue: String =
    Option(node.getPromptText).getOrElse("")
  override private[ui] def setPromptTextValue(value: String): Unit = {
    FxThreadGuard.checkNodeMutation(node, "DatePicker.promptText")
    node.setPromptText(value)
  }

  override private[ui] def getEditableValue: Boolean = node.isEditable
  override private[ui] def setEditableValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(node, "DatePicker.editable")
    node.setEditable(value)
  }
}

object DatePicker {
  def datePicker(body: DatePicker ?=> Unit = ())(using AbstractComponent): DatePicker =
    DslLayer.child(new DatePicker())(body)

  def showWeekNumbers[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< DatePicker): Boolean =
    ev(scope).node.isShowWeekNumbers

  def showWeekNumbers_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< DatePicker): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "DatePicker.showWeekNumbers")
    n.setShowWeekNumbers(value)
  }
}

class ColorPicker(initial: Color = Color.WHITE)
    extends ControlComponent[jfxc.ColorPicker]
    with HasValue[Color] {

  override protected def createNode(): jfxc.ColorPicker = new jfxc.ColorPicker(initial)

  override private[ui] def getRawValue: Color | Null = node.getValue
  override private[ui] def setRawValue(v: Color | Null): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ColorPicker.value")
    node.setValue(v)
  }
  override private[ui] def fxValueProperty: jfxp.Property[Color] = node.valueProperty()
}

object ColorPicker {
  def colorPicker(initial: Color = Color.WHITE)(
      body: ColorPicker ?=> Unit = ()
  )(using AbstractComponent): ColorPicker =
    DslLayer.child(new ColorPicker(initial))(body)
}

class Slider(minVal: Double = 0.0, maxVal: Double = 100.0, initVal: Double = 0.0)
    extends ControlComponent[jfxc.Slider]
    with HasOrientation {

  override protected def createNode(): jfxc.Slider = new jfxc.Slider(minVal, maxVal, initVal)

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Slider.orientation")
    node.setOrientation(value)
  }
}

object Slider {
  def slider(min: Double = 0.0, max: Double = 100.0, initial: Double = 0.0)(
      body: Slider ?=> Unit = ()
  )(using AbstractComponent): Slider =
    DslLayer.child(new Slider(min, max, initial))(body)

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindSliderValue[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< Slider): Subscription =
    bindSliderValue[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindSliderValue[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< Slider): Subscription =
    FxObservables.bindBidirectional(ev(scope).node.valueProperty(), prop)(using scope)

  def showTickLabels[C <: AbstractComponent](using scope: C)(using ev: C <:< Slider): Boolean =
    ev(scope).node.isShowTickLabels

  def showTickLabels_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Slider): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Slider.showTickLabels")
    n.setShowTickLabels(value)
  }

  def showTickMarks[C <: AbstractComponent](using scope: C)(using ev: C <:< Slider): Boolean =
    ev(scope).node.isShowTickMarks

  def showTickMarks_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Slider): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Slider.showTickMarks")
    n.setShowTickMarks(value)
  }

  def majorTickUnit[C <: AbstractComponent](using scope: C)(using ev: C <:< Slider): Double =
    ev(scope).node.getMajorTickUnit

  def majorTickUnit_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< Slider): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Slider.majorTickUnit")
    n.setMajorTickUnit(value)
  }

  def snapToTicks[C <: AbstractComponent](using scope: C)(using ev: C <:< Slider): Boolean =
    ev(scope).node.isSnapToTicks

  def snapToTicks_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Slider): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Slider.snapToTicks")
    n.setSnapToTicks(value)
  }
}

class Spinner[T](factory: jfxc.SpinnerValueFactory[T])
    extends ControlComponent[jfxc.Spinner[T]]
    with HasValue[T]
    with HasEditable {

  override protected def createNode(): jfxc.Spinner[T] = new jfxc.Spinner[T](factory)

  override private[ui] def getRawValue: T | Null = node.getValue
  override private[ui] def setRawValue(v: T | Null): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Spinner.value")
    if (node.getValueFactory != null) node.getValueFactory.setValue(v.asInstanceOf[T])
  }
  override private[ui] def fxValueProperty: jfxp.Property[T] = {
    val vf = node.getValueFactory
    if (vf == null) throw new IllegalStateException("Spinner has no SpinnerValueFactory.")
    vf.valueProperty()
  }

  override private[ui] def getEditableValue: Boolean = node.isEditable
  override private[ui] def setEditableValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Spinner.editable")
    node.setEditable(value)
  }
}

object Spinner {
  def spinner[T](factory: jfxc.SpinnerValueFactory[T])(
      body: Spinner[T] ?=> Unit = (_: Spinner[T]) ?=> ()
  )(using AbstractComponent): Spinner[T] =
    DslLayer.child(new Spinner[T](factory))(body)

  def intSpinner(min: Int, max: Int, initial: Int = 0, step: Int = 1)(
      body: Spinner[Integer] ?=> Unit = ()
  )(using AbstractComponent): Spinner[Integer] =
    spinner(new jfxc.SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, initial, step))(body)

  def doubleSpinner(min: Double, max: Double, initial: Double = 0.0, step: Double = 1.0)(
      body: Spinner[java.lang.Double] ?=> Unit = ()
  )(using AbstractComponent): Spinner[java.lang.Double] =
    spinner(new jfxc.SpinnerValueFactory.DoubleSpinnerValueFactory(min, max, initial, step))(body)
}

class ScrollBar extends ControlComponent[jfxc.ScrollBar] with HasOrientation {
  override protected def createNode(): jfxc.ScrollBar = new jfxc.ScrollBar()

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ScrollBar.orientation")
    node.setOrientation(value)
  }
}

object ScrollBar {
  def scrollBar(body: ScrollBar ?=> Unit = ())(using AbstractComponent): ScrollBar =
    DslLayer.child(new ScrollBar())(body)

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindScrollValue[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< ScrollBar): Subscription =
    bindScrollValue[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindScrollValue[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< ScrollBar): Subscription =
    FxObservables.bindBidirectional(ev(scope).node.valueProperty(), prop)(using scope)
}

class ProgressIndicator(initial: Double = jfxc.ProgressIndicator.INDETERMINATE_PROGRESS)
    extends ControlComponent[jfxc.ProgressIndicator] {
  override protected def createNode(): jfxc.ProgressIndicator =
    new jfxc.ProgressIndicator(initial)
}

object ProgressIndicator {
  def progressIndicator(initial: Double = jfxc.ProgressIndicator.INDETERMINATE_PROGRESS)(
      body: ProgressIndicator ?=> Unit = ()
  )(using AbstractComponent): ProgressIndicator =
    DslLayer.child(new ProgressIndicator(initial))(body)

  def progress[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< ProgressIndicator): Double =
    ev(scope).node.getProgress

  def progress_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< ProgressIndicator): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ProgressIndicator.progress")
    n.setProgress(value)
  }

  def progress_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< ProgressIndicator, src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "ProgressIndicator.progress")
        comp.node.setProgress(v)
      }
    })
  }
}

class ProgressBar(initial: Double = jfxc.ProgressIndicator.INDETERMINATE_PROGRESS)
    extends ProgressIndicator(initial) {
  override protected def createNode(): jfxc.ProgressBar = new jfxc.ProgressBar(initial)
}

object ProgressBar {
  def progressBar(initial: Double = jfxc.ProgressIndicator.INDETERMINATE_PROGRESS)(
      body: ProgressBar ?=> Unit = ()
  )(using AbstractComponent): ProgressBar =
    DslLayer.child(new ProgressBar(initial))(body)
}

class Separator(initial: Orientation = Orientation.HORIZONTAL)
    extends ControlComponent[jfxc.Separator]
    with HasOrientation {

  override protected def createNode(): jfxc.Separator = new jfxc.Separator(initial)

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Separator.orientation")
    node.setOrientation(value)
  }
}

object Separator {
  def separator(orientation: Orientation = Orientation.HORIZONTAL)(
      body: Separator ?=> Unit = ()
  )(using AbstractComponent): Separator =
    DslLayer.child(new Separator(orientation))(body)

  def separatorHalignment[C <: AbstractComponent](value: HPos)(using
      scope: C
  )(using ev: C <:< Separator): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Separator.halignment")
    n.setHalignment(value)
  }

  def separatorValignment[C <: AbstractComponent](value: VPos)(using
      scope: C
  )(using ev: C <:< Separator): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Separator.valignment")
    n.setValignment(value)
  }
}

final class TooltipHostNode(val tooltip: jfxc.Tooltip) extends HostNode {
  override def underlying: jfxc.Tooltip = tooltip
}

/** Rich `Tooltip` component mounted as a Detached Child of any [[NodeComponent]] (§3.2, §4.1). */
class Tooltip extends AbstractComponent with HasText with HasGraphicSlot {
  private var tipRef: jfxc.Tooltip | Null = null

  final def tooltip: jfxc.Tooltip = {
    checkAlive("tooltip")
    Option(tipRef).getOrElse(throw new IllegalStateException("Tooltip not mounted."))
  }

  override final def isVirtual: Boolean = false

  override private[ui] def createHostNode(): HostNode = {
    val t = new jfxc.Tooltip()
    tipRef = t
    new TooltipHostNode(t)
  }

  override private[ui] def getTextValue: String = Option(tooltip.getText).getOrElse("")
  override private[ui] def setTextValue(value: String): Unit = tooltip.setText(value)

  override private[ui] def graphicProperty: jfxp.Property[Node] = tooltip.graphicProperty()

  // The previous caption's subscription is closed; the tooltip keeps it until it is released (M1).
  private var textBinding = com.anjunar.scalaee.property.Subscription.empty

  private[control] def bindCaption[T](text: T)(using tv: FxTextValue[T]): Unit = {
    textBinding.close()
    textBinding = FxTextValue.applyTo(text)(setTextValue)(using tv, this)
  }

  override protected def onDispose(): Unit = {
    super.onDispose()
    val t = tipRef
    tipRef = null
    textBinding = com.anjunar.scalaee.property.Subscription.empty
    if (t != null) {
      if (t.isShowing) t.hide()
      t.setGraphic(null)
    }
  }
}

object Tooltip {
  private[control] def installedOn(owner: NodeComponent[?]): Option[Tooltip] =
    owner.detachedChildren.collectFirst { case tip: Tooltip => tip }

  def tooltip[T, C <: AbstractComponent](text: T)(body: Tooltip ?=> Unit = ())(using
      scope: C
  )(using ev: C <:< NodeComponent[?], tv: FxTextValue[T]): Tooltip = {
    val owner = ev(scope)
    val node = owner.node
    FxThreadGuard.checkNodeMutation(node, "Tooltip.install")
    require(installedOn(owner).isEmpty, "Node already has a mounted tooltip.")
    DslLayer.detached(new Tooltip(), owner) { mounted ?=>
      val tip = mounted.tooltip
      mounted.bindCaption(text)
      body(using mounted)
      node match {
        case control: jfxc.Control =>
          control.setTooltip(tip)
          mounted.ownFx(() => if (control.getTooltip eq tip) control.setTooltip(null))
        case _ =>
          jfxc.Tooltip.install(node, tip)
          mounted.ownFx(() => jfxc.Tooltip.uninstall(node, tip))
      }
    }
  }
}
