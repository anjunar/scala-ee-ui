package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, HostElement, HydrationSession, NodeParent, RenderRoot}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.ssr.{SsrHostElement, UiServer}

import scala.collection.mutable

/** A page whose nodes say what is written to them: the HTML is what a server writes, and `written` is what a browser over
  * a connection would be told (B-UI12).
  */
final class LogRoot extends AbstractComponent, RenderRoot:
  private val log     = mutable.ArrayBuffer.empty[String]
  private val element = new LogElement("", log)

  private[ui] def nodeParent: NodeParent                     = element
  def isBrowser: Boolean                                     = false
  def asyncContext: Option[AsyncRenderContext]               = None
  private[ui] def hydrationSession: HydrationSession | Null  = null
  override private[ui] def createHostNode(): HostNode | Null = element

  def html: String = element.renderChildrenHtml()

  /** What `change` has written. */
  def written(change: => Unit): Seq[String] =
    log.clear()
    change
    log.toSeq

object LogRoot:
  def show(page: AbstractComponent, i18n: I18nRuntime = I18nRuntime.Identity): LogRoot =
    val root = new LogRoot
    Runtime.mountRoot(page, root, UiServer.environment(i18n))
    root

final class LogElement(tag: String, log: mutable.ArrayBuffer[String]) extends SsrHostElement(tag):
  override def setAttribute(name: String, value: String): Unit =
    log += s"$tag $name=$value"
    super.setAttribute(name, value)
  override def removeAttribute(name: String): Unit =
    if attribute(name).isDefined then log += s"$tag -$name"
    super.removeAttribute(name)
  override def setStyle(name: String, value: String): Unit =
    log += s"$tag $name:$value"
    super.setStyle(name, value)
  override def insertBefore(child: HostNode, before: Option[HostNode]): Unit =
    log += s"$tag +${child match { case element: LogElement => element.tagName; case _ => "text" }}"
    super.insertBefore(child, before)
  override def removeChild(child: HostNode): Unit =
    log += s"$tag -${child match { case element: LogElement => element.tagName; case _ => "text" }}"
    super.removeChild(child)
  override private[ui] def newElement(tagName: String): HostElement = new LogElement(tagName, log)
