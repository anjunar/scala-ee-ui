package com.anjunar.scalaee.ui.control.tabs

import com.anjunar.scalaee.ui.control.tabs.{EmptyTabsContent, Tabs}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

final class ActiveTabsContent(tabs: Tabs) extends AbstractCustomComponent {
  private val activePanelProperty: Property[AbstractComponent] =
    Property(createPanel())

  override def compose(): Unit = {
    DslLayer.render(this) {
      dynamic(activePanelProperty)
    }

    own(tabs.contentRevisionProperty.onChange { (_, _) =>
      activePanelProperty.set(createPanel())
    })
  }

  private def createPanel(): AbstractComponent =
    tabs.activeTab match {
      case Some((tab, index)) => new TabPanel(tabs, tab, Property(index), keepMounted = false)
      case None               => new EmptyTabsContent
    }
}
