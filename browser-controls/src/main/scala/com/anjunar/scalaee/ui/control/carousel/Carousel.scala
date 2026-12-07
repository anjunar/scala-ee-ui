package com.anjunar.scalaee.ui.control.carousel

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.KeyboardEvents
import com.anjunar.scalaee.ui.control.carousel.Carousel.Renderer
import com.anjunar.scalaee.ui.control.carousel.CarouselSlide.carouselSlide
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.component.AbstractComponent.{own as addDslDisposable}
import com.anjunar.scalaee.ui.html.AttributeDsl.{removeAttribute as removeDslAttribute, setAttribute as setDslAttribute}
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.Button.*
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.UiEvent
import com.anjunar.scalaee.property.{Subscription, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.statement.dynamic

final class Carousel[T] private[carousel] (
    configure: Carousel[T] ?=> Unit,
    intervalScheduler: IntervalScheduler = IntervalScheduler.browser
) extends ElementComponent {

  override val tagName: String = "section"

  private val itemsRefProperty: Property[ListProperty[T]] = Property(ListProperty[T]())

  val activeIndexProperty: Property[Int]              = Property(0)
  val autoAdvanceMsProperty: Property[Int]            = Property(0)
  val wrapAroundProperty: Property[Boolean]           = Property(true)
  val ssrShowAllStatesProperty: Property[Boolean]     = Property(true)
  private val sidePreviewCountState: Property[Int]    = Property(1)
  val sidePreviewCountProperty: ReadOnlyProperty[Int] = sidePreviewCountState

  private val itemStateRevisionProperty                        = Property(0)
  private val contentRevisionProperty                          = Property(0)
  private val navigationRevisionProperty                       = Property(0)
  private val activeSlideProperty: Property[AbstractComponent] =
    Property(new EmptyCarouselContent)

  private var slideRenderer: Renderer[T] = Carousel.emptyRenderer[T]
  private var itemsObserver: Subscription  = Subscription.empty
  private var autoAdvance: Subscription    = Subscription.empty
  private var browserRendering           = false
  private var compositionReady           = false

  def itemsProperty: Property[ListProperty[T]] = itemsRefProperty
  def getItems: ListProperty[T]                = itemsRefProperty.get
  def items: ListProperty[T]                   = getItems
  def items_=(value: ListProperty[T]): Unit    = setItems(value)

  def setItems(value: ListProperty[T] | Null): Unit = {
    val normalized = Option(value).getOrElse(ListProperty[T]())
    if (!itemsRefProperty.get.eq(normalized)) itemsRefProperty.set(normalized)
  }

  def setRenderer(renderer: Renderer[T] | Null): Unit = {
    slideRenderer = Option(renderer).getOrElse(Carousel.emptyRenderer[T])
    if (compositionReady) {
      bumpContentRevision()
      rebuildActiveSlide()
    }
  }

  def getRenderer: Renderer[T] = slideRenderer

  def setSidePreviewCount(value: Int): Unit =
    sidePreviewCountState.set(clampSidePreviewCount(value))

  def currentItem: Option[T] =
    if (slideCount == 0) None else Some(getItems(normalizedActiveIndex))

  def goTo(index: Int): Unit =
    activeIndexProperty.set(normalizeIndex(index))

  def next(): Unit =
    if (slideCount > 1) goTo(normalizedActiveIndex + 1)

  def previous(): Unit =
    if (slideCount > 1) goTo(normalizedActiveIndex - 1)

  override def compose(): Unit = {
    browserRendering = Rendering.isBrowser(using this)

    // Items, renderer and initial state are structural configuration and must
    // be known before the dynamic ranges claim SSR or hydration nodes.
    configure(using this)
    activeIndexProperty.set(normalizedActiveIndex)
    rewireItemsObserver()
    rebuildActiveSlide()

    val multipleItemsProperty =
      itemStateRevisionProperty.map(_ => slideCount > 1)
    val statusTextProperty = navigationRevisionProperty.map(_ => statusText)
    DslLayer.render(this) {
      addClass("ui-carousel")
      classIf(
        "ui-carousel--stage",
        ssrShowAllStatesProperty.map(showAll => browserRendering && showAll)
      )
      classIf(
        "ui-carousel--ssr-all-states",
        ssrShowAllStatesProperty.map(showAll => !browserRendering && showAll)
      )
      classIf("ui-carousel--empty", itemStateRevisionProperty.map(_ => slideCount == 0))
      classIf("ui-carousel--single", itemStateRevisionProperty.map(_ => slideCount <= 1))
      classIf(
        "ui-carousel--side-previews-2",
        navigationRevisionProperty.map(_ => effectiveSidePreviewCount >= 2)
      )
      classIf(
        "ui-carousel--side-previews-3",
        navigationRevisionProperty.map(_ => effectiveSidePreviewCount >= 3)
      )
      setAttribute("role", "region")
      setAttribute("aria-roledescription", "carousel")
      setAttribute("tabindex", "0")
      on("keydown")(handleKeyDown)

      div {
        classes = Seq("ui-carousel__viewport")

        div {
          classes = Seq("ui-carousel__track")

          when(ssrShowAllStatesProperty) {
            // 1.x rebuilt every slide when the revision moved (its unkeyed foreach over a sequence, F29).
            dynamic(contentRevisionProperty) { _ =>
              val items = getItems.snapshot
              items.indices.foreach { index =>
                carouselSlide(
                  this,
                  items(index),
                  index,
                  items.size,
                  slideRenderer,
                  observeActiveIndex = true
                ) {}
              }
            }
          }

          when(ssrShowAllStatesProperty.map(!_)) {
            dynamic(activeSlideProperty)
          }
        }

        when(multipleItemsProperty) {
          button("Previous") {
            classes = Seq("ui-carousel__nav", "ui-carousel__nav--previous")
            buttonType("button")
            setDslAttribute("aria-label", "Previous slide")
            disabled = atStartProperty
            onClick(_ => previous())
          }

          button("Next") {
            classes = Seq("ui-carousel__nav", "ui-carousel__nav--next")
            buttonType("button")
            setDslAttribute("aria-label", "Next slide")
            disabled = atEndProperty
            onClick(_ => next())
          }
        }
      }

      when(multipleItemsProperty) {
        div {
          classes = Seq("ui-carousel__controls")

          div {
            classes = Seq("ui-carousel__status")
            setAttribute("aria-live", "polite")
            text(statusTextProperty) {}
          }

          div {
            classes = Seq("ui-carousel__indicators")
            setAttribute("aria-label", "Choose slide")

            dynamic(itemStateRevisionProperty) { _ =>
              getItems.snapshot.indices.foreach { index =>
                val active = activeIndexProperty.map(_ == index)

                button((index + 1).toString) {
                  classes = Seq("ui-carousel__indicator")
                  classIf("is-active", active)
                  buttonType("button")
                  setDslAttribute("aria-label", s"Go to slide ${index + 1}")
                  addDslDisposable(active.observe { selected =>
                    if (selected) setDslAttribute("aria-current", "true")
                    else removeDslAttribute("aria-current")
                  })
                  onClick(_ => goTo(index))
                }
              }
            }
          }
        }
      }
    }

    installObservers()
    compositionReady = true
  }

  override def afterCompose(): Unit =
    restartAutoAdvance()

  private def installObservers(): Unit = {
    own(itemsRefProperty.onChange { (_, _) =>
      rewireItemsObserver()
      handleItemsChanged()
    })
    own(activeIndexProperty.onChange((_, value) => handleActiveIndexChanged(value)))
    own(autoAdvanceMsProperty.onChange((_, _) => restartAutoAdvance()))
    own(sidePreviewCountProperty.onChange((_, _) => bumpNavigationRevision()))
    own(wrapAroundProperty.onChange { (_, _) =>
      normalizeActiveIndex()
      bumpNavigationRevision()
      restartAutoAdvance()
    })
    own(Subscription.onClose {
      itemsObserver.close()
      autoAdvance.close()
    })
  }

  private def rewireItemsObserver(): Unit = {
    itemsObserver.close()
    itemsObserver = getItems.onChange(_ => handleItemsChanged())
  }

  private def handleItemsChanged(): Unit = {
    // Active listeners still belong to the currently mounted slides and
    // controls here. Normalize them before a following revision can unmount
    // those components during the same synchronous notification chain.
    normalizeActiveIndex()
    bumpItemStateRevision()
    bumpContentRevision()
    rebuildActiveSlide()
    bumpNavigationRevision()
    restartAutoAdvance()
  }

  private def handleActiveIndexChanged(index: Int): Unit = {
    val normalized = normalizeIndex(index)
    if (index == normalized) {
      rebuildActiveSlide()
      bumpNavigationRevision()
    } else activeIndexProperty.set(normalized)
  }

  private def normalizeActiveIndex(): Unit = {
    val current    = activeIndexProperty.get
    val normalized = normalizeIndex(current)
    if (current != normalized) activeIndexProperty.set(normalized)
  }

  private def rebuildActiveSlide(): Unit =
    activeSlideProperty.set(
      currentItem match {
        case Some(item) =>
          new CarouselSlide(
            this,
            item,
            normalizedActiveIndex,
            slideCount,
            slideRenderer,
            observeActiveIndex = false
          )
        case None => new EmptyCarouselContent
      }
    )

  private def restartAutoAdvance(): Unit = {
    autoAdvance.close()
    autoAdvance = Subscription.empty

    val intervalMs = math.max(0, autoAdvanceMsProperty.get)
    if (browserRendering && compositionReady && slideCount > 1 && intervalMs > 0) {
      autoAdvance = intervalScheduler.schedule(intervalMs)(() => next())
    }
  }

  private def atStartProperty: ReadOnlyProperty[Boolean] =
    navigationRevisionProperty.map(_ => !wrapAroundProperty.get && normalizedActiveIndex == 0)

  private def atEndProperty: ReadOnlyProperty[Boolean] =
    navigationRevisionProperty.map(_ =>
      !wrapAroundProperty.get && normalizedActiveIndex >= slideCount - 1
    )

  private def normalizeIndex(index: Int): Int =
    if (slideCount <= 0) 0
    else if (wrapAroundProperty.get) math.floorMod(index, slideCount)
    else math.max(0, math.min(slideCount - 1, index))

  private def normalizedActiveIndex: Int = normalizeIndex(activeIndexProperty.get)
  private[carousel] def slideCount: Int  = getItems.size

  private def clampSidePreviewCount(count: Int): Int = math.max(1, math.min(3, count))

  private def effectiveSidePreviewCount: Int =
    if (slideCount <= 1) 0
    else if (wrapAroundProperty.get && slideCount > 2)
      math.min(sidePreviewCountProperty.get, (slideCount - 1) / 2)
    else math.min(sidePreviewCountProperty.get, slideCount - 1)

  private[carousel] def sidePreviewState(
      index: Int,
      offset: Int,
      count: Int
  ): ReadOnlyProperty[Boolean] =
    navigationRevisionProperty.map { _ =>
      val distance = math.abs(offset)
      if (distance == 0 || distance > effectiveSidePreviewCount) false
      else {
        val candidate = normalizedActiveIndex + offset
        val target    =
          if (wrapAroundProperty.get && count > 2) math.floorMod(candidate, count)
          else candidate
        target == index
      }
    }

  private def statusText: String =
    if (slideCount <= 0) "0 / 0"
    else s"${normalizedActiveIndex + 1} / $slideCount"

  private def bumpItemStateRevision(): Unit =
    itemStateRevisionProperty.set(itemStateRevisionProperty.get + 1)

  private def bumpContentRevision(): Unit =
    contentRevisionProperty.set(contentRevisionProperty.get + 1)

  private def bumpNavigationRevision(): Unit =
    navigationRevisionProperty.set(navigationRevisionProperty.get + 1)

  /** The section is the focus target, but slide content bubbles to it as well: a text field or an
    * ARIA widget inside a slide keeps its own arrow and Home/End keys.
    */
  private def handleKeyDown(event: UiEvent): Unit =
    if (KeyboardEvents.isPlain(event) && KeyboardEvents.targetAcceptsNavigation(event))
      KeyboardEvents.key(event).foreach {
        case "ArrowRight" =>
          event.preventDefault()
          next()
        case "ArrowLeft" =>
          event.preventDefault()
          previous()
        case "Home" =>
          event.preventDefault()
          goTo(0)
        case "End" =>
          event.preventDefault()
          goTo(slideCount - 1)
        case _ => ()
      }
}

object Carousel {
  type Renderer[T] = (T, Int) => AbstractComponent ?=> Unit

  private def emptyRenderer[T]: Renderer[T] =
    (_: T, _: Int) => (_: AbstractComponent) ?=> ()

  def carousel[T](
      body: Carousel[T] ?=> Unit
  )(using AbstractComponent): Carousel[T] =
    DslLayer.child(new Carousel[T](body)) {}

  def items[T](using carousel: Carousel[T]): ListProperty[T] = carousel.getItems

  def items_=[T](value: ListProperty[T])(using carousel: Carousel[T]): Unit =
    carousel.setItems(value)

  // 1.x's list was a collection and could arrive here; Property's list takes the other overload.
  def items_=[T](value: IterableOnce[T])(using carousel: Carousel[T]): Unit =
    carousel.getItems.setAll(value)

  def activeIndex(using carousel: Carousel[?]): Int = carousel.activeIndexProperty.get

  def activeIndexProperty(using carousel: Carousel[?]): Property[Int] =
    carousel.activeIndexProperty

  def activeIndex_=(value: Int)(using carousel: Carousel[?]): Unit = carousel.goTo(value)

  def activeIndex_=(value: ReadOnlyProperty[Int])(using carousel: Carousel[?]): Unit =
    carousel.own(value.observe(carousel.goTo))

  def autoAdvanceMs(using carousel: Carousel[?]): Int = carousel.autoAdvanceMsProperty.get

  def autoAdvanceMs_=(value: Int)(using carousel: Carousel[?]): Unit =
    carousel.autoAdvanceMsProperty.set(math.max(0, value))

  def autoAdvanceMs_=(value: ReadOnlyProperty[Int])(using carousel: Carousel[?]): Unit =
    carousel.own(
      value.observe(next => carousel.autoAdvanceMsProperty.set(math.max(0, next)))
    )

  def sidePreviewCount(using carousel: Carousel[?]): Int = carousel.sidePreviewCountProperty.get

  def sidePreviewCount_=(value: Int)(using carousel: Carousel[?]): Unit =
    carousel.setSidePreviewCount(value)

  def sidePreviewCount_=(value: ReadOnlyProperty[Int])(using carousel: Carousel[?]): Unit =
    carousel.own(
      value.observe(carousel.setSidePreviewCount)
    )

  def wrapAround(using carousel: Carousel[?]): Boolean = carousel.wrapAroundProperty.get

  def wrapAround_=(value: Boolean)(using carousel: Carousel[?]): Unit =
    carousel.wrapAroundProperty.set(value)

  def wrapAround_=(value: ReadOnlyProperty[Boolean])(using carousel: Carousel[?]): Unit =
    carousel.own(value.observe(carousel.wrapAroundProperty.set))

  def ssrShowAllStates(using carousel: Carousel[?]): Boolean =
    carousel.ssrShowAllStatesProperty.get

  def ssrShowAllStates_=(value: Boolean)(using carousel: Carousel[?]): Unit =
    carousel.ssrShowAllStatesProperty.set(value)

  def ssrShowAllStates_=(value: ReadOnlyProperty[Boolean])(using carousel: Carousel[?]): Unit =
    carousel.own(value.observe(carousel.ssrShowAllStatesProperty.set))

  def slideRenderer[T](using carousel: Carousel[T]): Renderer[T] = carousel.getRenderer

  def slideRenderer_=[T](value: Renderer[T])(using carousel: Carousel[T]): Unit =
    carousel.setRenderer(value)

  def next(using carousel: Carousel[?]): Unit             = carousel.next()
  def previous(using carousel: Carousel[?]): Unit         = carousel.previous()
  def goTo(index: Int)(using carousel: Carousel[?]): Unit = carousel.goTo(index)
}
