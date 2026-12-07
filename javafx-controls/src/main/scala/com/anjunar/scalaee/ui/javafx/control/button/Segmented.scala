package com.anjunar.scalaee.ui.javafx.control.button

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.component.PaneComponent
import javafx.beans.property.{ObjectProperty, Property, SimpleObjectProperty}
import javafx.collections.ListChangeListener
import javafx.scene.{Node, control as jfxc, layout as jfxl}

import scala.jdk.CollectionConverters.*

/** Single choice as a row of native toggle buttons ("segmented control", §4.5), e.g. `Glob | Regex`.
  *
  * Every `ToggleButton` child becomes a segment: it joins [[group]], gets the style class `segment`
  * and stands for the choice in its `userData`. [[value]] follows the selected segment and selects
  * the matching segment when set. Once a segment is selected one stays selected: clicking it again
  * does not clear the choice. The bar itself has the style class `segmented-bar`.
  */
final class SegmentedBar[T] extends jfxl.HBox {
  val group: jfxc.ToggleGroup  = new jfxc.ToggleGroup
  val value: ObjectProperty[T] = new SimpleObjectProperty[T](this, "value")
  private var syncing          = false

  getStyleClass.add("segmented-bar")

  getChildren.addListener((change: ListChangeListener.Change[? <: Node]) =>
    while (change.next()) {
      change.getRemoved.asScala.foreach {
        case toggle: jfxc.ToggleButton if toggle.getToggleGroup eq group => toggle.setToggleGroup(null)
        case _                                                         => ()
      }
      change.getAddedSubList.asScala.foreach {
        case toggle: jfxc.ToggleButton => adopt(toggle)
        case _                         => ()
      }
    }
  )

  group.selectedToggleProperty().addListener((_, previous, selected) =>
    if (selected == null) {
      // A click on the selected segment would clear the choice; keep it.
      if (!syncing && previous != null && segments.exists(_ eq previous)) previous.setSelected(true)
    } else if (!syncing) {
      syncing = true
      try value.set(selected.getUserData.asInstanceOf[T])
      finally syncing = false
    }
  )

  value.addListener((_, _, choice) => if (!syncing) select(choice))

  /** Appends a segment for `choice` with a plain text label. */
  def add(choice: T, text: String): jfxc.ToggleButton = {
    val toggle = new jfxc.ToggleButton(text)
    toggle.setUserData(choice)
    getChildren.add(toggle)
    toggle
  }

  def segments: Seq[jfxc.ToggleButton] =
    getChildren.asScala.iterator.collect { case toggle: jfxc.ToggleButton => toggle }.toSeq

  /** Selects the segment of the current [[value]] again, e.g. after a segment's `userData` changed. */
  def resync(): Unit = select(value.get)

  private def adopt(toggle: jfxc.ToggleButton): Unit = {
    if (!toggle.getStyleClass.contains("segment")) toggle.getStyleClass.add("segment")
    toggle.setToggleGroup(group)
    if (value.get != null && toggle.getUserData == value.get) {
      syncing = true
      try toggle.setSelected(true)
      finally syncing = false
    }
  }

  private def select(choice: T): Unit = {
    syncing = true
    try
      segments.find(_.getUserData == choice) match {
        case Some(toggle) => toggle.setSelected(true)
        case None         => Option(group.getSelectedToggle).foreach(_.setSelected(false))
      }
    finally syncing = false
  }
}

/** DSL wrapper around [[SegmentedBar]]: `segmented(choice) { segment(A, "A"); segment(B, "B") }`. */
class Segmented[T] extends PaneComponent[SegmentedBar[T]] {
  override protected def createNode(): SegmentedBar[T] = new SegmentedBar[T]
}

object Segmented {

  /** Segmented bar whose selection is bound two-way to `value`. */
  def segmented[T](value: Property[T])(body: Segmented[T] ?=> Unit)(using AbstractComponent): Segmented[T] =
    DslLayer.child(new Segmented[T]) { bar ?=>
      val node = bar.node
      node.value.bindBidirectional(value)
      bar.ownFx(() => node.value.unbindBidirectional(value))
      body(using bar)
      node.resync()
    }

  /** One segment of the enclosing [[segmented]] bar standing for `choice`. */
  def segment[T, L](choice: T, label: L)(body: ToggleButton ?=> Unit = ())(using
      parent: AbstractComponent,
      bar: Segmented[T],
      tv: FxTextValue[L]
  ): ToggleButton =
    ToggleButton.toggleButton(label) { toggle ?=>
      toggle.node.setUserData(choice)
      body(using toggle)
      bar.node.resync()
    }
}
