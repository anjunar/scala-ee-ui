package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode}
import com.anjunar.scalaee.ui.javafx.fx.{ownFx, FxBooleanSource, FxThreadGuard}
import javafx.css.PseudoClass
import javafx.geometry.Insets
import javafx.scene.Node

import scala.collection.mutable

abstract class NodeComponent[N <: Node] extends AbstractComponent {

  type FxNode = N

  protected def createNode(): N

  private var nodeRef: N | Null                    = null
  private[ui] var _margin: Option[Insets]         = None
  private val baseClasses                          = mutable.ArrayBuffer.empty[String]
  private val userClasses                          = mutable.ArrayBuffer.empty[String]
  private val appliedManagedClasses                = mutable.LinkedHashSet.empty[String]
  private val inlineStyles                         = mutable.LinkedHashMap.empty[String, String]
  private var batchingStyles                       = false
  private var stylesDirty                          = false

  final def node: N = {
    checkAlive("node")
    Option(nodeRef).getOrElse {
      throw new IllegalStateException(
        s"Component '${getClass.getSimpleName}' has not been mounted yet."
      )
    }
  }

  /** Mounted, in a window that is showing, and visible along with all of its ancestors. */
  final def isShowing: Boolean = {
    val current = nodeRef
    current != null && !isDisposed && {
      val scene = current.getScene
      scene != null && scene.getWindow != null && scene.getWindow.isShowing &&
      Iterator.iterate[Node | Null](current)(n => n.nn.getParent).takeWhile(_ != null).forall(_.nn.isVisible)
    }
  }

  override final def isVirtual: Boolean = false

  override private[ui] final def createHostNode(): HostNode = {
    val created = createNode()
    nodeRef = created
    syncStyleClasses()
    if (inlineStyles.nonEmpty) flushInlineStyles()
    new JfxHostNode[N](created)
  }

  // --- Margin resolution across container types (§3.2 & §3.3) ---

  private[ui] def getLogicalMargin: Option[Insets] = _margin

  private[ui] def setLogicalMargin(value: Option[Insets]): Unit = {
    checkAlive("margin")
    _margin = value
    val current = nodeRef
    if (current != null) {
      FxThreadGuard.checkNodeMutation(current, "margin")
      _mountHost match {
        case host: FxChildHost => host.applyChildMargin(current, value)
        case _                 => ()
      }
    }
  }

  override private[ui] def onHostAttached(host: ChildHost): Unit = {
    val current = nodeRef
    host match {
      case fx: FxChildHost if current != null && _margin.nonEmpty => fx.applyChildMargin(current, _margin)
      case _                                                    => ()
    }
  }

  override private[ui] def onHostDetaching(host: ChildHost): Unit = {
    val current = nodeRef
    host match {
      case fx: FxChildHost if current != null && _margin.nonEmpty => fx.applyChildMargin(current, None)
      case _                                                    => ()
    }
  }

  // --- Differential style-class management (preserves native Modena classes) ---

  def addStyleClass(name: String): Unit = {
    checkAlive("addClass")
    if (name != null && name.nonEmpty && !baseClasses.contains(name)) {
      baseClasses += name
      syncStyleClasses()
    }
  }

  def removeStyleClass(name: String): Unit = {
    checkAlive("removeClass")
    val idx = baseClasses.indexOf(name)
    if (idx >= 0) {
      baseClasses.remove(idx)
      syncStyleClasses()
    }
  }

  def getUserStyleClasses: Seq[String] = {
    checkAlive("classes")
    userClasses.toVector
  }

  def setUserStyleClasses(names: Seq[String]): Unit = {
    checkAlive("classes_=")
    userClasses.clear()
    names.iterator.filter(n => n != null && n.nonEmpty).foreach(userClasses += _)
    syncStyleClasses()
  }

  def bindStyleClassCondition[S](name: String, condition: S)(using
      src: FxBooleanSource[S]
  ): Unit = {
    checkAlive("classIf")
    this.ownFx {
      src.observe(condition) { enabled =>
        if (!isDisposed) {
          if (enabled) addStyleClass(name)
          else removeStyleClass(name)
        }
      }
    }
  }

  private def syncStyleClasses(): Unit = {
    val current = nodeRef
    if (current != null) {
      FxThreadGuard.checkNodeMutation(current, "styleClass")
      val desired   = (baseClasses.iterator ++ userClasses.iterator).distinct.toVector
      val desiredSet = desired.toSet
      val styleList = current.getStyleClass

      val toRemove = appliedManagedClasses.filterNot(desiredSet.contains).toVector
      toRemove.foreach { cls =>
        styleList.remove(cls)
        appliedManagedClasses -= cls
      }

      desired.foreach { cls =>
        if (!styleList.contains(cls)) {
          styleList.add(cls)
        }
        appliedManagedClasses += cls
      }
    }
  }

  // --- Pseudo-class management ---

  def setPseudoClass(name: String, active: Boolean): Unit = {
    checkAlive("pseudoClass")
    val current = nodeRef
    if (current != null) {
      FxThreadGuard.checkNodeMutation(current, "pseudoClass")
      current.pseudoClassStateChanged(PseudoClass.getPseudoClass(name), active)
    }
  }

  // --- Batched inline style management (§3.3: 1 setStyle call per style { ... } block) ---

  private[ui] def withStyleBatch(body: => Unit): Unit = {
    checkAlive("style")
    val wasBatching = batchingStyles
    batchingStyles = true
    try body
    finally {
      batchingStyles = wasBatching
      if (!batchingStyles && stylesDirty) {
        flushInlineStyles()
      }
    }
  }

  private[ui] def getInlineStyle(property: String): Option[String] = {
    checkAlive("css")
    inlineStyles.get(property)
  }

  private[ui] def putInlineStyle(property: String, value: String): Unit = {
    checkAlive("css")
    if (value == null || value.trim.isEmpty) {
      removeInlineStyle(property)
    } else {
      val trimmed = value.trim
      if (!inlineStyles.get(property).contains(trimmed)) {
        inlineStyles.put(property, trimmed)
        stylesDirty = true
        if (!batchingStyles) flushInlineStyles()
      }
    }
  }

  private[ui] def removeInlineStyle(property: String): Unit = {
    checkAlive("clearCss")
    if (inlineStyles.remove(property).isDefined) {
      stylesDirty = true
      if (!batchingStyles) flushInlineStyles()
    }
  }

  private def flushInlineStyles(): Unit = {
    stylesDirty = false
    val current = nodeRef
    if (current != null) {
      FxThreadGuard.checkNodeMutation(current, "style")
      val serialized =
        if (inlineStyles.isEmpty) ""
        else inlineStyles.iterator.map { case (k, v) => s"$k: $v;" }.mkString(" ")
      if (current.getStyle != serialized) {
        current.setStyle(serialized)
      }
    }
  }

  override protected def onDispose(): Unit = {
    super.onDispose()
    nodeRef = null
    _margin = None
    baseClasses.clear()
    userClasses.clear()
    appliedManagedClasses.clear()
    inlineStyles.clear()
  }
}
