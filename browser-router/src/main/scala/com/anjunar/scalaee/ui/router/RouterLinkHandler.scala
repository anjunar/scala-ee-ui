package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.i18n.I18nLocale
import com.anjunar.scalaee.property.ReadOnlyProperty

/** @param locale
  *   The locale `hrefForAppPath` localizes with, when URLs carry one. Links re-read their href when
  *   it changes.
  */
final case class RouterLinkHandler(
    navigate: String => Unit,
    currentPath: ReadOnlyProperty[String],
    hrefForAppPath: String => String,
    appPathFor: String => String = RouterUrlResolver.normalizePath,
    locale: Option[ReadOnlyProperty[I18nLocale]] = None
)

object RouterLinkHandler {
  private val RouterLinkContext =
    Context.create[RouterLinkHandler]("AppRouterLink")

  def provide(handler: RouterLinkHandler)(using component: AbstractComponent): Unit =
    RouterLinkContext.provide(handler)

  def inject(using component: AbstractComponent): Option[RouterLinkHandler] =
    RouterLinkContext.inject
}
