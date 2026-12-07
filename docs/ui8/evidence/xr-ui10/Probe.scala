//> using scala 3.9.0
//> using platform scala-js
//> using jsVersion 1.23.0

package probe

import scala.scalajs.js

// Each object references one overload of js.JSON.stringify, or a method without a pseudo-union.
object ParseOnly { def run(): js.Dynamic = js.JSON.parse("1") }
object StringifyDefaults { def run(): String = js.JSON.stringify(js.Dynamic.literal()) }
object StringifySpace { def run(): String = js.JSON.stringify(js.Dynamic.literal(), space = 2) }
