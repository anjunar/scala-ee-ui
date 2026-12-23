package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{computed, Property}
import com.anjunar.scalaee.ui.browser.{EventRule, Keys}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render, renderInto}
import com.anjunar.scalaee.ui.html.ClassDsl.{classIf, classes}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.{onClick, onWindow}
import com.anjunar.scalaee.ui.html.StyleDsl.*

final class Drawer extends ElementComponent {
  val tagName = "div"

  val openProperty              = Property(false)
  val drawerWidthProperty       = Property("280px")
  val sideProperty              = Property(Drawer.Side.Start)
  val closeOnScrimClickProperty = Property(true)

  private var navigationHost: Div = scala.compiletime.uninitialized
  private var contentHost: Div    = scala.compiletime.uninitialized

  private val panelShellWidth =
    computed {
      val width = drawerWidthProperty()
      if (openProperty()) s"min(92vw, $width)" else "0px"
    }

  private[html] def navigationSlot: Div = navigationHost
  private[html] def contentSlot: Div    = contentHost

  override def compose(): Unit = {
    given Drawer = this

    addClass("ui-drawer")
    classIf("ui-drawer--open", openProperty)
    classIf("ui-drawer--start", sideProperty.map(_ == Drawer.Side.Start))
    classIf("ui-drawer--end", sideProperty.map(_ == Drawer.Side.End))

    render(this) {
      div {
        classes = Seq("ui-drawer__panel-shell")

        style {
          css("--ui-drawer-panel-width", panelShellWidth)
        }

        div {
          classes = Seq("ui-drawer__panel")

          style {
            css("--ui-drawer-width", drawerWidthProperty)
          }

          navigationHost = div {
            classes = Seq("ui-drawer__navigation")

          }
        }
      }

      div {
        classes = Seq("ui-drawer__scrim")

        onClick { _ =>
          if (closeOnScrimClickProperty.get && openProperty.get) {
            openProperty.set(false)
          }
        }
      }

      contentHost = div {
        classes = Seq("ui-drawer__content")

      }
    }

    val escape = Keys("Escape")
    onWindow("keydown", openProperty.map(open => if (open) escape else EventRule.never)) { _ =>
      openProperty.set(false)
    }
  }
}

object Drawer {
  enum Side {
    case Start, End
  }

  def drawer(body: Drawer ?=> Unit = {})(using AbstractComponent): Drawer =
    child(new Drawer()) {
      body
    }

  def drawerNavigation(
      body: AbstractComponent ?=> Unit
  )(using drawer: Drawer): Unit = {
    renderInto(drawer.navigationSlot) {
      body
    }
  }

  def drawerContent(
      body: AbstractComponent ?=> Unit
  )(using drawer: Drawer): Unit = {
    renderInto(drawer.contentSlot) {
      body
    }
  }

  def open(using drawer: Drawer): Boolean =
    drawer.openProperty.get

  def open_=(value: Boolean)(using drawer: Drawer): Unit =
    drawer.openProperty.set(value)

  def side(using drawer: Drawer): Side =
    drawer.sideProperty.get

  def side_=(value: Side)(using drawer: Drawer): Unit =
    drawer.sideProperty.set(value)

  def drawerWidth(using drawer: Drawer): String =
    drawer.drawerWidthProperty.get

  def drawerWidth_=(value: String)(using drawer: Drawer): Unit =
    drawer.drawerWidthProperty.set(value)

  def toggle()(using drawer: Drawer): Unit =
    drawer.openProperty.set(!drawer.openProperty.get)
}
