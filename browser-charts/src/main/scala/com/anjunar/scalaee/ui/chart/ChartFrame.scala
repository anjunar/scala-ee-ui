package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{ReadOnlyProperty, Tracking}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.{ElementComponent, TextComponent}
import com.anjunar.scalaee.ui.i18n.RuntimeMessage
import com.anjunar.scalaee.ui.svg.{Path, Rect, Svg}
import com.anjunar.scalaee.ui.text.TextValue

/** What every kind of chart has around its drawing: a caption, a sentence for a screen reader, a notice and a legend. Its
  * element is a `figure`, which its caption names.
  */
abstract class ChartFrame private[ui] () extends ElementComponent:
  override val tagName: String = "figure"

  private[ui] val settings                                     = new ChartSettings
  private[ui] val captionSetting: Setting[String]              = new Setting(settings)
  private[ui] val positionSetting: Setting[LegendPosition]     = new Setting(settings)
  private[ui] val emptySetting: Setting[String]                = new Setting(settings)

  private var caption: TextPart | Null        = null
  private var summary: TextPart | Null        = null
  private var notice: TextPart | Null         = null
  private var legend: LegendElement | Null    = null
  private var position: LegendPosition | Null = null

  /** What the class of the chart's kind is called. */
  private[ui] def kindClass: String

  /** A message in the page's language, a tracked read of it. */
  private[ui] final def say(message: RuntimeMessage)(using Tracking): String = environment.i18n.translate(message)

  /** Shows what is around the drawing; `drawing` mounts that between the two. */
  private[ui] final def showFrame(scene: FrameScene, walk: PartWalk)(drawing: PartWalk => Unit): Unit =
    if scene.position != position then
      ChartFrame.positionClass(position).foreach(removeClass)
      ChartFrame.positionClass(scene.position).foreach(addClass)
      position = scene.position
    caption = walk.text(caption, scene.caption)(new TextPart("figcaption", "ui-chart-caption", _))
    summary = walk.text(summary, scene.summary)(new TextPart("p", "ui-chart-summary", _))
    drawing(walk)
    notice = walk.text(notice, scene.notice)(new TextPart("p", "ui-chart-notice", _))
    legend = walk.part(legend, scene.legend.nonEmpty)(new LegendElement)
    if legend != null then legend.show(scene.legend)

private[ui] object ChartFrame:

  private def positionClass(position: LegendPosition | Null): Option[String] = position match
    case LegendPosition.Top   => Some("ui-chart--legend-top")
    case LegendPosition.Right => Some("ui-chart--legend-right")
    case _                    => None

  def caption(using chart: ChartFrame): String = chart.captionSetting.or("")
  def caption_=[N](value: N)(using TextValue[N], ChartFrame): Unit =
    val chart = summon[ChartFrame]
    chart.captionSetting.setText(value)(using summon[TextValue[N]], chart)

  def legendPosition(using chart: ChartFrame): LegendPosition = chart.positionSetting.or(LegendPosition.Bottom)
  def legendPosition_=(value: LegendPosition | ReadOnlyProperty[LegendPosition])(using chart: ChartFrame): Unit =
    chart.positionSetting.set(value)

  def emptyText(using chart: ChartFrame): String =
    chart.emptySetting.or(chart.environment.i18n.resolveNow(ChartTexts.empty))
  def emptyText_=[N](value: N)(using TextValue[N], ChartFrame): Unit =
    val chart = summon[ChartFrame]
    chart.emptySetting.setText(value)(using summon[TextValue[N]], chart)

/** The names of the series, each beside a small mark of its kind and colour. */
private[ui] final class LegendElement extends ElementComponent:
  val tagName       = "ul"
  private val items = new PartList[LegendPart](this)(new LegendItem(_))

  override def compose(): Unit            = addClass("ui-chart-legend")
  def show(parts: Vector[LegendPart]): Unit = items.show(parts)

private[ui] final class LegendItem(private var shown: LegendPart) extends PartElement[LegendPart]:
  val tagName                            = "li"
  private var swatch: Svg | Null         = null
  private var node: TextComponent | Null = null

  override def compose(): Unit =
    val mark = Runtime.mount(new Svg, this)
    swatch = mark
    mark.setAttribute("width", "14")
    mark.setAttribute("height", "10")
    mark.setAttribute("aria-hidden", "true")
    shown.symbol match
      case LegendSymbol.Bar =>
        val bar = Runtime.mount(new Rect, mark)
        bar.addClass("ui-chart-bar")
        bar.setAttribute("x", "2")
        bar.setAttribute("width", "10")
        bar.setAttribute("height", "10")
        bar.setAttribute("fill", "currentColor")
      case LegendSymbol.Line =>
        val line = Runtime.mount(new Path, mark)
        line.addClass("ui-chart-line-path")
        line.setAttribute("d", "M1 5H13")
        line.setAttribute("stroke", "currentColor")
        line.setAttribute("stroke-width", "2")
        line.setAttribute("stroke-linecap", "round")
    node = Runtime.mount(new TextComponent(shown.text), this)
    showLook()

  def show(part: LegendPart): Unit =
    val before = shown
    shown = part
    if part.text != before.text then node.nn.setText(part.text)
    if part.look != before.look then showLook()

  private def showLook(): Unit =
    val look = shown.look
    setClasses("ui-chart-legend-item" :: (if look.ownClass.isEmpty then Nil else List(look.ownClass)))
    LookWriter.write(swatch.nn, List("ui-chart-swatch"), look, withOwnClass = false)

private[ui] object LookWriter:

  /** The classes and the colour of a series at one of its elements. The colour is the attribute `color`, which every rule
    * of a stylesheet beats, and the application's own is a style, which beats them.
    */
  def write(element: ElementComponent, classes: List[String], look: SeriesLook, withOwnClass: Boolean): Unit =
    element.setClasses(classes ::: look.classes ::: (if withOwnClass && look.ownClass.nonEmpty then List(look.ownClass) else Nil))
    element.setAttribute("color", look.color)
    if look.ownColor.nonEmpty then element.setStyle("color", look.ownColor)
    else if element.host.style("color").isDefined then element.removeStyle("color")
