package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{computedWith, Equality, ReadOnlyListProperty, ReadOnlyProperty, Tracking}
import com.anjunar.scalaee.ui.browser.Keys
import com.anjunar.scalaee.ui.chart.format.NumberFormat
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{Div, ElementComponent}
import com.anjunar.scalaee.ui.svg.{Path, Svg}

/** A chart with two axes: lines, bars, or both (12.10).
  *
  * {{{
  * cartesianChart(sales) {
  *   caption = i18n"Revenue and plan by month"
  *   xAxis(_.month) {}
  *   barSeries(i18n"Revenue", _.revenue) {}
  *   lineSeries(i18n"Plan", _.plan) { curve = Curve.Smooth }
  * }
  * }}}
  *
  * It follows its rows and its settings, and writes what has changed. What is geometry is SVG, what is a text is HTML, and
  * the browser lays both out: the chart knows no size, needs none, and is the same from a server, in the browser and in a
  * page that runs on a server. Tooltips are the stylesheet's alone. The application's stylesheet has to have the rules of
  * `Chart.css`, without which there is no layout.
  *
  * Its axes and series are made in its block. `seriesVisible` shows and hides one later.
  */
final class CartesianChart[T] private[ui] (
    rows: Tracking ?=> IndexedSeq[T],
    private[ui] val rowCount: () => Int,
    configure: CartesianChart[T] ?=> Unit
) extends ChartFrame:
  private[ui] val slotsSetting: Setting[Int] = new Setting(settings)

  private[ui] val y: ChartAxis[Double]           = new ChartAxis[Double](this, ChartValue.double, isX = false)
  private[ui] var series: Vector[ChartSeries[T]] = Vector.empty
  private var x: XValues[T, ?] | Null            = null
  private var pick: (ChartSlot[T] => Unit) | Null = null
  private var isBuilt                            = false

  private var scene: CartesianScene[T] | Null = null
  private var yTitle: TextPart | Null         = null
  private var xTitle: TextPart | Null         = null
  private var yAxis: YAxisElement | Null      = null
  private var xAxis: XAxisElement | Null      = null
  private var plot: PlotElement[T] | Null     = null

  private[ui] def kindClass: String = "ui-chart--cartesian"

  private[ui] def yFormat: Setting[Double => String] = y.formatSetting

  private def building(what: String): Unit =
    if isBuilt then throw new IllegalStateException(s"$what belongs in the block of the chart, which is built already.")

  private[ui] def addX[V](axis: ChartAxis[V], value: T => V): Unit =
    building("xAxis")
    if x != null then throw new IllegalStateException("The chart has an x axis already.")
    x = new XValues(axis, value)

  private[ui] def changeY(): ChartAxis[Double] =
    building("yAxis")
    y

  private[ui] def addSeries(one: ChartSeries[?]): Unit =
    building("A series")
    series = series :+ one.asInstanceOf[ChartSeries[T]]

  private[ui] def pickWith(handler: ChartSlot[T] => Unit): Unit =
    building("onPick")
    pick = handler

  private[ui] def isPickable: Boolean = pick != null

  /** A chart with bars has a band for each row, also while they are hidden: no series moves because another one goes. */
  private[ui] def hasBands: Boolean = x.nn.line == null || series.exists(_.needsBands)

  private[ui] def startsAtZero: Boolean = series.exists(one => one.startsAtZero && one.visibleSetting.or(true))

  override def compose(): Unit =
    addClass("ui-chart")
    addClass(kindClass)
    DslLayer.render(this)(configure)
    isBuilt = true
    val xValues = x
    if xValues == null then
      throw new IllegalStateException(
        "A cartesianChart needs an xAxis, which says where each row stands: cartesianChart(sales) { xAxis(_.month) {} … }."
      )
    if isPickable then addClass("ui-chart--pickable")
    // What the block has mounted itself stays before the chart's own parts.
    val first  = _children.length
    val scenes = computedWith(Equality.reference) {
      settings.follow()
      CartesianLayout.scene(this, xValues, rows)
    }
    own(scenes.observe(show(_, first)))

  private def show(next: CartesianScene[T], first: Int): Unit =
    scene = next
    showFrame(next.frame, new PartWalk(this, first)) { walk =>
      yTitle = walk.text(yTitle, next.yTitle)(new TextPart("div", "ui-chart-title-y", _))
      yAxis = walk.part(yAxis, next.yAxis.ticks.nonEmpty)(new YAxisElement)
      if yAxis != null then yAxis.show(next.yAxis)
      plot = walk.part(plot, isWanted = true)(new PlotElement[T](this))
      plot.nn.show(next)
      xAxis = walk.part(xAxis, next.xAxis.ticks.nonEmpty)(new XAxisElement)
      if xAxis != null then xAxis.show(next.xAxis)
      xTitle = walk.text(xTitle, next.xTitle)(new TextPart("div", "ui-chart-title-x", _))
    }

  private[ui] def picked(part: SlotPart[T]): Unit =
    val handler = pick
    if handler != null then handler(new ChartSlot(part.index, part.item, part.label, scene.nn.valuesAt(part)))

