package com.anjunar.scalaee.ui.javafx.testsupport

import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode, UiEnvironment}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.fx.FxEnvironment
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.component.FxSlotComponent
import com.anjunar.scalaee.ui.javafx.dsl.{HasAlignment, HasSpacing}
import javafx.geometry.Pos

import scala.collection.mutable

final class TestHostNode(var label: String) extends HostNode {
  override def underlying: String = label
  override def toString: String   = s"TestHostNode($label)"
}

class TestContainer(val name: String = "root")
    extends AbstractComponent
    with ChildHost
    with HasSpacing
    with HasAlignment {

  val nodes: mutable.ArrayBuffer[TestHostNode] = mutable.ArrayBuffer.empty
  var detachCallCount: Int                     = 0
  var moveCallCount: Int                       = 0
  private var currentSpacing: Double           = 0.0
  private var currentAlignment: Pos            = Pos.TOP_LEFT

  override private[ui] def createHostNode(): HostNode = new TestHostNode(name)

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val testChild = expectTestNode(child)
    if (nodes.exists(_ eq testChild)) {
      throw new IllegalArgumentException(s"Duplicate child added: ${testChild.label}")
    }
    before match {
      case Some(ref) =>
        val idx = nodes.indexWhere(_ eq expectTestNode(ref))
        if (idx < 0) throw new IllegalArgumentException("Reference node not found in container.")
        nodes.insert(idx, testChild)
      case None =>
        nodes += testChild
    }
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = {
    val testChild   = expectTestNode(child)
    val oldIdx      = nodes.indexWhere(_ eq testChild)
    val targetIdx   = before.map(ref => nodes.indexWhere(_ eq expectTestNode(ref))).getOrElse(nodes.length)
    require(oldIdx >= 0, s"Cannot move unattached child ${testChild.label}")
    require(targetIdx >= 0, "Move reference node not found.")
    val adjustedIdx = if (oldIdx < targetIdx) targetIdx - 1 else targetIdx
    if (oldIdx != adjustedIdx) {
      moveCallCount += 1
      nodes.remove(oldIdx)
      nodes.insert(adjustedIdx, testChild)
    }
  }

  override private[ui] def detachChild(child: HostNode): Unit = {
    val testChild = expectTestNode(child)
    val idx       = nodes.indexWhere(_ eq testChild)
    if (idx >= 0) {
      detachCallCount += 1
      nodes.remove(idx)
    }
  }

  def labels: Vector[String] = nodes.map(_.label).toVector

  override private[ui] def getSpacingValue: Double             = currentSpacing
  override private[ui] def setSpacingValue(value: Double): Unit = currentSpacing = value
  override private[ui] def getAlignmentValue: Pos              = currentAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit  = currentAlignment = value

  private def expectTestNode(node: HostNode): TestHostNode = node match {
    case t: TestHostNode => t
    case other           =>
      throw new IllegalArgumentException(
        s"TestContainer only accepts TestHostNode, got ${other.getClass.getSimpleName}."
      )
  }
}

class TestLeaf(val initialLabel: String) extends AbstractComponent {
  private var hostRef: TestHostNode | Null = null

  override private[ui] def createHostNode(): HostNode = {
    val n = new TestHostNode(initialLabel)
    hostRef = n
    n
  }

  def setLabel(value: String): Unit =
    if (hostRef != null) hostRef.label = value

  def label: String =
    if (hostRef != null) hostRef.label else initialLabel
}

final class TestMultiSlot extends AbstractComponent with ChildHost {
  final class Slots {
    var headerNode: TestHostNode | Null = null
    var bodyNode: TestHostNode | Null = null
  }

  private val mountedSlots = new Slots

  def slots: Slots = {
    checkAlive("slots")
    mountedSlots
  }

  def headerNode: TestHostNode | Null = slots.headerNode
  def bodyNode: TestHostNode | Null = slots.bodyNode

  override private[ui] def createHostNode(): HostNode = new TestHostNode("multi-slot")

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    throw new IllegalArgumentException("TestMultiSlot requires an explicit header or body slot.")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()
  override private[ui] def detachChild(child: HostNode): Unit                         = ()
}

object TestDsl {
  def box(name: String = "box")(body: TestContainer ?=> Unit = ())(using
      AbstractComponent
  ): TestContainer =
    DslLayer.child(new TestContainer(name))(body)

  def box2(name: String = "box2")(body: TestContainer ?=> Unit = ())(using
      AbstractComponent
  ): TestContainer =
    DslLayer.child(new TestContainer(name))(body)

  def leaf(label: String)(body: TestLeaf ?=> Unit = ())(using AbstractComponent): TestLeaf =
    DslLayer.child(new TestLeaf(label))(body)

  def multiSlot(body: TestMultiSlot ?=> Unit)(using AbstractComponent): TestMultiSlot =
    DslLayer.child(new TestMultiSlot)(body)

  def headerSlot(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: TestMultiSlot
  ): FxSlotComponent[TestHostNode] = {
    val target = DslLayer.innermostSlotOwner(owner, scope, "headerSlot")
    val slots = target.slots
    val slot   = new FxSlotComponent[TestHostNode](
      slotName = "header",
      getter = () => slots.headerNode,
      setter = n => slots.headerNode = n,
      extractValue = {
        case t: TestHostNode => t
        case other           => throw new IllegalArgumentException(s"Unexpected node $other")
      }
    )
    DslLayer.child(slot)(body)(using scope)
  }

  def bodySlot(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: TestMultiSlot
  ): FxSlotComponent[TestHostNode] = {
    val target = DslLayer.innermostSlotOwner(owner, scope, "bodySlot")
    val slots = target.slots
    val slot   = new FxSlotComponent[TestHostNode](
      slotName = "body",
      getter = () => slots.bodyNode,
      setter = n => slots.bodyNode = n,
      extractValue = {
        case t: TestHostNode => t
        case other           => throw new IllegalArgumentException(s"Unexpected node $other")
      }
    )
    DslLayer.child(slot)(body)(using scope)
  }
}

/** The root of a tree of test nodes on the test's thread. scala-jfx's kernel checked no thread, and its kernel suites
  * run there; so these trees check none either (UI3). The guard itself is Tier 1's (T3).
  */
object TestRoot {
  def environment(i18n: I18nRuntime = I18nRuntime.Identity): UiEnvironment =
    FxEnvironment(i18n = i18n, checkThreads = false)

  def mount[A <: AbstractComponent](component: A, environment: UiEnvironment = environment()): A =
    FxRuntime.mountRoot(component, environment)
}
