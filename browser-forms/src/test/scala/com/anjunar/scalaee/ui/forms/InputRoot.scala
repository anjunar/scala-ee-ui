package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.browser.{HostElement, TextNode, UiEvent}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.forms.Input.*
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.scalajs.js

private abstract class InputRoot extends ElementComponent {
  val tagName = "div"
  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    render(this) {
      content
    }
}
