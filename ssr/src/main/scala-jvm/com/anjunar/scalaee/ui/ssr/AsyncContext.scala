package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.component.UiEnvironment

/** The async context of the turn a server render starts in is Node.js's (12.3). A JVM has none: what a host keeps per
  * request there belongs to a thread, and a render's request is its scope (`RenderScopes`, 11.2).
  */
private[ssr] object AsyncContext {
  def within(environment: UiEnvironment): UiEnvironment = environment
}
