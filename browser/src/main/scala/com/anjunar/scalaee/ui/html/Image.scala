package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.text.TextValue

final class Image extends ElementComponent {
  val tagName = "img"

  def src: String =
    attribute("src").getOrElse("")

  def src_=(value: String): Unit =
    setSource(value)

  def src_=(value: ReadOnlyProperty[String]): Unit =
    bindStringAttribute("src", value)

  def alt: String =
    attribute("alt").getOrElse("")

  def alt_=[T](value: T)(using textValue: TextValue[T]): Unit =
    TextValue.applyTo(value)(setStringAttribute("alt", _, removeWhenEmpty = false))(using textValue, this)

  def loading: String =
    attribute("loading").getOrElse("")

  def loading_=(value: String): Unit =
    setStringAttribute("loading", value)

  def loading_=(value: ReadOnlyProperty[String]): Unit =
    bindStringAttribute("loading", value)

  def decoding_=(value: String): Unit =
    setStringAttribute("decoding", value)

  def decoding: String =
    attribute("decoding").getOrElse("")

  def fetchPriority_=(value: String): Unit =
    setStringAttribute("fetchpriority", value)

  def fetchPriority: String =
    attribute("fetchpriority").getOrElse("")

  def srcset: String =
    attribute("srcset").getOrElse("")

  def srcset_=(value: String): Unit =
    setStringAttribute("srcset", value)

  def srcset_=(value: ReadOnlyProperty[String]): Unit =
    bindStringAttribute("srcset", value)

  def width: Int =
    attribute("width").flatMap(_.toIntOption).getOrElse(0)

  def width_=(value: Int): Unit =
    setDimension("width", value)

  def width_=(value: ReadOnlyProperty[Int]): Unit =
    own(value.observe(setDimension("width", _)))

  def height: Int =
    attribute("height").flatMap(_.toIntOption).getOrElse(0)

  def height_=(value: Int): Unit =
    setDimension("height", value)

  def height_=(value: ReadOnlyProperty[Int]): Unit =
    own(value.observe(setDimension("height", _)))

  private def setSource(value: String): Unit =
    setStringAttribute("src", value)

  private def bindStringAttribute(
      name: String,
      value: ReadOnlyProperty[String],
      removeWhenEmpty: Boolean = true
  ): Unit =
    own(value.observe(setStringAttribute(name, _, removeWhenEmpty)))

  private def setStringAttribute(
      name: String,
      value: String,
      removeWhenEmpty: Boolean = true
  ): Unit =
    if (!removeWhenEmpty) {
      setAttribute(name, Option(value).getOrElse(""))
    } else {
      Option(value).filter(_.trim.nonEmpty) match {
        case Some(next) => setAttribute(name, next)
        case None       => removeAttribute(name)
      }
    }

  private def setDimension(name: String, value: Int): Unit =
    if (value > 0) setAttribute(name, value.toString)
    else removeAttribute(name)
}

object Image {
  def image(
      body: Image ?=> Unit = {}
  )(using AbstractComponent): Image =
    DslLayer.child(new Image()) {
      body
    }

  def src_=(value: String)(using image: Image): Unit =
    image.src_=(value)

  def src_=(value: ReadOnlyProperty[String])(using image: Image): Unit =
    image.src_=(value)

  def src(using image: Image): String =
    image.src

  def alt_=[T](value: T)(using image: Image, textValue: TextValue[T]): Unit =
    image.alt_=(value)

  def alt(using image: Image): String =
    image.alt

  def loading_=(value: String)(using image: Image): Unit =
    image.loading_=(value)

  def loading_=(value: ReadOnlyProperty[String])(using image: Image): Unit =
    image.loading_=(value)

  def loading(using image: Image): String =
    image.loading

  def decoding_=(value: String)(using image: Image): Unit =
    image.decoding_=(value)

  def decoding(using image: Image): String =
    image.decoding

  def fetchPriority_=(value: String)(using image: Image): Unit =
    image.fetchPriority_=(value)

  def fetchPriority(using image: Image): String =
    image.fetchPriority

  def srcset_=(value: String)(using image: Image): Unit =
    image.srcset_=(value)

  def srcset_=(value: ReadOnlyProperty[String])(using image: Image): Unit =
    image.srcset_=(value)

  def srcset(using image: Image): String =
    image.srcset

  def intrinsicWidth_=(value: Int)(using image: Image): Unit =
    image.width_=(value)

  def intrinsicWidth_=(value: ReadOnlyProperty[Int])(using image: Image): Unit =
    image.width_=(value)

  def intrinsicWidth(using image: Image): Int =
    image.width

  def intrinsicHeight_=(value: Int)(using image: Image): Unit =
    image.height_=(value)

  def intrinsicHeight_=(value: ReadOnlyProperty[Int])(using image: Image): Unit =
    image.height_=(value)

  def intrinsicHeight(using image: Image): Int =
    image.height
}
