package com.anjunar.scalaee.ui.u0.markup

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.TextValue

import scala.collection.mutable.ArrayBuffer
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.js

// U0's string backend for spike S2's kernel, as a server render needs one (docs/ARCHITECTURE.md 12.2): a node is an
// element or a text in memory, serialized when the render ends. Throwaway code, as small as the check of A-U4 and A-U5
// needs. In package `ui` because the child-host operations are the kernel's (6.2).

final class MNode(val tag: String) extends HostNode:
  def underlying: Any            = this
  var parent: MNode | Null       = null
  val children                   = ArrayBuffer.empty[MNode]
  var text                       = ""

  def render: String =
    if tag == "#text" then MNode.escape(text) else s"<$tag>${children.map(_.render).mkString}</$tag>"

object MNode:
  def escape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

/** A component whose node takes children. */
trait MContainer extends ChildHost:
  self: AbstractComponent =>

  def containerNode: MNode

  private def insert(child: MNode, before: Option[HostNode]): Unit =
    val index = before match
      case Some(b) =>
        val i = containerNode.children.indexWhere(_ eq b.asInstanceOf[MNode])
        if i < 0 then throw new IllegalStateException(s"${b.underlying} is no child of <${containerNode.tag}>")
        i
      case None => containerNode.children.length
    containerNode.children.insert(index, child)
    child.parent = containerNode

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    insert(child.asInstanceOf[MNode], before)

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    val c = child.asInstanceOf[MNode]
    containerNode.children -= c
    insert(c, before)

  override private[ui] def detachChild(child: HostNode): Unit =
    val c = child.asInstanceOf[MNode]
    containerNode.children -= c
    c.parent = null

class MElement(tag: String) extends PhysicalComponent with MContainer:
  protected def create(): HostNode = new MNode(tag)
  final def node: MNode            = _host.asInstanceOf[MNode]
  def containerNode: MNode         = node

final class MText extends PhysicalComponent:
  protected def create(): HostNode = new MNode("#text")
  def setText(value: String): Unit = _host.asInstanceOf[MNode].text = value

/** Where a render's root goes: the document, outside the tree. */
final class MDocument extends AbstractComponent with MContainer:
  val containerNode: MNode                                   = new MNode("#document")
  override private[ui] def createHostNode(): HostNode | Null = containerNode
  def markup: String                                         = containerNode.children.map(_.render).mkString

/** A virtual root that runs a render's block. */
final class Page(body: AbstractComponent ?=> Unit) extends AbstractCustomComponent:
  override def compose(): Unit = body(using this)

/** A render's UI thread: the process's one thread, every task through the render's execution context (10.1). */
final class RenderDispatcher(ec: ExecutionContext) extends UiDispatcher:
  def isUiThread: Boolean             = true
  def execute(task: () => Unit): Unit = ec.execute(() => task())
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
    val handle = js.timers.setTimeout(delay)(ec.execute(() => task))
    Subscription.onClose(js.timers.clearTimeout(handle))
  def executionContext: ExecutionContext = ec

// ------------------------------------------------------------------------------------------------------------------ DSL

def element(tag: String)(body: MElement ?=> Unit)(using AbstractComponent): MElement =
  DslLayer.child(new MElement(tag))(body)

def text[T](value: T)(using tv: TextValue[T], parent: AbstractComponent): MText =
  DslLayer.child(new MText) {
    val self = summon[MText]
    TextValue.applyTo(value)(self.setText)(using tv, self)
  }
