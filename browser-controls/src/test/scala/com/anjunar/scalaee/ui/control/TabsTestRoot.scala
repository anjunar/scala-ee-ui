package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.tabs.Tabs
import com.anjunar.scalaee.ui.control.tabs.Tabs.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{HostElement, TextNode, UiEvent}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.property.{Subscription, Property}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.scalajs.js

private abstract class TabsTestRoot extends ElementComponent {
  override val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
