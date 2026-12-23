package com.anjunar.scalaee.ui.control.tabs

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.tabs.Tabs
import com.anjunar.scalaee.ui.control.tabs.Tabs.{RenderMode, TabSpec}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.html.AttributeDsl.{setAttribute as setDslAttribute}
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.browser.{DomNodes, HostElement, Keys}
import com.anjunar.scalaee.property.{computed, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.statement.foreachIndexed
import com.anjunar.scalaee.ui.text.TextValue

import java.util.concurrent.atomic.AtomicLong

final class Tabs(
    initialSelectedIndex: Int = 0,
    initialRenderMode: RenderMode = RenderMode.ActiveOnly,
    configure: Tabs ?=> Unit = Tabs.emptyConfiguration
) extends ElementComponent {

  override val tagName: String = "section"

  val tabsProperty: ListProperty[TabSpec]      = ListProperty[TabSpec]()
  val selectedIndexProperty: Property[Int]     = Property(math.max(0, initialSelectedIndex))
  val renderModeProperty: Property[RenderMode] = Property(initialRenderMode)
  private[control] val contentRevisionProperty: Property[Int]       = Property(0)
  private val contentComponentProperty: Property[AbstractComponent] =
    Property(new EmptyTabsContent)

  /** Prefix of the ids that pair each trigger with its panel (`aria-controls`/`aria-labelledby`).
    * Allocated in the browser once hydration has claimed the server markup, which carries no ids:
    * an id handed out during composition could not be reproduced by the server.
    */
  private[control] val idPrefixProperty: Property[Option[String]] = Property(None)

  def addTab(tab: TabSpec): Unit =
    tabsProperty.add(tab)

  def setSelectedIndex(index: Int): Unit =
    selectedIndexProperty.set(normalizedIndex(index))

  def getSelectedIndex: Int =
    normalizedIndex(selectedIndexProperty.get)

  override def compose(): Unit = {
    // Tabs, render mode and initial selection are structural configuration and
    // must be known before header and panel mount points claim SSR nodes.
    configure(using this)
    normalizeSelectedIndex()
    contentComponentProperty.set(contentComponent(renderModeProperty.get))

    DslLayer.render(this) {
      addClass("ui-tabs")
      classIf("ui-tabs--empty", computed(tabsProperty().isEmpty))

      div {
        classes = Seq("ui-tabs__header")
        setDslAttribute("role", "tablist")
        // Arrow and Home/End keys act on the focused tab (WAI-ARIA tabs pattern). Listening on the
        // tablist rather than the section keeps them away from panel content: an input inside a
        // panel must keep its caret movement.
        on("keydown", Tabs.NavigationKeys)(event => handleKey(event.key))

        foreachIndexed(tabsProperty) { (tab, index) =>
          val active = computed(selectedIndexProperty() == index())

          button(tab.titleProperty) { trigger ?=>
            classes = Seq("ui-tabs__trigger")
            classIf("ui-tabs__trigger--active", active)
            buttonType("button")
            setDslAttribute("role", "tab")
            trigger.own(active.observe { selected =>
              setDslAttribute("aria-selected", selected.toString)
              setDslAttribute("tabindex", if (selected) "0" else "-1")
            })
            // The index follows the tab: Property's foreachIndexed keeps the trigger where 1.x rebuilt it.
            trigger.own(computed((idPrefixProperty(), index())).observe {
              case (Some(prefix), current) =>
                setDslAttribute("id", Tabs.tabId(prefix, current))
                setDslAttribute("aria-controls", Tabs.panelId(prefix, current))
              case _ => ()
            })
            onClick(_ => setSelectedIndex(index.get))
          }
        }
      }

      div {
        classes = Seq("ui-tabs__content")
        dynamic(contentComponentProperty)
      }
    }

    // Rebuild listeners run after the trigger and panel listeners. A selection
    // change can therefore finish updating the current tree before ActiveOnly
    // replaces and disposes that tree during the same property notification.
    installObservers()
  }

  override def afterCompose(): Unit =
    if (Rendering.isBrowser(using this)) Rendering.afterHydration {
      if (!isDisposed) idPrefixProperty.set(Some(Tabs.nextIdPrefix(host)))
    }(using this)
    else if (Rendering.isLive(using this)) idPrefixProperty.set(Some(Tabs.nextIdPrefix(host)))

  private def installObservers(): Unit = {
    own(tabsProperty.onChange(_ => handleTabsChanged()))
    own(selectedIndexProperty.onChange((_, value) => handleSelectedIndexChanged(value)))
    own(renderModeProperty.onChange { (_, mode) =>
      contentComponentProperty.set(contentComponent(mode))
    })
  }

  private def handleTabsChanged(): Unit = {
    val current    = selectedIndexProperty.get
    val normalized = normalizedIndex(current)

    if (current == normalized) bumpContentRevision()
    else selectedIndexProperty.set(normalized)
  }

  private def handleSelectedIndexChanged(index: Int): Unit = {
    val normalized = normalizedIndex(index)

    if (index == normalized) bumpContentRevision()
    else selectedIndexProperty.set(normalized)
  }

  private def normalizeSelectedIndex(): Unit =
    selectedIndexProperty.set(normalizedIndex(selectedIndexProperty.get))

  private def normalizedIndex(index: Int): Int =
    if (tabsProperty.isEmpty) 0
    else math.max(0, math.min(tabsProperty.size - 1, index))

  private def bumpContentRevision(): Unit =
    contentRevisionProperty.set(contentRevisionProperty.get + 1)

  private def contentComponent(mode: RenderMode): AbstractComponent =
    mode match {
      case RenderMode.ActiveOnly        => new ActiveTabsContent(this)
      case RenderMode.KeepMountedHidden => new MountedTabsContent(this)
    }

  private[control] def activeTab: Option[(TabSpec, Int)] =
    if (tabsProperty.isEmpty) None
    else {
      val index = getSelectedIndex
      Some(tabsProperty(index) -> index)
    }

  private def handleKey(key: String): Unit =
    key match {
      case "ArrowRight" | "ArrowDown" => setSelectedIndex(getSelectedIndex + 1)
      case "ArrowLeft" | "ArrowUp"    => setSelectedIndex(getSelectedIndex - 1)
      case "Home"                     => setSelectedIndex(0)
      case _                          => setSelectedIndex(tabsProperty.size - 1)
    }
}

object Tabs {
  type Renderer = Tabs ?=> AbstractComponent ?=> Unit

  enum RenderMode {
    case ActiveOnly
    case KeepMountedHidden
  }

  private val NavigationKeys =
    Keys("ArrowRight", "ArrowDown", "ArrowLeft", "ArrowUp", "Home", "End").plain.prevent

  private val idSequence = new AtomicLong()

  /** A page-unique id prefix. The document check only runs against a real DOM host; a test host has
    * no document to collide in.
    */
  private def nextIdPrefix(host: HostElement): String = {
    val prefix = s"ui-tabs-${idSequence.incrementAndGet()}-"
    val taken  = DomNodes.option(host).exists(_.ownerDocument.querySelector(s"[id^='$prefix']") != null)
    if (taken) nextIdPrefix(host) else prefix
  }

  private[control] def tabId(prefix: String, index: Int): String   = s"${prefix}tab-$index"
  private[control] def panelId(prefix: String, index: Int): String = s"${prefix}panel-$index"

  final class TabSpec(
      val titleProperty: ReadOnlyProperty[String],
      val render: Renderer
  ) {
    def title: String = titleProperty.get
  }

  private val emptyConfiguration: Tabs ?=> Unit =
    (_: Tabs) ?=> ()

  def tabs(
      body: Tabs ?=> Unit
  )(using AbstractComponent): Tabs =
    DslLayer.child(new Tabs(configure = body)) {}

  def tab[T](
      title: T
  )(
      content: Renderer
  )(using tabs: Tabs, textValue: TextValue[T]): Unit =
    tabs.addTab(
      new TabSpec(
        textValue.asReadOnlyProperty(title)(using tabs),
        (currentTabs: Tabs) ?=>
          (component: AbstractComponent) ?=>
            content(using currentTabs)(using component)
      )
    )

  def selectedIndex(using tabs: Tabs): Int =
    tabs.getSelectedIndex

  def selectedIndex_=(value: Int)(using tabs: Tabs): Unit =
    tabs.setSelectedIndex(value)

  def selectedIndex_=(value: ReadOnlyProperty[Int])(using tabs: Tabs): Unit =
    tabs.own(value.observe(tabs.setSelectedIndex))

  def renderMode(using tabs: Tabs): RenderMode =
    tabs.renderModeProperty.get

  def renderMode_=(value: RenderMode)(using tabs: Tabs): Unit =
    tabs.renderModeProperty.set(value)
}
