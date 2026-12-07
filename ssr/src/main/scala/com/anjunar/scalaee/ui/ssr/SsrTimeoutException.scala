package com.anjunar.scalaee.ui.ssr

import scala.scalajs.js.annotation.JSExport

/** Raised when `UiServer.renderToStringAsync` exceeds its deadline.
  *
  * It crosses the JavaScript boundary as it is: `Future.toJSPromise` rejects with the Throwable
  * itself, and the SSR servers read `error.status === 504` on it to answer with a gateway timeout
  * instead of a generic 500. Without the exports the fields would be name-mangled and invisible from
  * JavaScript.
  */
final class SsrTimeoutException(@JSExport val timeoutMs: Int)
    extends RuntimeException(s"SSR render timed out after $timeoutMs ms") {
  @JSExport val status: Int = 504
}
