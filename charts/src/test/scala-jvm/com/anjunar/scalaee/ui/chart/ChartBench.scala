package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.data.Extent
import com.anjunar.scalaee.ui.chart.scale.NumberTicks
import com.anjunar.scalaee.ui.chart.shape.{LinePath, LinePoints}

/** B-UI16: the geometry of a line of 1,000 points, from its values to its two paths. `charts/Test/runMain
  * com.anjunar.scalaee.ui.chart.ChartBench`.
  */
object ChartBench {
  def main(args: Array[String]): Unit = {
    val values = Array.tabulate(1000)(i => Math.sin(i / 25.0) * 80 + i % 7)
    def geometry(curve: Curve): Int = {
      val extent     = Extent.of(values).get
      val (scale, _) = NumberTicks.around(extent.min, extent.max, 5)
      val xs         = Array.tabulate(values.length)(i => (i + 0.5) / values.length)
      val points     = LinePoints(xs, values.map(scale.at), new Array(values.length))
      LinePath.line(points, curve).length + LinePath.dots(points).length
    }
    for (curve <- Curve.values) {
      var sink = 0
      for (_ <- 1 to 3000) sink += geometry(curve)
      val times = Array.fill(1000) {
        val start = System.nanoTime()
        sink += geometry(curve)
        (System.nanoTime() - start) / 1e6
      }.sorted
      println(f"B-UI16 $curve%-7s median ${times(500)}%.3f ms, 99th percentile ${times(990)}%.3f ms ($sink)")
    }
  }
}
