package com.anjunar.scalaee.ui.chart.format

/** The tracks of a CSS grid: what puts a text or a field beside its place in a drawing whose size only the browser knows.
  * A grid's `fr` are parts of it, as the numbers of a chart's geometry are.
  */
private[ui] object Tracks:

  /** One between each two neighbours of `edges`, which go from 0 to 1 and never back: `0fr repeat(4,250fr) 0fr`. */
  def between(edges: Array[Double]): String =
    val out = new java.lang.StringBuilder(edges.length * 8)
    // The distances of the rounded edges, not the rounded distances, whose errors would add up.
    val places = edges.map(Fraction.tenths)
    var index  = 1
    while index < places.length do
      val size = places(index) - places(index - 1)
      var next = index + 1
      while next < places.length && places(next) - places(next - 1) == size do next += 1
      val count = next - index
      if out.length > 0 then out.append(' ')
      if count > 2 then out.append("repeat(").append(count).append(',')
      var written = 0
      while written < (if count > 2 then 1 else count) do
        if written > 0 then out.append(' ')
        Fraction.write(out, size)
        out.append("fr")
        written += 1
      if count > 2 then out.append(')')
      index = next
    out.toString

  /** Tracks that end at each of `places`, and one for the rest. What is at a track's end is at its place. */
  def to(places: Vector[Double]): String = between((0.0 +: places :+ 1.0).toArray)

  /** The same for the middle of every `every`th of `count` bands, from the first on; exact, whatever `count` is. */
  def toBands(count: Int, every: Int): String =
    val shown = (count - 1) / every + 1
    val rest  = 2 * (count - 1 - (shown - 1) * every) + 1
    val steps = if shown == 1 then "" else if shown == 2 then s" ${2 * every}fr" else s" repeat(${shown - 1},${2 * every}fr)"
    s"1fr$steps ${rest}fr"

  /** One for each of `count` bands. */
  def bands(count: Int): String = s"repeat($count,1fr)"
