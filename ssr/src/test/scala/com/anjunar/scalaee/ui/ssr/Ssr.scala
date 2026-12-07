package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.text.{ResolvedText, TextValue}

import scala.concurrent.{ExecutionContext, Future}

/** 1.1.7's suites mounted a root into an `SsrCursor` and read its HTML from the cursor; on this kernel the root is
  * mounted into an `SsrRoot`, which collects the same HTML. 1.x gave a tree its i18n runtime with
  * `I18nRuntime.provide`; here the root's environment carries it (6.6).
  */
object Ssr {
  def mount[C <: AbstractComponent](component: C, i18n: I18nRuntime = I18nRuntime.Identity): (SsrRoot, C) = {
    val root = new SsrRoot()
    (root, mountRoot(component, root, i18n))
  }

  def mountRoot[C <: AbstractComponent](component: C, root: SsrRoot, i18n: I18nRuntime = I18nRuntime.Identity): C =
    Runtime.mountRoot(component, root, UiServer.environment(i18n))

  def render(component: AbstractComponent): String = UiServer.renderToString()(component)

  def renderAsync(component: AbstractComponent, timeoutMs: Int = UiServer.DefaultSsrTimeoutMs)(using
      ExecutionContext
  ): Future[String] =
    UiServer.renderToStringAsync(timeoutMs = timeoutMs)(component)

  /** 1.x's `TextValue.asReadOnlyProperty`: a text as one holder, resolved for the component in scope. */
  def textProperty[T](value: T)(using textValue: TextValue[T], owner: AbstractComponent): ReadOnlyProperty[String] =
    textValue.resolve(value) match {
      case ResolvedText.Static(text)     => Property(text)
      case ResolvedText.Reactive(source) => source
    }
}