object CartesianChart:

  def cartesianChart[T](data: ReadOnlyListProperty[T])(body: CartesianChart[T] ?=> Unit)(using
      AbstractComponent
  ): CartesianChart[T] =
    DslLayer.child(new CartesianChart[T](data().snapshot, () => data.size, body)) {}

  def cartesianChart[T](data: ReadOnlyProperty[? <: Seq[T]])(body: CartesianChart[T] ?=> Unit)(using
      AbstractComponent
  ): CartesianChart[T] =
    DslLayer.child(new CartesianChart[T](data().toIndexedSeq, () => data.get.size, body)) {}

  /** The chart's caption, which is its name for a screen reader too. */
  export ChartFrame.{caption, caption_=, emptyText, emptyText_=, legendPosition, legendPosition_=}

  /** On a line of numbers or of time: at most so many places have a tooltip, a key's stop and `onPick`. */
  def maxSlots(using chart: CartesianChart[?]): Int = chart.slotsSetting.or(CartesianLayout.MaxSlots)
  def maxSlots_=(value: Int | ReadOnlyProperty[Int])(using chart: CartesianChart[?]): Unit = chart.slotsSetting.set(value)

  /** Calls `handler` with the place that is clicked, or chosen by Enter or the space bar. A chart without it listens to no
    * click.
    */
  def onPick[T](using chart: CartesianChart[T])(handler: ChartSlot[T] => Unit): Unit = chart.pickWith(handler)

/** The texts of the y axis, each at the end of its track, which is where its line is. */
private[ui] final class YAxisElement extends Div:
  private var tracks = ""
  private val ticks  = new PartList[TickPart](this)(new TickElement(_))

  override def compose(): Unit =
    addClass("ui-chart-axis")
    addClass("ui-chart-axis--y")
    setAttribute("aria-hidden", "true")

  def show(axis: AxisScene): Unit =
    if axis.tracks != tracks then
      tracks = axis.tracks
      setStyle("grid-template-rows", tracks)
    ticks.show(axis.ticks)

/** The texts of the x axis. Where there is no room for all of them, the stylesheet hides every second one, and so on. It
  * asks how many `em` its container is wide, so the room that the texts need is the container's font size, and the texts
  * take it back.
  */
private[ui] final class XAxisElement extends Div:
  private var tracks                     = ""
  private var room                       = 0.0
  private var fit: Div | Null            = null
  private var line: Div | Null           = null
  private var ticks: PartList[TickPart] | Null = null

  override def compose(): Unit =
    addClass("ui-chart-axis")
    addClass("ui-chart-axis--x")
    setAttribute("aria-hidden", "true")
    val outer = Runtime.mount(new Div, this)
    outer.addClass("ui-chart-fit")
    val inner = Runtime.mount(new Div, outer)
    inner.addClass("ui-chart-ticks")
    fit = outer
    line = inner
    ticks = new PartList[TickPart](inner)(new TickElement(_))

  def show(axis: AxisScene): Unit =
    if axis.room != room then
      room = axis.room
      fit.nn.setStyle("font-size", s"${NumberFormat.plain(room, 3)}em")
      line.nn.setStyle("font-size", s"${NumberFormat.plain(1 / room, 5)}em")
    if axis.tracks != tracks then
      tracks = axis.tracks
      line.nn.setStyle("grid-template-columns", tracks)
    ticks.nn.show(axis.ticks)

