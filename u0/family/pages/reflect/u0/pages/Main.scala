package u0.pages

import com.anjunar.scalaee.reflection.Reflection
import com.anjunar.scalaee.ui.u0.dom.*
import u0.models.SiteSettings

/** P0 and Reflection's registry, one descriptor read: Reflection's share of P1. */
object Main:
  def main(args: Array[String]): Unit =
    val members = Reflection.of[SiteSettings].properties.map(_.name).mkString(", ")
    val _ = Browser.mount(App.container) {
      CounterList()
      div { classes("reflect"); text(members) }
    }
