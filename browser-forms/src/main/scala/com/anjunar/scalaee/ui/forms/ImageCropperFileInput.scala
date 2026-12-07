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

private final class ImageCropperFileInput extends ElementComponent {
  override val tagName: String = "input"

  override def compose(): Unit =
    render(this) {
      setAttribute("type", "file")
      setAttribute("accept", "image/*")
      setAttribute("aria-hidden", "true")
      setAttribute("tabindex", "-1")
      style {
        display = "none"
      }
    }

  def click(): Unit                     = element.foreach(_.click())
  def files: Option[dom.FileList]       = element.flatMap(input => Option(input.files))
  def value_=(next: String): Unit       = element.foreach(_.value = next)
  def setDisabled(value: Boolean): Unit = setProperty("disabled", value)

  private def element: Option[HTMLInputElement] =
    if (!isBound) None
    else
      host match {
        case domHost: DomHostElement =>
          domHost.node match {
            case input: HTMLInputElement => Some(input)
            case _                       => None
          }
        case _ => None
      }
}

private object ImageCropperFileInput {
  def fileInput(body: ImageCropperFileInput ?=> Unit = {})(using AbstractComponent): ImageCropperFileInput =
    DslLayer.child(new ImageCropperFileInput()) {
      body
    }
}
