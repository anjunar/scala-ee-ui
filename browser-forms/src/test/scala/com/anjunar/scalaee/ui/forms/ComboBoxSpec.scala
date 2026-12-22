package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ClassDsl.{classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.i18n.I18n
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.tableView
import com.anjunar.scalaee.ui.control.table.forms.TableComboBoxCell.comboBoxCell
import com.anjunar.scalaee.ui.forms.ComboBox.*
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.viewport.Viewport
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import scala.scalajs.js.Array
import com.anjunar.scalaee.ui.control.table.TableColumn
import com.anjunar.scalaee.ui.control.table.TableView

class ComboBoxSpec extends AnyFlatSpec with UiSuite with Matchers {

  "ComboBox SSR" should "render its closed value without creating dropdown markup" in {
    val html = UiServer.renderToString()(new ComboRoot {
          override protected def content(using AbstractComponent): Unit =
            comboBox[Member]("owner", standalone = true) {
              placeholder = "Choose an owner"
              items = members
              converter = _.name
              identityBy = _.id
            }
        })

    html should include("class=\"ui-combo-box\"")
    html should include("role=\"combobox\"")
    html should include("aria-expanded=\"false\"")
    html should include("Choose an owner")
    html should not include "ui-combo-box__dropdown"
  }

  it should "mount its TableView and contextual renderers through the viewport overlay" in {
    val cursor                    = new SsrRoot()
    var combo: ComboBox[Member]   = null
    var mountedViewport: Viewport = null
    val root                      = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          mountedViewport = viewport {
            combo = comboBox[Member]("owner", standalone = true) {
              items = members
              converter = _.name
              identityBy = _.id
              itemRenderer { (member, selected) =>
                div {
                  classes = Seq("member-row")
                  classIf("selected-member", selected)
                  text(member.name) {}
                }
              }
              valueRenderer { member =>
                div {
                  classes = Seq("member-value")
                  text(member.name) {}
                }
              }
              footerRenderer {
                div {
                  classes = Seq("member-footer")
                  text("Manage members") {}
                }
              }
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    try {
      combo.selectItem(members.head)
      combo.toggle()
      val html = cursor.collectHtml()
      html should include("scalajs-ui-viewport-overlay")
      html should include("ui-combo-box__dropdown")
      html should include("ui-combo-box__table")
      html should include("overflow-y: auto")
      html should include("overflow-x: auto")
      html should not include "ui-table-footer"
      html should not include "ui-virtualized-footer"
      html should include("member-row")
      html should include("selected-member")
      html should include("member-value")
      html should include("Alice")
      html should include("Manage members")
      mountedViewport.overlays.size shouldBe 1
    } finally Runtime.unmount(root)

    mountedViewport.overlays.snapshot shouldBe empty
  }

  "ComboBox selection" should "use stable identity and adopt replacement item instances" in {
    val cursor                  = new SsrRoot()
    var combo: ComboBox[Member] = null
    val root                    = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          combo = comboBox[Member]("owner", standalone = true) {
            items = members
            identityBy = _.id
          }
      },
      cursor,
      UiServer.environment()
    )

    val original = members.head
    combo.selectItem(original)
    combo.valueProperty.get shouldBe original
    combo.dirtyProperty.get shouldBe true

    val replacement = original.copy(name = "Alice Updated")
    combo.itemsProperty.setAll(Seq(replacement, members(1)))
    combo.selectionProperty(0) should be theSameInstanceAs replacement
    combo.valueProperty.get should be theSameInstanceAs replacement

    Runtime.unmount(root)
    combo.selectionProperty.clear()
    combo.valueProperty.get should be theSameInstanceAs replacement
  }

  it should "toggle independent selections in multi-select mode" in {
    val cursor                  = new SsrRoot()
    var combo: ComboBox[Member] = null
    val root                    = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          combo = comboBox[Member]("owners", standalone = true) {
            items = members
            identityBy = _.id
            multiSelect = true
            selectionText = values => values.map(_.name).mkString(", ")
          }
      },
      cursor,
      UiServer.environment()
    )

    combo.selectItem(members(0))
    combo.selectItem(members(1))
    combo.selectionProperty.snapshot shouldBe members
    combo.selectItem(members(0).copy(name = "Same identity"))
    combo.selectionProperty.snapshot shouldBe Seq(members(1))
    combo.valueProperty.get shouldBe members(1)

    Runtime.unmount(root)
  }

  it should "close and reject user selection while readonly" in {
    val cursor                  = new SsrRoot()
    var combo: ComboBox[Member] = null
    val root                    = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          viewport {
            combo = comboBox[Member]("owner", standalone = true) {
              items = members
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    combo.toggle()
    combo.openProperty.get shouldBe true
    combo.editableProperty.set(false)
    combo.openProperty.get shouldBe false
    combo.selectItem(members.head)
    combo.selectionProperty.snapshot shouldBe empty

    Runtime.unmount(root)
  }

  it should "clear a validation message as soon as an item is picked" in {
    val cursor                  = new SsrRoot()
    var combo: ComboBox[Member] = null
    val root                    = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          combo = comboBox[Member]("owner", standalone = true) {
            items = members
            identityBy = _.id
          }
      },
      cursor,
      UiServer.environment()
    )

    combo.checks.add(Check[Member](I18n.literal("Pick an owner"))(_ == null))
    combo.validate() shouldBe false
    combo.messages.get shouldBe Vector("Pick an owner")

    combo.selectItem(members.head)
    combo.messages.get shouldBe empty

    Runtime.unmount(root)
  }

  it should "participate in typed form binding in both directions" in {
    val first                   = members.head
    val second                  = members(1)
    val model                   = SelectionModel(Property(first))
    var combo: ComboBox[Member] = null
    val cursor                  = new SsrRoot()
    val root                    = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          form(model) {
            combo = comboBox(_.owner) {
              items = members
              identityBy = _.id
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    combo.selectionProperty.snapshot shouldBe Seq(first)
    combo.selectItem(second)
    model.owner.get shouldBe second

    val replacement = first.copy(name = "Alice from model")
    model.owner.set(replacement)
    combo.selectionProperty(0) should be theSameInstanceAs first
    combo.valueProperty.get should be theSameInstanceAs replacement
    model.owner.get should be theSameInstanceAs replacement

    Runtime.unmount(root)
  }

  it should "provide the table ComboBox cell factory without coupling controls to forms" in {
    val selected                                           = Property(members.head)
    val rows                                               = ListProperty(selected)
    val choices                                            = ListProperty(members*)
    var ownerColumn: TableColumn[Property[Member], Member] = null
    var table: TableView[Property[Member]]                 = null
    val cursor                                             = new SsrRoot()
    val root                                               = Runtime.mountRoot(
      new ComboRoot {
        override protected def content(using AbstractComponent): Unit =
          viewport {
            table = tableView(rows) {
              TableView.editable = true
              ownerColumn = column[Property[Member], Member]("Owner") {
                cellValueFactory = _.value
                comboBoxCell(choices, _.name, _.id)
              }
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    cursor.collectHtml() should include("ui-table-combo-box-cell__display")
    table.edit(0, ownerColumn) shouldBe true
    cursor.collectHtml() should include("ui-table-combo-box-cell__editor")
    cursor.collectHtml() should include("class=\"ui-combo-box\"")
    table.commitEdit(members(1)) shouldBe true
    selected.get shouldBe members(1)
    Runtime.unmount(root)
  }

  private val members = Seq(
    Member(1, "Alice"),
    Member(2, "Bob")
  )
}
