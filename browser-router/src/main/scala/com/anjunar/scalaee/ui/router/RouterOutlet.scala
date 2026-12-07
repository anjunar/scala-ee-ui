package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

/** Renders the next route in the current matched route chain. */
final class RouterOutlet private[router] () extends AbstractCustomComponent {

  private val componentProperty =
    Property[AbstractComponent](Router.emptyComponent())

  override def compose(): Unit = {
    val routeContext =
      RouteRenderContext.current(using this).getOrElse {
        throw new IllegalStateException(
          "routerOutlet() must be rendered inside a matched route component."
        )
      }

    routeContext.router.loadNestedRoute(routeContext, componentProperty, this)

    DslLayer.render(this) {
      dynamic(componentProperty)
    }
  }
}
