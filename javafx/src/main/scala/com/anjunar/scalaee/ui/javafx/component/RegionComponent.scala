package com.anjunar.scalaee.ui.javafx.component

import javafx.scene.{layout as jfxl}

abstract class RegionComponent[N <: jfxl.Region] extends NodeComponent[N] {
  final def regionNode: jfxl.Region = node
}
