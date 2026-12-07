package com.anjunar.scalaee.ui.control.carousel

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.carousel.Carousel.Renderer
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.html.ClassDsl.classIf
import com.anjunar.scalaee.ui.dsl.DslLayer

private final class CarouselSlide[T](
    carousel: Carousel[T],
    item: T,
    index: Int,
    count: Int,
    renderer: Renderer[T],
    observeActiveIndex: Boolean
) extends ElementComponent {
  override val tagName: String = "div"

  override def compose(): Unit =
    DslLayer.render(this) {
      addClass("ui-carousel__slide")
      setAttribute("role", "group")
      setAttribute("aria-roledescription", "slide")
      setAttribute("aria-label", s"${index + 1} of $count")
      setAttribute("data-slide-index", index.toString)

      if (observeActiveIndex) {
        val active = carousel.activeIndexProperty.map(_ == index)
        classIf("is-active", active)
        classIf("is-previous", carousel.sidePreviewState(index, -1, count))
        classIf("is-next", carousel.sidePreviewState(index, 1, count))
        classIf("is-previous-2", carousel.sidePreviewState(index, -2, count))
        classIf("is-next-2", carousel.sidePreviewState(index, 2, count))
        classIf("is-previous-3", carousel.sidePreviewState(index, -3, count))
        classIf("is-next-3", carousel.sidePreviewState(index, 3, count))
        own(active.observe { selected =>
          setAttribute("aria-hidden", (!selected).toString)
          if (selected) removeAttribute("inert")
          else setAttribute("inert", "")
        })
      } else {
        addClass("is-active")
        setAttribute("aria-hidden", "false")
      }

      renderer(item, index)(using this)
    }
}

object CarouselSlide {
  def carouselSlide[T](
      carousel: Carousel[T],
      item: T,
      index: Int,
      count: Int,
      renderer: Renderer[T],
      observeActiveIndex: Boolean
  )(
      body: CarouselSlide[?] ?=> Unit = {}
  )(using AbstractComponent): CarouselSlide[T] =
    DslLayer.child(
      new CarouselSlide[T](carousel, item, index, count, renderer, observeActiveIndex)
    ) {
      body
    }
}
