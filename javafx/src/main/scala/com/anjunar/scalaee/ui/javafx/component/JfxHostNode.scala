package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.HostNode

/** A JavaFX node as the kernel sees it (13.1). The kernel's `HostNode` is the core's. */
final class JfxHostNode[N <: javafx.scene.Node](val node: N) extends HostNode {
  override def underlying: N = node
}
