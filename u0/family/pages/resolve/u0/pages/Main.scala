package u0.pages

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.u0.dom.*
import u0.models.SiteSettings

/** P0, the resolver and one path: Reflection's and the engine's share of P1, without the forms. */
object Main:
  def main(args: Array[String]): Unit =
    val resolver = PropertyResolver()
    val model    = resolver.resolve[SiteSettings].describe
    val path     = resolver.resolve(PropertyPath[SiteSettings](_.address.get.city)).describe
    val _ = Browser.mount(App.container) {
      CounterList()
      div { classes("resolve"); text(model + "\n" + path) }
    }
