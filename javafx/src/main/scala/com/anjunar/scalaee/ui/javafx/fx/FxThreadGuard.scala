package com.anjunar.scalaee.ui.javafx.fx

import javafx.application.Platform
import javafx.scene.Node

object FxThreadGuard {
  @volatile private var guardEnabled: Boolean = true

  def enabled: Boolean                = guardEnabled
  def enabled_=(value: Boolean): Unit = guardEnabled = value

  def checkNodeMutation(node: Node, operation: String): Unit =
    if (guardEnabled && node != null && node.getScene != null && !Platform.isFxApplicationThread()) {
      throw new IllegalStateException(
        s"Scene-attached JavaFX node '${node.getClass.getSimpleName}' mutated off the FX Application Thread during '$operation'."
      )
    }

  def requireFxThread(operation: String): Unit =
    if (guardEnabled && !Platform.isFxApplicationThread()) {
      throw new IllegalStateException(
        s"Operation '$operation' requires the JavaFX Application Thread."
      )
    }
}
