//> using scala 3.9.0
//> using dep org.scala-lang::scala3-tasty-inspector:3.9.0

import scala.quoted.*
import scala.tasty.inspector.*

/** Inspects each TASTy file alone with the given class path, as Reflection's generator does, and prints whether the
  * inspector could read it.
  */
object Inspect {
  def main(args: Array[String]): Unit = {
    val classpath = args(0).split(java.io.File.pathSeparator).toList
    args.drop(1).foreach { file =>
      var count = 0
      val inspector = new Inspector {
        def inspect(using Quotes)(tastys: List[Tasty[quotes.type]]): Unit = {
          import quotes.reflect.*
          tastys.foreach(t => t.ast.show(using Printer.TreeStructure).length.max(0)); count = tastys.size
        }
      }
      val ok =
        try TastyInspector.inspectAllTastyFiles(List(file), Nil, classpath)(inspector)
        catch { case e: Throwable => println(s"  thrown: ${e.getClass.getName}: ${e.getMessage}"); false }
      println(s"${java.nio.file.Paths.get(file).getFileName}: ${if (ok) "read" else "NOT READ"}")
    }
  }
}
