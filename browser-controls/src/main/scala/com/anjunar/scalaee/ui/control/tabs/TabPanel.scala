package com.anjunar.scalaee.ui.control.tabs

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.tabs.Tabs
import com.anjunar.scalaee.ui.control.tabs.Tabs.TabSpec
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classIf
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.property.{computed, ReadOnlyProperty}

private final class TabPanel(
    tabs: Tabs,
    tab: TabSpec,
    index: ReadOnlyProperty[Int],
    keepMounted: Boolean
) extends ElementComponent {
  override val tagName: String = "div"

  override def compose(): Unit =
    DslLayer.render(this) {
      addClass("ui-tabs__panel")
      setAttribute("role", "tabpanel")
      // The index follows the tab (Property's foreachIndexed keeps the panel where 1.x rebuilt it).
      own(computed((tabs.idPrefixProperty(), index())).observe {
        case (Some(prefix), current) =>
          setAttribute("id", Tabs.panelId(prefix, current))
          setAttribute("aria-labelledby", Tabs.tabId(prefix, current))
        case _ => ()
      })

      if (keepMounted) {
        val active = computed(tabs.selectedIndexProperty() == index())
        classIf("ui-tabs__panel--active", active)
        own(active.observe { selected =>
          setAttribute("aria-hidden", (!selected).toString)
          // Remove rather than set "": an SSR host keeps an empty value as `display: `.
          if (selected) removeStyle("display") else setStyle("display", "none")
        })
      } else {
        addClass("ui-tabs__panel--active")
        setAttribute("aria-hidden", "false")
      }

      tab.render(using tabs)(using this)
    }
}
