package com.anjunar.scalaee.ui.control.virtuallist

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.CrawlTestRoot

import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.control.data.{RemoteListProperty, RemoteLoader, RemotePage}
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{RequestContext, RequestHeaders}
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.control.data.ListDataSource
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.scalajs.js

private abstract class VirtualListTestRoot extends ElementComponent {
  override val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