/** The drawing, and over it a field for each place that has a tooltip. */
private[ui] final class PlotElement[T](chart: CartesianChart[T]) extends Div:
  private var grid                                = ""
  private var gridPath: Path | Null               = null
  private var series: PartList[SeriesPart] | Null = null
  private var empty: TextPart | Null              = null
  private var slots: SlotsElement[T] | Null       = null

  override def compose(): Unit =
    addClass("ui-chart-plot")
    val canvas = Runtime.mount(new Svg, this)
    canvas.addClass("ui-chart-canvas")
    canvas.setAttribute("width", "100%")
    canvas.setAttribute("height", "100%")
    canvas.setAttribute("aria-hidden", "true")
    val behind = Runtime.mount(new Svg, canvas)
    PathSpace.set(behind)
    gridPath = PathSpace.path(behind, "ui-chart-grid", grid)
    series = new PartList[SeriesPart](canvas, 1)(part => part.series.marks(part))

  def show(scene: CartesianScene[T]): Unit =
    if scene.grid != grid then
      grid = scene.grid
      gridPath.nn.setAttribute("d", grid)
    series.nn.show(scene.series)
    val walk = new PartWalk(this, 1)
    empty = walk.text(empty, scene.frame.empty)(new TextPart("p", "ui-chart-empty", _))
    slots = walk.part(slots, scene.slots.nonEmpty)(new SlotsElement[T](chart))
    if slots != null then slots.show(scene.slotTracks, scene.slots)

private[ui] final class SlotsElement[T](chart: CartesianChart[T]) extends Div:
  private var tracks = ""
  private val fields = new PartList[SlotPart[T]](this)(new SlotElement[T](chart, this, _))

  override def compose(): Unit = addClass("ui-chart-slots")

  def show(columns: String, slots: Vector[SlotPart[T]]): Unit =
    if columns != tracks then
      tracks = columns
      setStyle("grid-template-columns", tracks)
    fields.show(slots)

  /** The focus goes on with the keys: a chart is one stop of the tab key. */
  def move(from: SlotElement[T], key: String): Unit =
    val last = _children.length - 1
    val here = _children.indexOf(from)
    val next = key match
      case "ArrowLeft"  => Math.max(0, here - 1)
      case "ArrowRight" => Math.min(last, here + 1)
      case "Home"       => 0
      case _            => last
    if next != here then _children(next).asInstanceOf[ElementComponent].host.focus()

/** One place: what a pointer or a key finds, with its tooltip as an attribute that the stylesheet shows. */
private[ui] final class SlotElement[T](chart: CartesianChart[T], slots: SlotsElement[T], private var shown: SlotPart[T])
    extends Div,
      PartElement[SlotPart[T]]:

  override def compose(): Unit =
    setClasses(SlotElement.classes(shown.side))
    setAttribute("tabindex", if shown.isFirst then "0" else "-1")
    setAttribute("role", if chart.isPickable then "button" else "img")
    setAttribute("aria-label", shown.name)
    setAttribute("data-tip", shown.tip)
    if chart.isPickable then
      onHandler("keydown", SlotElement.PickKeys) { event =>
        if event.key == "Enter" || event.key == " " then chart.picked(shown) else slots.move(this, event.key)
      }
      onClickHandler(_ => chart.picked(shown))
    else onHandler("keydown", SlotElement.MoveKeys)(event => slots.move(this, event.key))

  def show(part: SlotPart[T]): Unit =
    if part.side != shown.side then setClasses(SlotElement.classes(part.side))
    if part.isFirst != shown.isFirst then setAttribute("tabindex", if part.isFirst then "0" else "-1")
    if part.name != shown.name then setAttribute("aria-label", part.name)
    if part.tip != shown.tip then setAttribute("data-tip", part.tip)
    shown = part

private object SlotElement:
  val MoveKeys = Keys("ArrowLeft", "ArrowRight", "Home", "End").plain.prevent
  val PickKeys = Keys("ArrowLeft", "ArrowRight", "Home", "End", "Enter", " ").plain.prevent

  private val middle = List("ui-chart-slot")
  private val start  = List("ui-chart-slot", "ui-chart-slot--start")
  private val end    = List("ui-chart-slot", "ui-chart-slot--end")

  def classes(side: Side): List[String] = side match
    case Side.Start  => start
    case Side.Middle => middle
    case Side.End    => end
