package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.HBox.hbox
import com.anjunar.scalaee.ui.html.Image.{alt, image, src}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.DomHostElement
import com.anjunar.scalaee.property.{Subscriptions, Subscription, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.text.TextValue
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.viewport.Viewport
import org.scalajs.dom
import org.scalajs.dom.{CanvasRenderingContext2D, File, FileReader, HTMLCanvasElement, HTMLImageElement, HTMLInputElement, PointerEvent}

import scala.math.{abs, max, min}
import scala.scalajs.js
import scala.util.control.NonFatal

private final class ImageCropperCanvas extends ElementComponent {
  override val tagName: String = "canvas"

  override def compose(): Unit =
    render(this) {
      addClass("canvas")
      setAttribute("width", "1")
      setAttribute("height", "1")
    }

  def element: Option[HTMLCanvasElement] =
    host match {
      case domHost: DomHostElement =>
        domHost.node match {
          case canvas: HTMLCanvasElement => Some(canvas)
          case _                         => None
        }
      case _ => None
    }
}

private object ImageCropperCanvas {
  def canvas()(using AbstractComponent): ImageCropperCanvas =
    DslLayer.child(new ImageCropperCanvas()) {}
}
