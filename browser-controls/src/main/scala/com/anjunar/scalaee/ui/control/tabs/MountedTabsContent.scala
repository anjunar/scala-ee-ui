package com.anjunar.scalaee.ui.control.tabs

import com.anjunar.scalaee.ui.component.AbstractCustomComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.foreachIndexed

final class MountedTabsContent(tabs: Tabs) extends AbstractCustomComponent {
  override def compose(): Unit =
    DslLayer.render(this) {
      foreachIndexed(tabs.tabsProperty) { (tab, index) =>
        DslLayer.child(new TabPanel(tabs, tab, index, keepMounted = true)) {}
      }
    }
}
