package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ClassDsl.{classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.tableView
import com.anjunar.scalaee.ui.control.table.forms.TableComboBoxCell.comboBoxCell
import com.anjunar.scalaee.ui.forms.ComboBox.*
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.viewport.Viewport
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class ComboRoot extends ElementComponent {
  override val tagName: String = "main"
  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    render(this) {
      content
    }
}
