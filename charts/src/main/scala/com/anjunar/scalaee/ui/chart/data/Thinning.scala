package com.anjunar.scalaee.ui.chart.data

/** Fewer points for the same picture. */
private[ui] object Thinning:

  /** The places of `target` points that show what all of them show: the first and the last, and of each of the equal parts
    * between them the one that makes the largest triangle with the one chosen before and the middle of the next part. A
    * peak is kept, where every nth point would miss it. S. Steinarsson, "Downsampling Time Series for Visual
    * Representation", University of Iceland, 2013 ("Largest Triangle Three Buckets").
    */
  def largestTriangles(xs: Array[Double], ys: Array[Double], target: Int): Array[Int] =
    val count = xs.length
    if target >= count then Array.range(0, count)
    else if target < 3 then Array(0, count - 1).take(Math.max(1, target))
    else
      val chosen = new Array[Int](target)
      val size   = (count - 2).toDouble / (target - 2)
      def from(part: Int): Int = Math.floor(part * size).toInt + 1
      chosen(target - 1) = count - 1
      var last = 0
      var part = 0
      while part < target - 2 do
        val start = from(part)
        val end   = from(part + 1)
        // The middle of the next part; the last one is the last point alone.
        val until = if part + 2 <= target - 2 then from(part + 2) else count
        var middleX = 0.0
        var middleY = 0.0
        var index   = end
        while index < until do
          middleX += xs(index)
          middleY += ys(index)
          index += 1
        middleX /= until - end
        middleY /= until - end
        var best     = start
        var bestArea = -1.0
        index = start
        while index < end do
          val area = Math.abs(
            (xs(last) - middleX) * (ys(index) - ys(last)) - (xs(last) - xs(index)) * (middleY - ys(last))
          )
          if area > bestArea then
            bestArea = area
            best = index
          index += 1
        chosen(part + 1) = best
        last = best
        part += 1
      chosen
