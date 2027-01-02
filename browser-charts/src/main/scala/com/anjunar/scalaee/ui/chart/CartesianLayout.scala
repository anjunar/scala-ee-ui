package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.Tracking
import com.anjunar.scalaee.ui.chart.data.Extent
import com.anjunar.scalaee.ui.chart.format.{NumberFormat, Tracks}
import com.anjunar.scalaee.ui.chart.scale.{AxisLine, BandScale, LinearScale, NumberTicks, Ticks}
import com.anjunar.scalaee.ui.chart.shape.LinePath

import scala.collection.mutable

/** The x axis with the selector that gives its values. */
private[ui] final class XValues[T, V](val axis: ChartAxis[V], value: T => V):
  def line: AxisLine | Null         = axis.values.line
  def positionOf(row: T): Double    = axis.values.position(value(row))
  def labelOf(row: T)(using Tracking): String = axis.formatSetting.now(axis.values.label)(value(row))

  def tickLabel(ticks: Ticks)(using Tracking): Double => String =
    val own = axis.formatSetting.now(null)
    if own == null then ticks.label else place => own(axis.values.at(place))

/** From the rows and the settings of a cartesian chart to what it shows. Nothing of it knows how large the chart is: a
  * place is a part of the drawing's width or height.
  */
private[ui] object CartesianLayout:
  /** More bars than this, or more bands, nobody tells apart, and a page is held with an element for each. */
  val MaxBars  = 500
  val MaxSlots = 100

  /** More texts than this along an axis no screen has room for. */
  private val MaxLabels = 60
  private val MaxTicks  = 60

  /** Nearer than this to an end of the axis a text begins or ends there. */
  private val Edge = 0.03

  def scene[T](chart: CartesianChart[T], x: XValues[T, ?], rows: IndexedSeq[T])(using Tracking): CartesianScene[T] =
    val visible  = chart.series.filter(_.visibleSetting.now(true))
    val isBanded = chart.hasBands
    val sides    = visible.count(_.needsBands)
    val count    = if isBanded then Math.min(rows.length, MaxBars / Math.max(1, sides)) else rows.length

    val line   = if isBanded then null else new XLine(x, x.line.nn, rows)
    val places = if line == null then Array.tabulate(count)(BandScale(count).center) else line.places
    val values = visible.map { series =>
      Array.tabulate(count)(index => if places(index).isNaN then Double.NaN else series.valueOf(rows(index)))
    }
    val y       = yScale(chart.y, values, visible.exists(_.startsAtZero))
    val isEmpty = places.forall(_.isNaN) || visible.nonEmpty && y.ticks == null

    // The places that have a tooltip: every band, and on a line as many as a pointer can hit.
    val chosen = if line == null then Array.range(0, count) else line.chosen(Math.max(1, chart.slotsSetting.now(MaxSlots)))
    val labels = chosen.map(index => x.labelOf(rows(index)))
    val keys   = unique(labels)
    val texts  = visible.map(_.formatSetting.now(y.text))
    val names  = visible.map(_.nameSetting.now(""))
    val gap    = chart.say(ChartTexts.missing)

    def valuesAt(index: Int): Vector[ChartSlotValue] =
      Vector.tabulate(visible.length) { of =>
        val value = values(of)(index)
        if value.isNaN then ChartSlotValue(names(of), None, gap) else ChartSlotValue(names(of), Some(value), texts(of)(value))
      }

    val slots = Vector.tabulate(chosen.length) { at =>
      val index = chosen(at)
      val said  = valuesAt(index).map(value => if value.series.isEmpty then value.text else s"${value.series} ${value.text}")
      SlotPart(
        keys(at),
        index,
        rows(index),
        labels(at),
        (labels(at) +: said).mkString("\n"),
        if said.isEmpty then labels(at) else s"${labels(at)}: ${said.mkString(", ")}",
        if places(index) < 0.25 then Side.Start else if places(index) > 0.75 then Side.End else Side.Middle,
        at == 0
      )
    }

    val plot = Plot(
      keys,
      places,
      if line == null then BandScale(count) else null,
      Math.max(0, Math.min(0.9, x.axis.paddingSetting.now(ChartAxis.BandPadding))),
      y.scale,
      y.isFixed,
      sides
    )
    val every = (count - 1) / MaxLabels + 1
    val xAxis =
      if isEmpty || !x.axis.labelsSetting.now(true) then AxisScene.none
      else if line == null then bandLabels(labels, keys, every)
      else line.labels
    val down =
      if isEmpty || !x.axis.gridSetting.now(false) then Vector.empty
      else if line == null then Vector.tabulate((count - 1) / every)(index => (index + 1).toDouble * every / count)
      else line.tickPlaces
    val across = if y.ticks == null || !chart.y.gridSetting.now(true) then Vector.empty else y.ticks.values.map(y.scale.at)

    val looks   = this.looks(chart.series)
    val parts   = visible.indices.toVector.map(of => looks(visible(of)))
    val legend  = chart.positionSetting.now(LegendPosition.Bottom)
    val caption = chart.captionSetting.now("")
    CartesianScene(
      FrameScene(
        caption,
        if isEmpty || visible.isEmpty then ""
        else
          val series = names.filter(_.nonEmpty)
          chart.say(
            ChartTexts.summary(
              if series.isEmpty then caption else series.mkString(", "),
              labels.head,
              labels.last,
              y.text(y.scale.min),
              y.text(y.scale.max)
            )
          )
        ,
        if count < rows.length then chart.say(ChartTexts.shortened(count, rows.length)) else "",
        if isEmpty then chart.emptySetting.now(chart.say(ChartTexts.empty)) else "",
        legend,
        if legend == LegendPosition.Hidden then Vector.empty
        else visible.indices.toVector.map(of => LegendPart(parts(of).key, names(of), parts(of).look, visible(of).symbol))
      ),
      chart.y.titleSetting.now(""),
      x.axis.titleSetting.now(""),
      if y.ticks == null || !chart.y.labelsSetting.now(true) then AxisScene.none else y.labels,
      xAxis,
      LinePath.grid(across, down),
      shapes(visible, values, plot, parts),
      if line == null then Tracks.bands(count) else line.slotTracks(chosen),
      slots,
      part => valuesAt(part.index)
    )

  private final case class Look(key: String, look: SeriesLook)

  /** The colour of a series is that of its place among all of them: one that is hidden keeps it, and so do the others. */
  private def looks(series: Vector[ChartSeries[?]])(using Tracking): Map[ChartSeries[?], Look] =
    series.zipWithIndex.map { (one, index) =>
      val ofKind = series.take(index).count(_.getClass == one.getClass)
      one -> Look(
        index.toString,
        SeriesLook(
          s"ui-chart-s${ChartPalette.slot(index) + 1}" :: one.kindClasses(ofKind),
          ChartPalette.color(index),
          one.colorSetting.now(""),
          one.classSetting.now("")
        )
      )
    }.toMap

  private def shapes(series: Vector[ChartSeries[?]], values: Vector[Array[Double]], plot: Plot, looks: Vector[Look])(using
      Tracking
  ): Vector[SeriesPart] =
    var place = 0
    val parts = Array.tabulate(series.length) { of =>
      val one  = series(of)
      val part = SeriesPart(looks(of).key, one, looks(of).look, one.shape(plot, values(of), place))
      if one.needsBands then place += 1
      part
    }
    inOrder(Array.range(0, parts.length), parts(_).series.layer).iterator.map(parts(_)).toVector

  private final class YScale(
      val scale: LinearScale,
      val ticks: Ticks | Null,
      val isFixed: Boolean,
      /** A value in a tooltip: as the axis says it, if the application formats that, or more exactly. */
      val text: Double => String,
      tickText: Double => String
  ):
    def labels: AxisScene =
      val down  = ticks.nn.values.reverse
      val texts = down.map(tickText)
      val keys  = unique(texts.toArray)
      AxisScene(Tracks.to(down.map(value => 1 - scale.at(value))), texts.indices.toVector.map(at => TickPart(keys(at), texts(at))), 0)

  private def yScale(axis: ChartAxis[Double], values: Vector[Array[Double]], startsAtZero: Boolean)(using Tracking): YScale =
    def end(setting: Setting[Double]): Double =
      val value = setting.now(Double.NaN)
      if value.isInfinite then Double.NaN else value
    val from   = end(axis.minSetting)
    val to     = end(axis.maxSetting)
    val own    = axis.formatSetting.now(null)
    val isZero = axis.zeroSetting.now(startsAtZero)
    val count  = Math.max(1, Math.min(MaxTicks, axis.countSetting.now(ChartAxis.TickCount)))
    val extent = values.flatMap(Extent.of).reduceOption(_.and(_)) match
      case None if from.isNaN || to.isNaN => None
      case None                           => Some(Extent(from, to))
      case Some(found)                    => Some(if isZero then found.and(0) else found)
    extent match
      case None         => new YScale(LinearScale(0, 1), null, false, NumberFormat.plain(_), NumberFormat.plain(_))
      case Some(extent) =>
        val isWhole = values.forall(_.forall(value => value.isNaN || value == Math.floor(value)))
        val (scale, ticks) = NumberTicks.around(
          if from.isNaN then extent.min else from,
          if to.isNaN then extent.max else to,
          count,
          !from.isNaN,
          !to.isNaN,
          isWhole
        )
        new YScale(
          scale,
          ticks,
          !from.isNaN || !to.isNaN,
          if own == null then NumberFormat.plain(_, ticks.decimals + 2) else own,
          if own == null then ticks.label else own
        )

  /** The x axis as a line of numbers or of time, from the first value to the last. */
  private final class XLine[T, V](x: XValues[T, V], line: AxisLine, rows: IndexedSeq[T])(using Tracking):
    private val positions = Array.tabulate(rows.length)(index => x.positionOf(rows(index)))
    private val scale     = Extent.of(positions.map(value => if value.isInfinite then Double.NaN else value)).map { extent =>
      line.scale(extent.min, extent.max)
    }

    val places: Array[Double] =
      positions.map(value => if scale.isEmpty || value.isInfinite then Double.NaN else scale.get.at(value))

    private lazy val ticks: Ticks =
      line.ticks(scale.get, Math.max(1, Math.min(MaxTicks, x.axis.countSetting.now(ChartAxis.TickCount))))

    def tickPlaces: Vector[Double] = ticks.values.map(scale.get.within)

    def labels: AxisScene =
      val at    = tickPlaces
      val texts = ticks.values.map(x.tickLabel(ticks))
      val keys  = unique(texts.toArray)
      val sides = at.map(place => if place < Edge then Side.Start else if place > 1 - Edge then Side.End else Side.Middle)
      // Of two neighbours the one at an end takes its whole width between them, and not half of it.
      val distances = at.indices.drop(1).map { index =>
        (at(index) - at(index - 1)) / (if sides(index - 1) == Side.Start || sides(index) == Side.End then 1.5 else 1)
      }
      AxisScene(
        Tracks.to(at),
        at.indices.toVector.map(index => TickPart(keys(index), texts(index), sides(index))),
        room(texts, distances.minOption.getOrElse(1))
      )

    /** The rows that have a place, from left to right; of too many some at the same distance, the first and the last with
      * them.
      */
    def chosen(most: Int): Array[Int] =
      val found = Array.range(0, places.length).filter(index => !places(index).isNaN)
      var index = 1
      while index < found.length && places(found(index)) >= places(found(index - 1)) do index += 1
      val sorted = if index >= found.length then found else inOrder(found, places(_))
      if sorted.length <= most then sorted
      else if most == 1 then sorted.take(1)
      else Array.tabulate(most)(at => sorted((at.toLong * (sorted.length - 1) / (most - 1)).toInt))

    /** Each has what is nearer to it than to its neighbours. */
    def slotTracks(chosen: Array[Int]): String =
      if chosen.isEmpty then ""
      else
        val edges = new Array[Double](chosen.length + 1)
        edges(chosen.length) = 1
        var index = 1
        while index < chosen.length do
          edges(index) = (places(chosen(index - 1)) + places(chosen(index))) / 2
          index += 1
        Tracks.between(edges)

  private def bandLabels(labels: Array[String], keys: Array[String], every: Int): AxisScene =
    val shown = Vector.tabulate((labels.length + every - 1) / every)(_ * every)
    AxisScene(
      Tracks.toBands(labels.length, every),
      shown.map(index => TickPart(keys(index), labels(index))),
      room(shown.map(labels(_)), every.toDouble / labels.length)
    )

  /** How wide an axis has to be for these texts, at a distance that is a part of it: in tenths of it and `em`. A
    * character is taken for 0.6em wide, and there is the room of one and a half between two texts.
    */
  private def room(texts: Vector[String], distance: Double): Double =
    val longest = texts.iterator.map(widthOf).maxOption.getOrElse(0)
    (longest + 1.5) * 0.6 / 10 / Math.max(distance, 1e-3)

  /** `of` by what `key` says, and those with the same one as they were. `sortBy` does it too, and links Scala's sorting with
    * the views of all its collections into the page's program.
    */
  private def inOrder(of: Array[Int], key: Int => Double): Array[Int] =
    val sorted = of.map(Integer.valueOf(_))
    java.util.Arrays.sort(sorted, (one: Integer, other: Integer) => java.lang.Double.compare(key(one), key(other)))
    sorted.map(_.intValue)

  /** In characters of a Latin text; those of East Asian scripts are twice as wide. */
  private def widthOf(text: String): Int =
    var width = 0
    var index = 0
    while index < text.length do
      width += (if text.charAt(index) >= 0x2e80 then 2 else 1)
      index += 1
    width

  /** A key for each of these texts: the text, and for the same one again how often it was there before. */
  private def unique(texts: Array[String]): Array[String] =
    val seen = mutable.HashMap.empty[String, Int]
    texts.map { text =>
      val before = seen.getOrElse(text, 0)
      seen(text) = before + 1
      if before == 0 then text else s"$text\u0000$before"
    }
