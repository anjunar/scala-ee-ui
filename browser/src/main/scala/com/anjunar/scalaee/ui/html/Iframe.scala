package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Iframe extends ElementComponent {
  val tagName = "iframe"

  def src: String                = attribute("src").getOrElse("")
  def src_=(value: String): Unit = setAttribute("src", value)

  def allowFullscreen: Boolean = attribute("allowfullscreen").isDefined

  def allowFullscreen_=(value: Boolean): Unit =
    if (value) setAttribute("allowfullscreen", "true")
    else removeAttribute("allowfullscreen")
}

object Iframe {
  def iframe(body: Iframe ?=> Unit = {})(using AbstractComponent): Iframe =
    DslLayer.child(new Iframe()) {
      body
    }

  def src(using iframe: Iframe): String                = iframe.src
  def src_=(value: String)(using iframe: Iframe): Unit = iframe.src_=(value)

  def allowFullscreen(using iframe: Iframe): Boolean                = iframe.allowFullscreen
  def allowFullscreen_=(value: Boolean)(using iframe: Iframe): Unit =
    iframe.allowFullscreen_=(value)
}
