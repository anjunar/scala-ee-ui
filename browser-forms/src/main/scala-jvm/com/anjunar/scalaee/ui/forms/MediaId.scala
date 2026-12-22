package com.anjunar.scalaee.ui.forms

import java.util

private[forms] object MediaId {
  def randomUuid(): util.UUID = util.UUID.randomUUID()
}
