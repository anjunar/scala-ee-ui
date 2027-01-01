package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.Tracking
import com.anjunar.scalaee.ui.chart.data.Thinning
import com.anjunar.scalaee.ui.chart.shape.{LinePath, LinePoints}
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.svg.{Path, Svg}

/** A line from value to value. */
final class LineSeries[T] private[ui] (chart: CartesianChart[T], valueOf: T => Double) extends ChartSeries[T](chart, valueOf):
  private[ui] val curveSetting: Setting[Curve]      = setting
  private[ui] val markersSetting: Setting[Boolean]  = setting
  private[ui] val gapsSetting: Setting[Boolean]     = setting
  private[ui] val maxPointsSetting: Setting[Int]    = setting

  private[ui] def needsBands: Boolean                   = false
  private[ui] def startsAtZero: Boolean                 = false
  private[ui] def layer: Int                            = 1
  private[ui] def symbol: LegendSymbol                  = LegendSymbol.Line
  private[ui] def kindClasses(index: Int): List[String] = if index == 0 then Nil else List(s"ui-chart-l${index + 1}")

  private[ui] def shape(plot: Plot, values: Array[Double], place: Int)(using Tracking): SeriesShape =
    val points = thinned(pointsOf(plot, values, gapsSetting.now(false)), Math.max(2, maxPointsSetting.now(LineSeries.MaxPoints)))
    LineShape(
      LinePath.line(points, curveSetting.now(Curve.Linear)),
      if markersSetting.now(points.length <= LineSeries.MaxMarkers) then LinePath.dots(points) else "",
      plot.isCut && points.ys.exists(y => y < 0 || y > 1)
    )

  /** The values that are there. The line is broken before one that follows a gap. */
  private def pointsOf(plot: Plot, values: Array[Double], connects: Boolean): LinePoints =
    val xs     = new Array[Double](values.length)
    val ys     = new Array[Double](values.length)
    val breaks = new Array[Boolean](values.length)
    var count  = 0
    var isGap  = false
    var index  = 0
    while index < values.length do
      // A row without a place on the x axis is nowhere, and no gap between two others.
      if !plot.places(index).isNaN then
        if values(index).isNaN then isGap = true
        else
          xs(count) = plot.places(index)
          ys(count) = plot.scale.at(values(index))
          breaks(count) = isGap && !connects
          isGap = false
          count += 1
      index += 1
    LinePoints(java.util.Arrays.copyOf(xs, count), java.util.Arrays.copyOf(ys, count), java.util.Arrays.copyOf(breaks, count))

  private def thinned(points: LinePoints, target: Int): LinePoints =
    if points.length <= target then points
    else
      val chosen = Thinning.largestTriangles(points.xs, points.ys, target)
      // A gap is one between the points that are left too.
      val breaks = new Array[Boolean](chosen.length)
      var index  = 1
      while index < chosen.length do
        var between = chosen(index - 1) + 1
        while between <= chosen(index) && !points.breaks(between) do between += 1
        breaks(index) = between <= chosen(index)
        index += 1
      LinePoints(chosen.map(points.xs(_)), chosen.map(points.ys(_)), breaks)

  private[ui] def marks(part: SeriesPart): PartElement[SeriesPart] = new LineMarks(part)

private[ui] object LineSeries:
  /** So many points have a dot each where nobody says otherwise; more would touch. */
  val MaxMarkers = 30
  val MaxPoints  = 1000

/** A line and its dots as the data of two paths; no dots, no second path. */
private[ui] final case class LineShape(line: String, dots: String, isCut: Boolean) extends SeriesShape

/** A space of 1000 by 1000 that is stretched over the drawing, in which a path can have parts of its width and height. */
private[ui] object PathSpace:
  def set(element: Svg): Unit =
    element.setAttribute("viewBox", "0 0 1000 1000")
    element.setAttribute("preserveAspectRatio", "none")
    element.setAttribute("overflow", "visible")
    element.setAttribute("fill", "none")
    element.setAttribute("stroke", "currentColor")

  /** A path whose line is as wide on the screen as `width` says: the attribute is not inherited. */
  def path(parent: Svg, className: String, data: String): Path =
    val path = Runtime.mount(new Path, parent)
    path.addClass(className)
    path.setAttribute("d", data)
    path.setAttribute("vector-effect", "non-scaling-stroke")
    path

private[ui] final class LineMarks(private var shown: SeriesPart) extends Svg, PartElement[SeriesPart]:
  private var line: Path | Null = null
  private var dots: Path | Null = null

  private def shape(part: SeriesPart): LineShape = part.shape.asInstanceOf[LineShape]

  override def compose(): Unit =
    LookWriter.write(this, LineMarks.Classes, shown.look, withOwnClass = true)
    PathSpace.set(this)
    val own  = shape(shown)
    val path = PathSpace.path(this, "ui-chart-line-path", own.line)
    path.setAttribute("stroke-width", "2")
    path.setAttribute("stroke-linejoin", "round")
    path.setAttribute("stroke-linecap", "round")
    line = path
    showDots(own.dots)
    if own.isCut then setAttribute("overflow", "hidden")

  def show(part: SeriesPart): Unit =
    val before = shape(shown)
    val next   = shape(part)
    if part.look != shown.look then LookWriter.write(this, LineMarks.Classes, part.look, withOwnClass = true)
    if next.line != before.line then line.nn.setAttribute("d", next.line)
    if next.dots != before.dots then showDots(next.dots)
    if next.isCut != before.isCut then setAttribute("overflow", if next.isCut then "hidden" else "visible")
    shown = part

  private def showDots(data: String): Unit =
    val current = dots
    if data.isEmpty then
      if current != null then Runtime.unmount(current)
      dots = null
    else if current != null then current.setAttribute("d", data)
    else
      val path = PathSpace.path(this, "ui-chart-line-dots", data)
      path.setAttribute("stroke-width", "7")
      path.setAttribute("stroke-linecap", "round")
      dots = path

private object LineMarks:
  val Classes: List[String] = List("ui-chart-series", "ui-chart-line")
